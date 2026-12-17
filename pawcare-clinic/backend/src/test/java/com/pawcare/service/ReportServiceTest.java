package com.pawcare.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import com.pawcare.dto.DailyReportResponse;
import com.pawcare.entity.KennelType;
import com.pawcare.entity.StayStatus;
import com.pawcare.exception.ApiException;
import com.pawcare.repository.DailyRevenueProjection;
import com.pawcare.repository.StayRepository;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

@ExtendWith(MockitoExtension.class)
class ReportServiceTest {

  @Mock private StayRepository stayRepository;

  @Test
  void returnsIndependentCapacitiesAndRevenueSummary() {
    ReportService reportService = new ReportService(stayRepository, new DateParser());
    LocalDate date = LocalDate.of(2026, 12, 26);

    when(stayRepository.countByCheckInDateAndKennelTypeAndStatus(
            date, KennelType.SMALL, StayStatus.BOOKED))
        .thenReturn(4L);
    when(stayRepository.countByCheckInDateAndKennelTypeAndStatus(
            date, KennelType.LARGE, StayStatus.BOOKED))
        .thenReturn(1L);
    when(stayRepository.summarizeCompletedRevenueByCheckInDate(date))
        .thenReturn(
            new DailyRevenueProjection() {
              @Override
              public long getCompletedCount() {
                return 1L;
              }

              @Override
              public long getTotalOriginalRevenue() {
                return 600_000L;
              }

              @Override
              public long getTotalRescheduleFee() {
                return 90_000L;
              }

              @Override
              public long getTotalDiscount() {
                return 60_000L;
              }

              @Override
              public long getTotalRevenue() {
                return 630_000L;
              }
            });

    DailyReportResponse report = reportService.getDailyReport("2026-12-26");
    assertThat(report.capacity().get(KennelType.SMALL).bookedCount()).isEqualTo(4L);
    assertThat(report.capacity().get(KennelType.SMALL).availableCount()).isEqualTo(0L);
    assertThat(report.capacity().get(KennelType.LARGE).bookedCount()).isEqualTo(1L);
    assertThat(report.capacity().get(KennelType.LARGE).availableCount()).isEqualTo(3L);
    assertThat(report.revenue().totalRevenue()).isEqualTo(630_000L);
  }

  @Test
  void rejectsMissingOrInvalidReportDate() {
    ReportService reportService = new ReportService(stayRepository, new DateParser());
    assertThatThrownBy(() -> reportService.getDailyReport(null))
        .isInstanceOf(ApiException.class)
        .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));
    assertThatThrownBy(() -> reportService.getDailyReport("2026-02-31"))
        .isInstanceOf(ApiException.class)
        .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));
  }
}
