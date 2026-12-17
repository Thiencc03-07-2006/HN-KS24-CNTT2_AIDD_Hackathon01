package com.pawcare.dto;

import com.pawcare.entity.KennelType;
import java.time.LocalDate;
import java.util.Map;

/**
 * Daily kennel capacity and completed stay revenue report.
 */
public record DailyReportResponse(
    LocalDate reportDate,
    Map<KennelType, KennelCapacitySummary> capacity,
    RevenueSummary revenue) {

  public record KennelCapacitySummary(int capacity, long bookedCount, long availableCount) {}

  public record RevenueSummary(
      long completedCount,
      long totalOriginalRevenue,
      long totalRescheduleFee,
      long totalDiscount,
      long totalRevenue) {}
}
