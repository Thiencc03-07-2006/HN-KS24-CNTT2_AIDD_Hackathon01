package com.pawcare.service;

import com.pawcare.repository.StayRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Idempotent startup backfill for legacy {@code COMPLETED} stays missing {@code final_amount}.
 */
@Service
public class CompletedStayBackfillService {

  private final StayRepository stayRepository;

  public CompletedStayBackfillService(StayRepository stayRepository) {
    this.stayRepository = stayRepository;
  }

  @Transactional
  public int backfillCompletedFinalAmounts() {
    return stayRepository.backfillCompletedFinalAmounts();
  }
}
