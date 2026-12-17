package com.pawcare.exception;

import static org.assertj.core.api.Assertions.assertThat;

import com.pawcare.dto.ErrorResponse;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

class GlobalExceptionHandlerTest {

  private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

  @Test
  void mapsApiExceptionToExpectedStatusAndErrorJson() {
    ResponseEntity<ErrorResponse> response =
        handler.handleApiException(new ApiException(HttpStatus.CONFLICT, "Capacity full"));

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    assertThat(response.getBody()).isNotNull();
    assertThat(response.getBody().error()).isEqualTo("Capacity full");
  }

  @Test
  void mapsUnexpectedExceptionTo500WithoutLeakingDetails() {
    ResponseEntity<ErrorResponse> response =
        handler.handleUnexpected(new RuntimeException("sensitive internal detail"));

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
    assertThat(response.getBody()).isNotNull();
    assertThat(response.getBody().error()).isEqualTo("Internal server error");
  }
}
