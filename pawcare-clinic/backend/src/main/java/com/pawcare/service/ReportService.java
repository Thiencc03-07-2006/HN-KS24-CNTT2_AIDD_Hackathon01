package com.pawcare.service;

import com.pawcare.dto.DailyReportResponse;
import com.pawcare.dto.DailyReportResponse.KennelCapacitySummary;
import com.pawcare.dto.DailyReportResponse.RevenueSummary;
import com.pawcare.entity.KennelType;
import com.pawcare.entity.StayStatus;
import com.pawcare.repository.DailyRevenueProjection;
import com.pawcare.repository.StayRepository;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Generates daily kennel capacity and completed revenue reports.
 */
@Service
public class ReportService {

  private final StayRepository stayRepository;
  private final DateParser dateParser;

  public ReportService(StayRepository stayRepository, DateParser dateParser) {
    this.stayRepository = stayRepository;
    this.dateParser = dateParser;
  }

  @Transactional(readOnly = true)
  public DailyReportResponse getDailyReport(String rawReportDate) {
    LocalDate reportDate = dateParser.parseStrict(rawReportDate, "reportDate");

    Map<KennelType, KennelCapacitySummary> capacity = new EnumMap<>(KennelType.class);
    for (KennelType type : KennelType.values()) {
      long bookedCount =
          stayRepository.countByCheckInDateAndKennelTypeAndStatus(
              reportDate, type, StayStatus.BOOKED);
      long availableCount = Math.max(0L, StayService.MAX_CAPACITY_PER_TYPE - bookedCount);
      capacity.put(
          type,
          new KennelCapacitySummary(
              StayService.MAX_CAPACITY_PER_TYPE, bookedCount, availableCount));
    }

    DailyRevenueProjection projection =
        stayRepository.summarizeCompletedRevenueByCheckInDate(reportDate);
    RevenueSummary revenue =
        new RevenueSummary(
            projection.getCompletedCount(),
            projection.getTotalOriginalRevenue(),
            projection.getTotalRescheduleFee(),
            projection.getTotalDiscount(),
            projection.getTotalRevenue());

    return new DailyReportResponse(reportDate, capacity, revenue);
  }
}
