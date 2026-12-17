package com.pawcare.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.pawcare.entity.DailyCapacityLock;
import com.pawcare.entity.KennelType;
import com.pawcare.entity.RescheduleLog;
import com.pawcare.entity.Stay;
import com.pawcare.entity.StayStatus;
import com.pawcare.repository.DailyCapacityLockRepository;
import com.pawcare.repository.RescheduleLogRepository;
import com.pawcare.repository.StayRepository;
import com.pawcare.service.CapacityLockService;
import com.pawcare.service.CompletedStayBackfillRunner;
import com.pawcare.service.CompletedStayBackfillService;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariables;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Real MySQL 8 integration tests for Phase 2.5. Executes only when {@code DB_URL} targets {@code
 * pawcare_test} and {@code DB_PASSWORD} is present in the process environment.
 */
@SpringBootTest
@EnabledIfEnvironmentVariables({
  @EnabledIfEnvironmentVariable(named = "DB_URL", matches = ".*/pawcare_test(\\?.*)?$"),
  @EnabledIfEnvironmentVariable(named = "DB_PASSWORD", matches = ".+")
})
class MySqlPhase25IntegrationTest {

  private static final LocalDate TEST_DATE_START = LocalDate.of(2099, 1, 10);
  private static final LocalDate TEST_DATE_END = LocalDate.of(2099, 1, 20);

  @Autowired private JdbcTemplate jdbcTemplate;
  @Autowired private StayRepository stayRepository;
  @Autowired private RescheduleLogRepository rescheduleLogRepository;
  @Autowired private DailyCapacityLockRepository lockRepository;
  @Autowired private CapacityLockService capacityLockService;
  @Autowired private CompletedStayBackfillService backfillService;
  @Autowired private CompletedStayBackfillRunner backfillRunner;
  @Autowired private TransactionTemplate transactionTemplate;

  @BeforeEach
  void verifyIsolatedTestDatabase() {
    String currentDb = jdbcTemplate.queryForObject("SELECT DATABASE()", String.class);
    assertThat(currentDb).isEqualTo("pawcare_test");
    cleanupTestRange();
  }

  @AfterEach
  void cleanupTestRange() {
    jdbcTemplate.update(
        "DELETE rl FROM reschedule_logs rl INNER JOIN stays s ON rl.stay_id = s.id "
            + "WHERE s.check_in_date BETWEEN ? AND ?",
        TEST_DATE_START,
        TEST_DATE_END);
    jdbcTemplate.update(
        "DELETE FROM stays WHERE check_in_date BETWEEN ? AND ?",
        TEST_DATE_START,
        TEST_DATE_END);
    jdbcTemplate.update(
        "DELETE FROM daily_capacity_locks WHERE check_in_date BETWEEN ? AND ?",
        TEST_DATE_START,
        TEST_DATE_END);
  }

  @Test
  void b1_schemaDefaultsNullableFkAndUniqueConstraintMatchSpec() {
    Map<String, Map<String, Object>> stayCols =
        jdbcTemplate
            .queryForList(
                "SELECT COLUMN_NAME, COLUMN_DEFAULT, IS_NULLABLE "
                    + "FROM information_schema.COLUMNS "
                    + "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'stays'")
            .stream()
            .collect(
                java.util.stream.Collectors.toMap(
                    row -> (String) row.get("COLUMN_NAME"), row -> row));

    assertThat(stayCols)
        .containsKeys("reschedule_count", "total_fee", "discount", "final_amount");
    assertThat(stayCols.get("reschedule_count").get("COLUMN_DEFAULT")).isEqualTo("0");
    assertThat(stayCols.get("total_fee").get("COLUMN_DEFAULT")).isEqualTo("0");
    assertThat(stayCols.get("discount").get("COLUMN_DEFAULT")).isEqualTo("0");
    assertThat(stayCols.get("reschedule_count").get("IS_NULLABLE")).isEqualTo("NO");
    assertThat(stayCols.get("final_amount").get("IS_NULLABLE")).isEqualTo("YES");

    Integer fkCount =
        jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM information_schema.KEY_COLUMN_USAGE "
                + "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'reschedule_logs' "
                + "AND COLUMN_NAME = 'stay_id' AND REFERENCED_TABLE_NAME = 'stays'",
            Integer.class);
    assertThat(fkCount).isEqualTo(1);

    List<Map<String, Object>> uniqueCols =
        jdbcTemplate.queryForList(
            "SELECT COLUMN_NAME FROM information_schema.STATISTICS "
                + "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'daily_capacity_locks' "
                + "AND INDEX_NAME = 'uk_daily_capacity_lock' AND NON_UNIQUE = 0 "
                + "ORDER BY SEQ_IN_INDEX");
    assertThat(uniqueCols)
        .extracting(m -> m.get("COLUMN_NAME"))
        .containsExactly("check_in_date", "kennel_type");
  }

  @Test
  void b2_capacityLockIsIdempotentIndependentAndSerializesConcurrentTransactions()
      throws Exception {
    LocalDate date1 = LocalDate.of(2099, 1, 10);
    LocalDate date2 = LocalDate.of(2099, 1, 11);

    transactionTemplate.executeWithoutResult(
        status -> {
          DailyCapacityLock first = capacityLockService.acquireLock(date1, KennelType.SMALL);
          DailyCapacityLock second = capacityLockService.acquireLock(date1, KennelType.SMALL);
          assertThat(second.getId()).isEqualTo(first.getId());
          capacityLockService.acquireLock(date1, KennelType.LARGE);
          capacityLockService.acquireLock(date2, KennelType.SMALL);
        });

    Integer lockCount =
        jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM daily_capacity_locks WHERE check_in_date IN (?, ?)",
            Integer.class,
            date1,
            date2);
    assertThat(lockCount).isEqualTo(3);

    // Concurrent lock acquisition on a brand-new date with no existing lock row
    LocalDate concurrentDate = LocalDate.of(2099, 1, 12);
    ExecutorService pool = Executors.newFixedThreadPool(2);
    CountDownLatch ready = new CountDownLatch(2);
    CountDownLatch go = new CountDownLatch(1);
    AtomicInteger insideCriticalSection = new AtomicInteger(0);
    AtomicInteger maxConcurrentInside = new AtomicInteger(0);

    Callable<Void> task =
        () -> {
          ready.countDown();
          go.await(5, TimeUnit.SECONDS);
          transactionTemplate.executeWithoutResult(
              status -> {
                capacityLockService.acquireLock(concurrentDate, KennelType.SMALL);
                int nowInside = insideCriticalSection.incrementAndGet();
                maxConcurrentInside.accumulateAndGet(nowInside, Math::max);
                try {
                  Thread.sleep(150);
                } catch (InterruptedException e) {
                  Thread.currentThread().interrupt();
                } finally {
                  insideCriticalSection.decrementAndGet();
                }
              });
          return null;
        };

    try {
      Future<Void> f1 = pool.submit(task);
      Future<Void> f2 = pool.submit(task);
      ready.await(5, TimeUnit.SECONDS);
      go.countDown();
      f1.get(10, TimeUnit.SECONDS);
      f2.get(10, TimeUnit.SECONDS);
    } finally {
      pool.shutdownNow();
    }

    assertThat(maxConcurrentInside.get()).isEqualTo(1);
    Integer concurrentLockRows =
        jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM daily_capacity_locks WHERE check_in_date = ? AND kennel_type = 'SMALL'",
            Integer.class,
            concurrentDate);
    assertThat(concurrentLockRows).isEqualTo(1);
  }

  @Test
  void b3_capacityRulesAndConcurrentLastSlotBookingNeverExceedFour() throws Exception {
    LocalDate date = LocalDate.of(2099, 1, 13);
    List<Long> smallIds = new ArrayList<>();
    for (int i = 0; i < 4; i++) {
      Stay s = newStay("PetS" + i, KennelType.SMALL, date, StayStatus.BOOKED, 200_000);
      smallIds.add(stayRepository.save(s).getId());
    }
    stayRepository.save(newStay("PetCanc", KennelType.SMALL, date, StayStatus.CANCELLED, 200_000));
    stayRepository.save(newStay("PetComp", KennelType.SMALL, date, StayStatus.COMPLETED, 200_000));
    stayRepository.save(newStay("PetL", KennelType.LARGE, date, StayStatus.BOOKED, 250_000));

    assertThat(
            stayRepository.countByCheckInDateAndKennelTypeAndStatus(
                date, KennelType.SMALL, StayStatus.BOOKED))
        .isEqualTo(4);
    assertThat(
            stayRepository.countByCheckInDateAndKennelTypeAndStatus(
                date, KennelType.LARGE, StayStatus.BOOKED))
        .isEqualTo(1);
    assertThat(
            stayRepository.countByCheckInDateAndKennelTypeAndStatusAndIdNot(
                date, KennelType.SMALL, StayStatus.BOOKED, smallIds.get(0)))
        .isEqualTo(3);

    // Concurrent booking race for the 4th (last) slot
    LocalDate raceDate = LocalDate.of(2099, 1, 14);
    for (int i = 0; i < 3; i++) {
      stayRepository.save(newStay("Seed" + i, KennelType.SMALL, raceDate, StayStatus.BOOKED, 200_000));
    }

    ExecutorService pool = Executors.newFixedThreadPool(2);
    CountDownLatch ready = new CountDownLatch(2);
    CountDownLatch go = new CountDownLatch(1);
    AtomicInteger succeeded = new AtomicInteger(0);
    AtomicInteger rejected = new AtomicInteger(0);

    Callable<Void> bookTask =
        () -> {
          ready.countDown();
          go.await(5, TimeUnit.SECONDS);
          transactionTemplate.executeWithoutResult(
              status -> {
                capacityLockService.acquireLock(raceDate, KennelType.SMALL);
                long used =
                    stayRepository.countByCheckInDateAndKennelTypeAndStatus(
                        raceDate, KennelType.SMALL, StayStatus.BOOKED);
                if (used >= 4) {
                  rejected.incrementAndGet();
                  return;
                }
                stayRepository.save(
                    newStay("Racer", KennelType.SMALL, raceDate, StayStatus.BOOKED, 200_000));
                succeeded.incrementAndGet();
              });
          return null;
        };

    try {
      Future<Void> f1 = pool.submit(bookTask);
      Future<Void> f2 = pool.submit(bookTask);
      ready.await(5, TimeUnit.SECONDS);
      go.countDown();
      f1.get(10, TimeUnit.SECONDS);
      f2.get(10, TimeUnit.SECONDS);
    } finally {
      pool.shutdownNow();
    }

    assertThat(succeeded.get()).isEqualTo(1);
    assertThat(rejected.get()).isEqualTo(1);
    assertThat(
            stayRepository.countByCheckInDateAndKennelTypeAndStatus(
                raceDate, KennelType.SMALL, StayStatus.BOOKED))
        .isEqualTo(4);
  }

  @Test
  void b4_backfillIsIdempotentPreservesExistingAndImplementsReadinessContract() {
    assertThat(backfillRunner).isInstanceOf(SmartInitializingSingleton.class);

    LocalDate date = LocalDate.of(2099, 1, 15);
    Stay needsBackfill = newStay("MaxTest", KennelType.LARGE, date, StayStatus.COMPLETED, 500_000);
    needsBackfill.setFinalAmount(null);
    Long needsBackfillId = stayRepository.save(needsBackfill).getId();

    Stay alreadyBackfilled =
        newStay("BongTest", KennelType.SMALL, date, StayStatus.COMPLETED, 600_000);
    alreadyBackfilled.setTotalFee(90_000);
    alreadyBackfilled.setDiscount(60_000);
    alreadyBackfilled.setFinalAmount(630_000);
    Long alreadyId = stayRepository.save(alreadyBackfilled).getId();

    Stay booked = newStay("MiloTest", KennelType.SMALL, date, StayStatus.BOOKED, 400_000);
    booked.setFinalAmount(null);
    Long bookedId = stayRepository.save(booked).getId();

    Stay cancelled = newStay("KikiTest", KennelType.SMALL, date, StayStatus.CANCELLED, 200_000);
    cancelled.setFinalAmount(null);
    Long cancelledId = stayRepository.save(cancelled).getId();

    int firstPass = backfillService.backfillCompletedFinalAmounts();
    int secondPass = backfillService.backfillCompletedFinalAmounts();

    assertThat(firstPass).isGreaterThanOrEqualTo(1);
    assertThat(secondPass).isZero();
    assertThat(stayRepository.findById(needsBackfillId).orElseThrow().getFinalAmount())
        .isEqualTo(500_000);
    assertThat(stayRepository.findById(alreadyId).orElseThrow().getFinalAmount())
        .isEqualTo(630_000);
    assertThat(stayRepository.findById(bookedId).orElseThrow().getFinalAmount()).isNull();
    assertThat(stayRepository.findById(cancelledId).orElseThrow().getFinalAmount()).isNull();
  }

  @Test
  void b5_transactionRollbackLeavesNoPartialStayOrRescheduleLog() {
    LocalDate originalDate = LocalDate.of(2099, 1, 16);
    LocalDate targetDate = LocalDate.of(2099, 1, 17);
    Stay saved =
        stayRepository.save(
            newStay("RollbackPet", KennelType.SMALL, originalDate, StayStatus.BOOKED, 400_000));

    assertThatThrownBy(
            () ->
                transactionTemplate.executeWithoutResult(
                    status -> {
                      Stay managed = stayRepository.findById(saved.getId()).orElseThrow();
                      managed.setCheckInDate(targetDate);
                      managed.setRescheduleCount(1);
                      stayRepository.save(managed);

                      RescheduleLog log = new RescheduleLog();
                      log.setStay(managed);
                      log.setOldCheckInDate(originalDate);
                      log.setNewCheckInDate(targetDate);
                      log.setDaysInAdvance(5);
                      log.setFee(0);
                      log.setPerformedAt(LocalDate.of(2026, 12, 20));
                      rescheduleLogRepository.save(log);

                      throw new IllegalStateException("Simulated failure after writes");
                    }))
        .isInstanceOf(IllegalStateException.class);

    Stay reloaded = stayRepository.findById(saved.getId()).orElseThrow();
    assertThat(reloaded.getCheckInDate()).isEqualTo(originalDate);
    assertThat(reloaded.getRescheduleCount()).isZero();
    assertThat(rescheduleLogRepository.findByStayIdOrderByIdAsc(saved.getId())).isEmpty();
  }

  private Stay newStay(
      String petName,
      KennelType kennelType,
      LocalDate checkInDate,
      StayStatus status,
      int totalPrice) {
    Stay stay = new Stay();
    stay.setPetName(petName);
    stay.setOwnerName("Test Owner");
    stay.setKennelType(kennelType);
    stay.setCheckInDate(checkInDate);
    stay.setNights(2);
    stay.setTotalPrice(totalPrice);
    stay.setStatus(status);
    return stay;
  }
}
