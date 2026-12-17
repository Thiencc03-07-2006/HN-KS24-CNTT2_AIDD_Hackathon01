package com.pawcare.dto;

/**
 * Request payload for rescheduling a stay's check-in date.
 */
public record RescheduleRequest(String newDate) {}
