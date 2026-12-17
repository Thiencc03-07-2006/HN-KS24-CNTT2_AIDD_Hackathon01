package com.pawcare.service;

import com.pawcare.exception.ApiException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.regex.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/**
 * Strict {@code YYYY-MM-DD} calendar date parser rejecting invalid formats and nonexistent dates.
 */
@Component
public class DateParser {

  private static final Pattern ISO_DATE_PATTERN = Pattern.compile("^\\d{4}-\\d{2}-\\d{2}$");
  private static final DateTimeFormatter STRICT_FORMATTER =
      DateTimeFormatter.ofPattern("uuuu-MM-dd").withResolverStyle(ResolverStyle.STRICT);

  /**
   * Parses a raw date string strictly into a {@link LocalDate}.
   *
   * @throws ApiException with HTTP 400 if null, blank, malformed, or nonexistent calendar date.
   */
  public LocalDate parseStrict(String rawDate, String fieldName) {
    if (rawDate == null || rawDate.trim().isEmpty()) {
      throw new ApiException(HttpStatus.BAD_REQUEST, fieldName + " must not be empty");
    }
    String trimmed = rawDate.trim();
    if (!ISO_DATE_PATTERN.matcher(trimmed).matches()) {
      throw new ApiException(
          HttpStatus.BAD_REQUEST, fieldName + " must be in YYYY-MM-DD format");
    }
    try {
      return LocalDate.parse(trimmed, STRICT_FORMATTER);
    } catch (DateTimeParseException ex) {
      throw new ApiException(HttpStatus.BAD_REQUEST, fieldName + " is not a valid calendar date");
    }
  }
}
