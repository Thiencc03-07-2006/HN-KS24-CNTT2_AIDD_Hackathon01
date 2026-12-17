package com.pawcare.service;

import com.pawcare.entity.DailyCapacityLock;
import com.pawcare.entity.KennelType;
import com.pawcare.repository.DailyCapacityLockRepository;
import java.time.LocalDate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Coordinates pessimistic row-level locks per {@code (check_in_date, kennel_type)} slot.
 */
@Service
public class CapacityLockService {

  private final DailyCapacityLockRepository lockRepository;

  public CapacityLockService(DailyCapacityLockRepository lockRepository) {
    this.lockRepository = lockRepository;
  }

  /**
   * Ensures the lock row exists via {@code INSERT IGNORE} and acquires a {@code PESSIMISTIC_WRITE}
   * lock within the caller's active transaction.
   */
  @Transactional(propagation = Propagation.MANDATORY)
  public DailyCapacityLock acquireLock(LocalDate checkInDate, KennelType kennelType) {
    lockRepository.insertIgnore(checkInDate, kennelType.name());
    return lockRepository
        .findForUpdate(checkInDate, kennelType)
        .orElseThrow(
            () ->
                new IllegalStateException(
                    "Capacity lock row missing after insertIgnore for "
                        + checkInDate
                        + " / "
                        + kennelType));
  }
}
