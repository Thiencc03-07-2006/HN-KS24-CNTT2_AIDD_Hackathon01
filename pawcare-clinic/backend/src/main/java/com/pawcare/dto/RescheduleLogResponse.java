package com.pawcare.dto;

import com.pawcare.entity.RescheduleLog;
import java.time.LocalDate;

/**
 * API representation of a reschedule audit log entry.
 */
public record RescheduleLogResponse(
    Long id,
    Long stayId,
    LocalDate oldCheckInDate,
    LocalDate newCheckInDate,
    Integer daysInAdvance,
    Integer fee,
    LocalDate performedAt) {

  public static RescheduleLogResponse from(RescheduleLog log) {
    return new RescheduleLogResponse(
        log.getId(),
        log.getStay().getId(),
        log.getOldCheckInDate(),
        log.getNewCheckInDate(),
        log.getDaysInAdvance(),
        log.getFee(),
        log.getPerformedAt());
  }
}
