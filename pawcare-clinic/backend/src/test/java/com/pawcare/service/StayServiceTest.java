package com.pawcare.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.pawcare.dto.CompleteStayRequest;
import com.pawcare.dto.CreateStayRequest;
import com.pawcare.dto.RescheduleRequest;
import com.pawcare.dto.RescheduleResponse;
import com.pawcare.dto.StayResponse;
import com.pawcare.entity.DailyCapacityLock;
import com.pawcare.entity.KennelType;
import com.pawcare.entity.RescheduleLog;
import com.pawcare.entity.Stay;
import com.pawcare.entity.StayStatus;
import com.pawcare.exception.ApiException;
import com.pawcare.repository.RescheduleLogRepository;
import com.pawcare.repository.StayRepository;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

@ExtendWith(MockitoExtension.class)
class StayServiceTest {

  private static final LocalDate TODAY = LocalDate.of(2026, 12, 20);

  @Mock private StayRepository stayRepository;
  @Mock private RescheduleLogRepository rescheduleLogRepository;
  @Mock private CapacityLockService capacityLockService;

  private StayService stayService;

  @BeforeEach
  void setUp() {
    DateParser dateParser = new DateParser();
    SystemDateProvider dateProvider = new SystemDateProvider("2026-12-20", dateParser);
    stayService =
        new StayService(
            stayRepository,
            rescheduleLogRepository,
            capacityLockService,
            dateProvider,
            dateParser);
    lenient()
        .when(capacityLockService.acquireLock(any(), any()))
        .thenReturn(new DailyCapacityLock());
  }

  @Test
  void listStaysTrimsAndEscapesWildcardsAndRejectsInvalidStatus() {
    when(stayRepository.searchStays("%milo!_100!%%", StayStatus.BOOKED)).thenReturn(List.of());
    stayService.listStays("  Milo_100%  ", "BOOKED");
    verify(stayRepository).searchStays("%milo!_100!%%", StayStatus.BOOKED);

    assertThatThrownBy(() -> stayService.listStays(null, "booked"))
        .isInstanceOf(ApiException.class)
        .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));
  }

  @Test
  void createStayTrimsNamesCalculatesTotalPriceAndChecksCapacity() {
    when(stayRepository.countByCheckInDateAndKennelTypeAndStatus(
            LocalDate.of(2026, 12, 24), KennelType.LARGE, StayStatus.BOOKED))
        .thenReturn(3L);
    when(stayRepository.save(any(Stay.class)))
        .thenAnswer(
            inv -> {
              Stay s = inv.getArgument(0);
              s.setId(10L);
              return s;
            });

    StayResponse response =
        stayService.createStay(
            new CreateStayRequest("  Lucky  ", "  Ha  ", "LARGE", "2026-12-24", 3));

    assertThat(response.id()).isEqualTo(10L);
    assertThat(response.petName()).isEqualTo("Lucky");
    assertThat(response.ownerName()).isEqualTo("Ha");
    assertThat(response.totalPrice()).isEqualTo(750_000);
    assertThat(response.status()).isEqualTo(StayStatus.BOOKED);
  }

  @Test
  void createStayRejectsDecimalNightsOutOfRangePastDateAndFullCapacity() {
    assertThatThrownBy(
            () ->
                stayService.createStay(
                    new CreateStayRequest("Milo", "An", "SMALL", "2026-12-24", 2.5)))
        .isInstanceOf(ApiException.class)
        .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));

    assertThatThrownBy(
            () ->
                stayService.createStay(
                    new CreateStayRequest("Milo", "An", "SMALL", "2026-12-19", 2)))
        .isInstanceOf(ApiException.class)
        .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));

    when(stayRepository.countByCheckInDateAndKennelTypeAndStatus(
            LocalDate.of(2026, 12, 26), KennelType.SMALL, StayStatus.BOOKED))
        .thenReturn(4L);
    assertThatThrownBy(
            () ->
                stayService.createStay(
                    new CreateStayRequest("Milo", "An", "SMALL", "2026-12-26", 1)))
        .isInstanceOf(ApiException.class)
        .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.CONFLICT));
  }

  @Test
  void cancelStayOnlyAllowsBookedRegressionForDiffBug1() {
    Stay completed = stay(5L, KennelType.LARGE, LocalDate.of(2026, 12, 15), 2, 500_000, StayStatus.COMPLETED);
    when(stayRepository.findById(5L)).thenReturn(Optional.of(completed));

    assertThatThrownBy(() -> stayService.cancelStay(5L))
        .isInstanceOf(ApiException.class)
        .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.CONFLICT));
    verify(stayRepository, never()).save(any());

    Stay booked = stay(1L, KennelType.SMALL, LocalDate.of(2026, 12, 25), 2, 400_000, StayStatus.BOOKED);
    when(stayRepository.findById(1L)).thenReturn(Optional.of(booked));
    when(stayRepository.save(any(Stay.class))).thenAnswer(inv -> inv.getArgument(0));

    StayResponse cancelled = stayService.cancelStay(1L);
    assertThat(cancelled.status()).isEqualTo(StayStatus.CANCELLED);
  }

  @Test
  void rescheduleCalculatesFeeFromTodayToOldDateAndExcludesSelfRegressionForDiffBug2And3() {
    // Bong (#2): old=2026-12-22 (daysInAdvance=2 from TODAY=2026-12-20) -> 15% of 600000 = 90000
    Stay bong = stay(2L, KennelType.SMALL, LocalDate.of(2026, 12, 22), 3, 600_000, StayStatus.BOOKED);
    when(stayRepository.findById(2L)).thenReturn(Optional.of(bong));
    when(stayRepository.countByCheckInDateAndKennelTypeAndStatusAndIdNot(
            LocalDate.of(2026, 12, 29), KennelType.SMALL, StayStatus.BOOKED, 2L))
        .thenReturn(0L);
    when(stayRepository.save(any(Stay.class))).thenAnswer(inv -> inv.getArgument(0));
    when(rescheduleLogRepository.findByStayIdOrderByIdAsc(2L))
        .thenAnswer(
            inv -> {
              RescheduleLog log = new RescheduleLog();
              log.setId(1L);
              log.setStay(bong);
              log.setOldCheckInDate(LocalDate.of(2026, 12, 22));
              log.setNewCheckInDate(LocalDate.of(2026, 12, 29));
              log.setDaysInAdvance(2);
              log.setFee(90_000);
              log.setPerformedAt(TODAY);
              return List.of(log);
            });

    RescheduleResponse res = stayService.rescheduleStay(2L, new RescheduleRequest("2026-12-29"));
    assertThat(res.fee()).isEqualTo(90_000);
    assertThat(res.stay().totalFee()).isEqualTo(90_000);
    assertThat(res.stay().rescheduleCount()).isEqualTo(1);
    assertThat(res.history()).hasSize(1);

    ArgumentCaptor<RescheduleLog> logCaptor = ArgumentCaptor.forClass(RescheduleLog.class);
    verify(rescheduleLogRepository).save(logCaptor.capture());
    assertThat(logCaptor.getValue().getDaysInAdvance()).isEqualTo(2);
    assertThat(logCaptor.getValue().getPerformedAt()).isEqualTo(TODAY);
  }

  @Test
  void rescheduleRejectsPastOldDateAndThirdAttempt() {
    Stay past = stay(99L, KennelType.SMALL, LocalDate.of(2026, 12, 19), 1, 200_000, StayStatus.BOOKED);
    when(stayRepository.findById(99L)).thenReturn(Optional.of(past));
    assertThatThrownBy(() -> stayService.rescheduleStay(99L, new RescheduleRequest("2026-12-25")))
        .isInstanceOf(ApiException.class)
        .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.CONFLICT));

    Stay maxed = stay(100L, KennelType.SMALL, LocalDate.of(2026, 12, 25), 1, 200_000, StayStatus.BOOKED);
    maxed.setRescheduleCount(2);
    when(stayRepository.findById(100L)).thenReturn(Optional.of(maxed));
    assertThatThrownBy(() -> stayService.rescheduleStay(100L, new RescheduleRequest("2026-12-29")))
        .isInstanceOf(ApiException.class)
        .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.CONFLICT));
  }

  @Test
  void completeStayAppliesPaw10WithCapAndRejectsShortOrInvalidCode() {
    Stay bong = stay(2L, KennelType.SMALL, LocalDate.of(2026, 12, 29), 3, 600_000, StayStatus.BOOKED);
    bong.setTotalFee(90_000);
    when(stayRepository.findById(2L)).thenReturn(Optional.of(bong));
    when(stayRepository.save(any(Stay.class))).thenAnswer(inv -> inv.getArgument(0));

    StayResponse completed = stayService.completeStay(2L, new CompleteStayRequest("PAW10"));
    assertThat(completed.discount()).isEqualTo(60_000);
    assertThat(completed.finalAmount()).isEqualTo(630_000);
    assertThat(completed.status()).isEqualTo(StayStatus.COMPLETED);

    Stay large5Nights = stay(11L, KennelType.LARGE, LocalDate.of(2026, 12, 29), 5, 1_250_000, StayStatus.BOOKED);
    when(stayRepository.findById(11L)).thenReturn(Optional.of(large5Nights));
    StayResponse capped = stayService.completeStay(11L, new CompleteStayRequest("PAW10"));
    assertThat(capped.discount()).isEqualTo(100_000);
    assertThat(capped.finalAmount()).isEqualTo(1_150_000);

    Stay oneNight = stay(6L, KennelType.SMALL, LocalDate.of(2026, 12, 26), 1, 200_000, StayStatus.BOOKED);
    when(stayRepository.findById(6L)).thenReturn(Optional.of(oneNight));
    assertThatThrownBy(() -> stayService.completeStay(6L, new CompleteStayRequest("PAW10")))
        .isInstanceOf(ApiException.class)
        .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));
    assertThatThrownBy(() -> stayService.completeStay(6L, new CompleteStayRequest("paw10")))
        .isInstanceOf(ApiException.class)
        .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));
  }

  private Stay stay(
      Long id,
      KennelType type,
      LocalDate checkInDate,
      int nights,
      int totalPrice,
      StayStatus status) {
    Stay s = new Stay();
    s.setId(id);
    s.setPetName("Pet" + id);
    s.setOwnerName("Owner" + id);
    s.setKennelType(type);
    s.setCheckInDate(checkInDate);
    s.setNights(nights);
    s.setTotalPrice(totalPrice);
    s.setStatus(status);
    return s;
  }
}
