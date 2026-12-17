package com.pawcare.repository;

import com.pawcare.entity.DailyCapacityLock;
import com.pawcare.entity.KennelType;
import jakarta.persistence.LockModeType;
import java.time.LocalDate;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Data access operations for {@link DailyCapacityLock}.
 */
public interface DailyCapacityLockRepository extends JpaRepository<DailyCapacityLock, Long> {

  @Modifying
  @Query(
      value =
          "INSERT IGNORE INTO daily_capacity_locks (check_in_date, kennel_type) "
              + "VALUES (:checkInDate, :kennelType)",
      nativeQuery = true)
  int insertIgnore(
      @Param("checkInDate") LocalDate checkInDate, @Param("kennelType") String kennelType);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query(
      "SELECT l FROM DailyCapacityLock l "
          + "WHERE l.checkInDate = :checkInDate AND l.kennelType = :kennelType")
  Optional<DailyCapacityLock> findForUpdate(
      @Param("checkInDate") LocalDate checkInDate, @Param("kennelType") KennelType kennelType);
}
