package com.pawcare.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.pawcare.exception.ApiException;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class SystemDateProviderTest {

  private final DateParser dateParser = new DateParser();

  @Test
  void exposesConfiguredBusinessDate() {
    SystemDateProvider provider = new SystemDateProvider("2026-12-20", dateParser);
    assertThat(provider.getToday()).isEqualTo(LocalDate.of(2026, 12, 20));
  }

  @Test
  void failsFastWhenConfiguredTodayIsInvalid() {
    assertThatThrownBy(() -> new SystemDateProvider("2026-02-31", dateParser))
        .isInstanceOf(ApiException.class);
  }
}
