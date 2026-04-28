package com.example.javaagent.web;

import com.example.javaagent.web.dto.ErrorResponse;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class ApiExceptionHandlerTest {

    private final ApiExceptionHandler handler = new ApiExceptionHandler();

    @Test
    void mapsIllegalArgumentToBadRequest() {
        ResponseEntity<ErrorResponse> response = handler.handleBadRequest(new IllegalArgumentException("missing file"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody())
                .isNotNull()
                .satisfies(body -> {
                    assertThat(body.code()).isEqualTo("bad_request");
                    assertThat(body.message()).isEqualTo("missing file");
                    assertThat(body.timestamp()).isNotNull();
                });
    }

    @Test
    void mapsValidationFailureToBadRequest() {
        ResponseEntity<ErrorResponse> response = handler.handleValidation(mock(MethodArgumentNotValidException.class));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody())
                .isNotNull()
                .satisfies(body -> {
                    assertThat(body.code()).isEqualTo("validation_failed");
                    assertThat(body.message()).isEqualTo("Request validation failed");
                    assertThat(body.timestamp()).isNotNull();
                });
    }

    @Test
    void mapsIllegalStateToConflict() {
        ResponseEntity<ErrorResponse> response = handler.handleConflict(new IllegalStateException("conversation closed"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody())
                .isNotNull()
                .satisfies(body -> {
                    assertThat(body.code()).isEqualTo("operation_failed");
                    assertThat(body.message()).isEqualTo("conversation closed");
                    assertThat(body.timestamp()).isNotNull();
                });
    }
}
