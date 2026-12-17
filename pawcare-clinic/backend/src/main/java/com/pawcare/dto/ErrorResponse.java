package com.pawcare.dto;

/**
 * Standard error payload returned by {@code GlobalExceptionHandler}.
 */
public record ErrorResponse(String error) {}
