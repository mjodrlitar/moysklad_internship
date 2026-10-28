package ru.moysklad.moySkladApi.exceptions;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientResponseException;

@RestControllerAdvice
public class GlobalExceptionHandler {
    //handling both 4xx and 5xx error types
    @ExceptionHandler
    public ResponseEntity<String> handleUpstreamError(RestClientResponseException e) {
        return ResponseEntity
                .status(e.getStatusCode().value())
                .contentType(MediaType.APPLICATION_JSON)
                .body(e.getResponseBodyAsString());
    }

    //timeout/bad gateway/connection refused etc
    @ExceptionHandler
    public ResponseEntity<String> handleResourceUnavailableError(ResourceAccessException e) {
        return ResponseEntity
                .status(HttpStatus.GATEWAY_TIMEOUT)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"message\":\"MoySklad server is unavailable\"}");
    }

    @ExceptionHandler
    public ResponseEntity<ProblemDetail> handleInvalidArgument(IllegalArgumentException e) {
        return errorResponse(
            HttpStatus.BAD_REQUEST,
            "One or more request values are invalid. Please check the submitted data."
        );
    }

    @ExceptionHandler
    public ResponseEntity<ProblemDetail> handleUnreadableRequestBody(HttpMessageNotReadableException e) {
        return errorResponse(
            HttpStatus.BAD_REQUEST,
            "The request body could not be read. Please check the JSON format and field values."
        );
    }

    @ExceptionHandler
    public ResponseEntity<ProblemDetail> handleArgumentTypeMismatch(MethodArgumentTypeMismatchException e) {
        return errorResponse(
            HttpStatus.BAD_REQUEST,
            "Parameter '" + e.getName() + "' has an invalid format or value."
        );
    }

    @ExceptionHandler
    public ResponseEntity<ProblemDetail> handleDataIntegrityViolation(DataIntegrityViolationException e) {
        return errorResponse(
            HttpStatus.CONFLICT,
            "The data could not be saved because it conflicts with an existing record or constraint."
        );
    }

    private ResponseEntity<ProblemDetail> errorResponse(HttpStatus status, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(status.getReasonPhrase());
        return ResponseEntity.status(status)
            .contentType(MediaType.APPLICATION_PROBLEM_JSON)
            .body(problem);
    }
}
