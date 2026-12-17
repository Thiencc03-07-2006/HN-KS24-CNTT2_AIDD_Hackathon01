package com.pawcare.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.pawcare.exception.ApiException;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class DateParserTest {

  private final DateParser dateParser = new DateParser();

  @Test
  void parsesValidIsoDate() {
    LocalDate parsed = dateParser.parseStrict("2026-12-20", "checkInDate");
    assertThat(parsed).isEqualTo(LocalDate.of(2026, 12, 20));
  }

  @Test
  void rejectsNonexistentCalendarDates() {
    assertThatThrownBy(() -> dateParser.parseStrict("2026-02-31", "checkInDate"))
        .isInstanceOf(ApiException.class)
        .satisfies(
            ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));

    assertThatThrownBy(() -> dateParser.parseStrict("2026-02-29", "checkInDate"))
        .isInstanceOf(ApiException.class)
        .satisfies(
            ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));
  }

  @Test
  void rejectsMalformedOrEmptyDates() {
    for (String bad : new String[] {null, "", "   ", "2026-2-5", "20-12-2026", "2026-12-20T00:00"}) {
      assertThatThrownBy(() -> dateParser.parseStrict(bad, "reportDate"))
          .isInstanceOf(ApiException.class)
          .satisfies(
              ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));
    }
  }
}
