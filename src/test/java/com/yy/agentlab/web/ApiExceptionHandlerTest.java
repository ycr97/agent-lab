package com.yy.agentlab.web;

import com.yy.agentlab.web.dto.ErrorResponse;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class ApiExceptionHandlerTest {

    private final ApiExceptionHandler handler = new ApiExceptionHandler();

    @Test
    void mapsApiExceptionToConfiguredStatusAndCode() {
        ResponseEntity<ErrorResponse> response = handler.handleApiException(
                new ApiException(HttpStatus.NOT_FOUND, "DOCUMENT_NOT_FOUND", "Document not found")
        );

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getBody())
                .isNotNull()
                .satisfies(body -> {
                    assertThat(body.code()).isEqualTo("DOCUMENT_NOT_FOUND");
                    assertThat(body.message()).isEqualTo("Document not found");
                });
    }

    @Test
    void mapsIllegalArgumentToBadRequest() {
        ResponseEntity<ErrorResponse> response = handler.handleBadRequest(new IllegalArgumentException("missing file"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody())
                .isNotNull()
                .satisfies(body -> {
                    assertThat(body.code()).isEqualTo("INVALID_REQUEST");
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
                    assertThat(body.code()).isEqualTo("VALIDATION_FAILED");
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
                    assertThat(body.code()).isEqualTo("OPERATION_FAILED");
                    assertThat(body.message()).isEqualTo("conversation closed");
                    assertThat(body.timestamp()).isNotNull();
                });
    }
}
