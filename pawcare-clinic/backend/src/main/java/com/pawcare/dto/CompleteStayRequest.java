package com.pawcare.dto;

/**
 * Optional request payload when completing a stay checkout.
 */
public record CompleteStayRequest(String loyaltyCode) {}
