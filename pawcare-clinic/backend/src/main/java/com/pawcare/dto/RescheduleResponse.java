package com.pawcare.dto;

import java.util.List;

/**
 * Response payload returned after a successful reschedule operation.
 */
public record RescheduleResponse(
    StayResponse stay, int fee, List<RescheduleLogResponse> history) {}
