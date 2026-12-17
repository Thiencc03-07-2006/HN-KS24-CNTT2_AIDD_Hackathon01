package com.pawcare.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.pawcare.dto.CompleteStayRequest;
import com.pawcare.dto.CreateStayRequest;
import com.pawcare.dto.DailyReportResponse;
import com.pawcare.dto.RescheduleRequest;
import com.pawcare.dto.RescheduleResponse;
import com.pawcare.dto.StayResponse;
import com.pawcare.entity.KennelType;
import com.pawcare.entity.StayStatus;
import com.pawcare.exception.ApiException;
import com.pawcare.service.ReportService;
import com.pawcare.service.StayService;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariables;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * End-to-end service integration tests on real MySQL 8 ({@code pawcare_test}).
 */
@SpringBootTest
@EnabledIfEnvironmentVariables({
  @EnabledIfEnvironmentVariable(named = "DB_URL", matches = ".*/pawcare_test(\\?.*)?$"),
  @EnabledIfEnvironmentVariable(named = "DB_PASSWORD", matches = ".+")
})
class MySqlEndToEndIntegrationTest {

  private static final LocalDate RANGE_START = LocalDate.of(2099, 2, 1);
  private static final LocalDate RANGE_END = LocalDate.of(2099, 2, 28);

  @Autowired private JdbcTemplate jdbcTemplate;
  @Autowired private StayService stayService;
  @Autowired private ReportService reportService;

  @BeforeEach
  void verifyTestDb() {
    String db = jdbcTemplate.queryForObject("SELECT DATABASE()", String.class);
    assertThat(db).isEqualTo("pawcare_test");
    cleanup();
  }

  @AfterEach
  void cleanup() {
    jdbcTemplate.update(
        "DELETE rl FROM reschedule_logs rl INNER JOIN stays s ON rl.stay_id = s.id "
            + "WHERE s.check_in_date BETWEEN ? AND ?",
        RANGE_START,
        RANGE_END);
    jdbcTemplate.update(
        "DELETE FROM stays WHERE check_in_date BETWEEN ? AND ?", RANGE_START, RANGE_END);
    jdbcTemplate.update(
        "DELETE FROM daily_capacity_locks WHERE check_in_date BETWEEN ? AND ?",
        RANGE_START,
        RANGE_END);
  }

  @Test
  void fullLifecycleBookingCapacityCancelRescheduleCheckoutAndReport() {
    // 1. Fill SMALL capacity on 2099-02-10 (4/4), 5th rejected 409, LARGE allowed 201
    for (int i = 1; i <= 4; i++) {
      stayService.createStay(
          new CreateStayRequest("Small" + i, "Owner" + i, "SMALL", "2099-02-10", 2));
    }
    assertThatThrownBy(
            () ->
                stayService.createStay(
                    new CreateStayRequest("Small5", "Owner5", "SMALL", "2099-02-10", 2)))
        .isInstanceOf(ApiException.class)
        .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.CONFLICT));

    StayResponse large =
        stayService.createStay(new CreateStayRequest("Large1", "OwnerL", "LARGE", "2099-02-10", 3));
    assertThat(large.totalPrice()).isEqualTo(750_000);

    // 2. Reschedule LARGE twice, 3rd rejected 409, history persisted
    RescheduleResponse r1 =
        stayService.rescheduleStay(large.id(), new RescheduleRequest("2099-02-15"));
    assertThat(r1.fee()).isZero();
    assertThat(r1.history()).hasSize(1);

    RescheduleResponse r2 =
        stayService.rescheduleStay(large.id(), new RescheduleRequest("2099-02-16"));
    assertThat(r2.stay().rescheduleCount()).isEqualTo(2);
    assertThat(r2.history()).hasSize(2);

    assertThatThrownBy(
            () -> stayService.rescheduleStay(large.id(), new RescheduleRequest("2099-02-17")))
        .isInstanceOf(ApiException.class)
        .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.CONFLICT));

    // 3. Complete with PAW10 -> 10% of 750000 = 75000, finalAmount = 675000, then terminal 409
    StayResponse completed =
        stayService.completeStay(large.id(), new CompleteStayRequest("PAW10"));
    assertThat(completed.status()).isEqualTo(StayStatus.COMPLETED);
    assertThat(completed.discount()).isEqualTo(75_000);
    assertThat(completed.finalAmount()).isEqualTo(675_000);

    assertThatThrownBy(() -> stayService.cancelStay(large.id()))
        .isInstanceOf(ApiException.class)
        .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.CONFLICT));

    // 4. Daily report matches MySQL state
    DailyReportResponse report16 = reportService.getDailyReport("2099-02-16");
    assertThat(report16.capacity().get(KennelType.LARGE).bookedCount()).isZero();
    assertThat(report16.revenue().completedCount()).isEqualTo(1L);
    assertThat(report16.revenue().totalRevenue()).isEqualTo(675_000L);

    // 5. Filter by petName with spaces and mixed case
    List<StayResponse> found = stayService.listStays("  large1  ", "COMPLETED");
    assertThat(found).hasSize(1);
    assertThat(found.get(0).id()).isEqualTo(large.id());
  }
}
