package com.pawcare.repository;

/**
 * Projection for aggregated daily revenue of {@code COMPLETED} stays.
 */
public interface DailyRevenueProjection {

  long getCompletedCount();

  long getTotalOriginalRevenue();

  long getTotalRescheduleFee();

  long getTotalDiscount();

  long getTotalRevenue();
}
