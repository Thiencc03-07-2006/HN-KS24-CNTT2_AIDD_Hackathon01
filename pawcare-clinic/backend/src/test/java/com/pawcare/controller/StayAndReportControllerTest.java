package com.pawcare.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.pawcare.dto.DailyReportResponse;
import com.pawcare.dto.DailyReportResponse.KennelCapacitySummary;
import com.pawcare.dto.DailyReportResponse.RevenueSummary;
import com.pawcare.dto.StayResponse;
import com.pawcare.entity.KennelType;
import com.pawcare.entity.StayStatus;
import com.pawcare.exception.ApiException;
import com.pawcare.exception.GlobalExceptionHandler;
import com.pawcare.service.ReportService;
import com.pawcare.service.StayService;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

@ExtendWith(MockitoExtension.class)
class StayAndReportControllerTest {

  @Mock private StayService stayService;
  @Mock private ReportService reportService;

  private MockMvc mockMvc;

  @BeforeEach
  void setUp() {
    mockMvc =
        MockMvcBuilders.standaloneSetup(
                new StayController(stayService), new ReportController(reportService))
            .setControllerAdvice(new GlobalExceptionHandler())
            .build();
  }

  @Test
  void createsStayAndReturns201() throws Exception {
    StayResponse created =
        new StayResponse(
            10L,
            "Corgi",
            "An",
            KennelType.SMALL,
            LocalDate.of(2026, 12, 24),
            2,
            400_000,
            0,
            0,
            0,
            null,
            StayStatus.BOOKED);
    when(stayService.createStay(any())).thenReturn(created);

    mockMvc
        .perform(
            post("/api/stays")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    "{\"petName\":\"Corgi\",\"ownerName\":\"An\",\"kennelType\":\"SMALL\","
                        + "\"checkInDate\":\"2026-12-24\",\"nights\":2}"))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.id").value(10))
        .andExpect(jsonPath("$.totalPrice").value(400000));
  }

  @Test
  void returns400JsonOnNonNumericIdAndInvalidStatus() throws Exception {
    mockMvc
        .perform(post("/api/stays/abc/cancel"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").exists());

    when(stayService.listStays(null, "WRONG"))
        .thenThrow(new ApiException(HttpStatus.BAD_REQUEST, "Invalid status"));
    mockMvc
        .perform(get("/api/stays").param("status", "WRONG"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("Invalid status"));
  }

  @Test
  void completesStayWithoutRequestBody() throws Exception {
    StayResponse completed =
        new StayResponse(
            1L,
            "Milo",
            "Anh",
            KennelType.SMALL,
            LocalDate.of(2026, 12, 25),
            2,
            400_000,
            0,
            0,
            0,
            400_000,
            StayStatus.COMPLETED);
    when(stayService.completeStay(eq(1L), any())).thenReturn(completed);

    mockMvc
        .perform(post("/api/stays/1/complete"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("COMPLETED"))
        .andExpect(jsonPath("$.finalAmount").value(400000));
  }

  @Test
  void returnsDailyReportAndRejectsMissingReportDate() throws Exception {
    DailyReportResponse report =
        new DailyReportResponse(
            LocalDate.of(2026, 12, 26),
            Map.of(
                KennelType.SMALL, new KennelCapacitySummary(4, 4, 0),
                KennelType.LARGE, new KennelCapacitySummary(4, 0, 4)),
            new RevenueSummary(0, 0, 0, 0, 0));
    when(reportService.getDailyReport("2026-12-26")).thenReturn(report);

    mockMvc
        .perform(get("/api/reports/daily").param("reportDate", "2026-12-26"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.capacity.SMALL.bookedCount").value(4))
        .andExpect(jsonPath("$.capacity.LARGE.availableCount").value(4));

    when(reportService.getDailyReport(null))
        .thenThrow(new ApiException(HttpStatus.BAD_REQUEST, "reportDate must not be empty"));
    mockMvc
        .perform(get("/api/reports/daily"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("reportDate must not be empty"));
  }

  @Test
  void returnsRescheduleHistoryList() throws Exception {
    when(stayService.getRescheduleHistory(2L)).thenReturn(List.of());
    mockMvc
        .perform(get("/api/stays/2/reschedules"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$").isArray());
  }
}
