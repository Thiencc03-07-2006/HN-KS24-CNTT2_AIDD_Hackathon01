package com.pawcare.exception;

import org.springframework.http.HttpStatus;

/**
 * Business or validation exception mapped to a consistent HTTP status and error message.
 */
public class ApiException extends RuntimeException {

  private final HttpStatus status;

  public ApiException(HttpStatus status, String message) {
    super(message);
    this.status = status;
  }

  public HttpStatus getStatus() {
    return status;
  }
}
