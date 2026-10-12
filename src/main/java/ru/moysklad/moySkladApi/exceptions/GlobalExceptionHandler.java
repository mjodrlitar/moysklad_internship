package ru.moysklad.moySkladApi.exceptions;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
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
}


