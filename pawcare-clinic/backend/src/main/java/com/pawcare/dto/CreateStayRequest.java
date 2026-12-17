package com.pawcare.dto;

/**
 * Request payload for creating a new boarding stay.
 */
public record CreateStayRequest(
    String petName,
    String ownerName,
    String kennelType,
    String checkInDate,
    Object nights) {}
