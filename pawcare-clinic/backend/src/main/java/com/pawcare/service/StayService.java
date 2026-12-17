package com.pawcare.service;

import com.pawcare.dto.CompleteStayRequest;
import com.pawcare.dto.CreateStayRequest;
import com.pawcare.dto.RescheduleLogResponse;
import com.pawcare.dto.RescheduleRequest;
import com.pawcare.dto.RescheduleResponse;
import com.pawcare.dto.StayResponse;
import com.pawcare.entity.KennelType;
import com.pawcare.entity.RescheduleLog;
import com.pawcare.entity.Stay;
import com.pawcare.entity.StayStatus;
import com.pawcare.exception.ApiException;
import com.pawcare.repository.RescheduleLogRepository;
import com.pawcare.repository.StayRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Core business operations for boarding stays, rescheduling, and checkout.
 */
@Service
public class StayService {

  public static final int MAX_CAPACITY_PER_TYPE = 4;
  public static final int MAX_RESCHEDULE_COUNT = 2;
  private static final int MIN_NIGHTS = 1;
  private static final int MAX_NIGHTS = 30;
  private static final int MAX_NAME_LENGTH = 100;
  private static final String LOYALTY_CODE_PAW10 = "PAW10";
  private static final int PAW10_MIN_NIGHTS = 2;
  private static final int PAW10_MAX_DISCOUNT = 100_000;
  private static final BigDecimal RATE_15_PERCENT = new BigDecimal("0.15");
  private static final BigDecimal RATE_30_PERCENT = new BigDecimal("0.30");
  private static final BigDecimal RATE_10_PERCENT = new BigDecimal("0.10");

  private final StayRepository stayRepository;
  private final RescheduleLogRepository rescheduleLogRepository;
  private final CapacityLockService capacityLockService;
  private final SystemDateProvider systemDateProvider;
  private final DateParser dateParser;

  public StayService(
      StayRepository stayRepository,
      RescheduleLogRepository rescheduleLogRepository,
      CapacityLockService capacityLockService,
      SystemDateProvider systemDateProvider,
      DateParser dateParser) {
    this.stayRepository = stayRepository;
    this.rescheduleLogRepository = rescheduleLogRepository;
    this.capacityLockService = capacityLockService;
    this.systemDateProvider = systemDateProvider;
    this.dateParser = dateParser;
  }

  @Transactional(readOnly = true)
  public List<StayResponse> listStays(String rawPetName, String rawStatus) {
    String petNamePattern = buildPetNameLikePattern(rawPetName);
    StayStatus status = parseStatusFilter(rawStatus);
    return stayRepository.searchStays(petNamePattern, status).stream()
        .map(StayResponse::from)
        .toList();
  }

  @Transactional
  public StayResponse createStay(CreateStayRequest request) {
    if (request == null) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "Request body is required");
    }
    String petName = validateName(request.petName(), "petName");
    String ownerName = validateName(request.ownerName(), "ownerName");
    KennelType kennelType = parseKennelType(request.kennelType());
    LocalDate checkInDate = dateParser.parseStrict(request.checkInDate(), "checkInDate");
    LocalDate today = systemDateProvider.getToday();
    if (checkInDate.isBefore(today)) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "checkInDate must not be before TODAY");
    }
    int nights = parseNights(request.nights());

    capacityLockService.acquireLock(checkInDate, kennelType);
    long usedCapacity =
        stayRepository.countByCheckInDateAndKennelTypeAndStatus(
            checkInDate, kennelType, StayStatus.BOOKED);
    if (usedCapacity >= MAX_CAPACITY_PER_TYPE) {
      throw new ApiException(
          HttpStatus.CONFLICT,
          "No capacity left for " + kennelType + " on " + checkInDate);
    }

    Stay stay = new Stay();
    stay.setPetName(petName);
    stay.setOwnerName(ownerName);
    stay.setKennelType(kennelType);
    stay.setCheckInDate(checkInDate);
    stay.setNights(nights);
    stay.setTotalPrice(kennelType.getPricePerNight() * nights);
    stay.setStatus(StayStatus.BOOKED);
    stay.setRescheduleCount(0);
    stay.setTotalFee(0);
    stay.setDiscount(0);
    stay.setFinalAmount(null);

    return StayResponse.from(stayRepository.save(stay));
  }

  @Transactional
  public StayResponse cancelStay(Long stayId) {
    Stay stay = findStayOrThrow(stayId);
    if (stay.getStatus() != StayStatus.BOOKED) {
      throw new ApiException(HttpStatus.CONFLICT, "Only BOOKED stays can be cancelled");
    }
    stay.setStatus(StayStatus.CANCELLED);
    return StayResponse.from(stayRepository.save(stay));
  }

  @Transactional
  public RescheduleResponse rescheduleStay(Long stayId, RescheduleRequest request) {
    if (request == null) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "Request body is required");
    }
    LocalDate newDate = dateParser.parseStrict(request.newDate(), "newDate");
    LocalDate today = systemDateProvider.getToday();
    if (newDate.isBefore(today)) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "newDate must not be before TODAY");
    }

    Stay stay = findStayOrThrow(stayId);
    if (stay.getStatus() != StayStatus.BOOKED) {
      throw new ApiException(HttpStatus.CONFLICT, "Only BOOKED stays can be rescheduled");
    }

    LocalDate oldDate = stay.getCheckInDate();
    long daysInAdvance = ChronoUnit.DAYS.between(today, oldDate);
    if (daysInAdvance < 0) {
      throw new ApiException(
          HttpStatus.CONFLICT, "Cannot reschedule a stay whose check-in date has passed");
    }
    if (stay.getRescheduleCount() >= MAX_RESCHEDULE_COUNT) {
      throw new ApiException(HttpStatus.CONFLICT, "Maximum reschedule limit reached");
    }
    if (newDate.equals(oldDate)) {
      throw new ApiException(
          HttpStatus.BAD_REQUEST, "newDate must be different from current checkInDate");
    }

    capacityLockService.acquireLock(newDate, stay.getKennelType());
    long usedTargetCapacity =
        stayRepository.countByCheckInDateAndKennelTypeAndStatusAndIdNot(
            newDate, stay.getKennelType(), StayStatus.BOOKED, stay.getId());
    if (usedTargetCapacity >= MAX_CAPACITY_PER_TYPE) {
      throw new ApiException(
          HttpStatus.CONFLICT,
          "No capacity left for " + stay.getKennelType() + " on " + newDate);
    }

    int fee = calculateRescheduleFee(stay.getTotalPrice(), daysInAdvance);
    stay.setCheckInDate(newDate);
    stay.setRescheduleCount(stay.getRescheduleCount() + 1);
    stay.setTotalFee(stay.getTotalFee() + fee);
    Stay savedStay = stayRepository.save(stay);

    RescheduleLog log = new RescheduleLog();
    log.setStay(savedStay);
    log.setOldCheckInDate(oldDate);
    log.setNewCheckInDate(newDate);
    log.setDaysInAdvance(Math.toIntExact(daysInAdvance));
    log.setFee(fee);
    log.setPerformedAt(today);
    rescheduleLogRepository.save(log);

    List<RescheduleLogResponse> history =
        rescheduleLogRepository.findByStayIdOrderByIdAsc(savedStay.getId()).stream()
            .map(RescheduleLogResponse::from)
            .toList();
    return new RescheduleResponse(StayResponse.from(savedStay), fee, history);
  }

  @Transactional(readOnly = true)
  public List<RescheduleLogResponse> getRescheduleHistory(Long stayId) {
    findStayOrThrow(stayId);
    return rescheduleLogRepository.findByStayIdOrderByIdAsc(stayId).stream()
        .map(RescheduleLogResponse::from)
        .toList();
  }

  @Transactional
  public StayResponse completeStay(Long stayId, CompleteStayRequest request) {
    Stay stay = findStayOrThrow(stayId);
    if (stay.getStatus() != StayStatus.BOOKED) {
      throw new ApiException(HttpStatus.CONFLICT, "Only BOOKED stays can be completed");
    }

    String rawLoyaltyCode = request == null ? null : request.loyaltyCode();
    int discount = calculateDiscount(stay.getTotalPrice(), stay.getNights(), rawLoyaltyCode);
    int finalAmount = stay.getTotalPrice() + stay.getTotalFee() - discount;

    stay.setDiscount(discount);
    stay.setFinalAmount(finalAmount);
    stay.setStatus(StayStatus.COMPLETED);
    return StayResponse.from(stayRepository.save(stay));
  }

  int calculateRescheduleFee(int totalPrice, long daysInAdvance) {
    if (daysInAdvance >= 3) {
      return 0;
    }
    BigDecimal rate = daysInAdvance == 0 ? RATE_30_PERCENT : RATE_15_PERCENT;
    return BigDecimal.valueOf(totalPrice)
        .multiply(rate)
        .setScale(0, RoundingMode.HALF_UP)
        .intValueExact();
  }

  int calculateDiscount(int totalPrice, int nights, String rawLoyaltyCode) {
    if (rawLoyaltyCode == null || rawLoyaltyCode.trim().isEmpty()) {
      return 0;
    }
    String code = rawLoyaltyCode.trim();
    if (!LOYALTY_CODE_PAW10.equals(code)) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid loyaltyCode");
    }
    if (nights < PAW10_MIN_NIGHTS) {
      throw new ApiException(
          HttpStatus.BAD_REQUEST, "PAW10 requires a stay of at least 2 nights");
    }
    int rawDiscount =
        BigDecimal.valueOf(totalPrice)
            .multiply(RATE_10_PERCENT)
            .setScale(0, RoundingMode.HALF_UP)
            .intValueExact();
    return Math.min(rawDiscount, PAW10_MAX_DISCOUNT);
  }

  private Stay findStayOrThrow(Long stayId) {
    return stayRepository
        .findById(stayId)
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Stay not found"));
  }

  private String buildPetNameLikePattern(String rawPetName) {
    if (rawPetName == null) {
      return null;
    }
    String trimmed = rawPetName.trim();
    if (trimmed.isEmpty()) {
      return null;
    }
    String escaped =
        trimmed
            .toLowerCase(Locale.ROOT)
            .replace("!", "!!")
            .replace("%", "!%")
            .replace("_", "!_");
    return "%" + escaped + "%";
  }

  private StayStatus parseStatusFilter(String rawStatus) {
    if (rawStatus == null || rawStatus.trim().isEmpty()) {
      return null;
    }
    String trimmed = rawStatus.trim();
    try {
      return StayStatus.valueOf(trimmed);
    } catch (IllegalArgumentException ex) {
      throw new ApiException(
          HttpStatus.BAD_REQUEST, "status must be one of BOOKED, CANCELLED, COMPLETED");
    }
  }

  private String validateName(String rawValue, String fieldName) {
    if (rawValue == null || rawValue.trim().isEmpty()) {
      throw new ApiException(HttpStatus.BAD_REQUEST, fieldName + " must not be empty");
    }
    String trimmed = rawValue.trim();
    if (trimmed.length() > MAX_NAME_LENGTH) {
      throw new ApiException(
          HttpStatus.BAD_REQUEST, fieldName + " must not exceed " + MAX_NAME_LENGTH + " characters");
    }
    return trimmed;
  }

  private KennelType parseKennelType(String rawKennelType) {
    if (rawKennelType == null || rawKennelType.trim().isEmpty()) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "kennelType must be SMALL or LARGE");
    }
    try {
      return KennelType.valueOf(rawKennelType.trim());
    } catch (IllegalArgumentException ex) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "kennelType must be SMALL or LARGE");
    }
  }

  private int parseNights(Object rawNights) {
    if (!(rawNights instanceof Number number)
        || rawNights instanceof Double
        || rawNights instanceof Float) {
      throw new ApiException(
          HttpStatus.BAD_REQUEST, "nights must be an integer between 1 and 30");
    }
    if (number instanceof BigDecimal bd && bd.stripTrailingZeros().scale() > 0) {
      throw new ApiException(
          HttpStatus.BAD_REQUEST, "nights must be an integer between 1 and 30");
    }
    long value = number.longValue();
    if (value < MIN_NIGHTS || value > MAX_NIGHTS) {
      throw new ApiException(
          HttpStatus.BAD_REQUEST, "nights must be an integer between 1 and 30");
    }
    return (int) value;
  }
}
