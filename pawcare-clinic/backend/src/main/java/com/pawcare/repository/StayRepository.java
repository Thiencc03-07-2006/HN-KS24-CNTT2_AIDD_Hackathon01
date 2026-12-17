package com.pawcare.repository;

import com.pawcare.entity.KennelType;
import com.pawcare.entity.Stay;
import com.pawcare.entity.StayStatus;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Data access operations for {@link Stay}.
 */
public interface StayRepository extends JpaRepository<Stay, Long> {

  @Query(
      "SELECT s FROM Stay s "
          + "WHERE (:petNamePattern IS NULL OR LOWER(s.petName) LIKE :petNamePattern ESCAPE '!') "
          + "AND (:status IS NULL OR s.status = :status) "
          + "ORDER BY s.id ASC")
  List<Stay> searchStays(
      @Param("petNamePattern") String petNamePattern, @Param("status") StayStatus status);

  long countByCheckInDateAndKennelTypeAndStatus(
      LocalDate checkInDate, KennelType kennelType, StayStatus status);

  long countByCheckInDateAndKennelTypeAndStatusAndIdNot(
      LocalDate checkInDate, KennelType kennelType, StayStatus status, Long id);

  @Query(
      "SELECT COUNT(s) AS completedCount, "
          + "COALESCE(SUM(s.totalPrice), 0) AS totalOriginalRevenue, "
          + "COALESCE(SUM(s.totalFee), 0) AS totalRescheduleFee, "
          + "COALESCE(SUM(s.discount), 0) AS totalDiscount, "
          + "COALESCE(SUM(COALESCE(s.finalAmount, s.totalPrice + s.totalFee - s.discount)), 0) "
          + "AS totalRevenue "
          + "FROM Stay s "
          + "WHERE s.checkInDate = :reportDate "
          + "AND s.status = com.pawcare.entity.StayStatus.COMPLETED")
  DailyRevenueProjection summarizeCompletedRevenueByCheckInDate(
      @Param("reportDate") LocalDate reportDate);

  @Modifying
  @Query(
      "UPDATE Stay s SET s.finalAmount = (s.totalPrice + s.totalFee - s.discount) "
          + "WHERE s.status = com.pawcare.entity.StayStatus.COMPLETED AND s.finalAmount IS NULL")
  int backfillCompletedFinalAmounts();
}
