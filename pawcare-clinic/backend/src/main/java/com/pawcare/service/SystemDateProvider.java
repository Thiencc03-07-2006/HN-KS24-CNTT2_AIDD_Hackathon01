package com.pawcare.service;

import java.time.LocalDate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Single source of truth for the configured business date ({@code PAWCARE_TODAY}).
 */
@Component
public class SystemDateProvider {

  private final LocalDate today;

  public SystemDateProvider(
      @Value("${pawcare.today:2026-12-20}") String configuredToday, DateParser dateParser) {
    this.today = dateParser.parseStrict(configuredToday, "pawcare.today");
  }

  public LocalDate getToday() {
    return today;
  }
}
