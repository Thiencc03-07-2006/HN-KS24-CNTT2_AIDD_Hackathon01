package com.pawcare.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.stereotype.Component;

/**
 * Runs idempotent {@code final_amount} backfill after Hibernate DDL initialization and before the
 * embedded web server starts accepting requests.
 */
@Component
public class CompletedStayBackfillRunner implements SmartInitializingSingleton {

  private static final Logger log = LoggerFactory.getLogger(CompletedStayBackfillRunner.class);

  private final CompletedStayBackfillService backfillService;

  public CompletedStayBackfillRunner(CompletedStayBackfillService backfillService) {
    this.backfillService = backfillService;
  }

  @Override
  public void afterSingletonsInstantiated() {
    int updatedRows = backfillService.backfillCompletedFinalAmounts();
    if (updatedRows > 0) {
      log.info("Backfilled final_amount for {} COMPLETED stay(s)", updatedRows);
    }
  }
}
