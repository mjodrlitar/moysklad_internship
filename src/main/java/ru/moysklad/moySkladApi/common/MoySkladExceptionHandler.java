package ru.moysklad.moySkladApi.common;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.client.HttpClientErrorException;

@RestControllerAdvice
public class MoySkladExceptionHandler {
    public record ErrorResponse(int status, String message) {}

    @ExceptionHandler(HttpClientErrorException.class)
    public ResponseEntity<ErrorResponse> handler(HttpClientErrorException e) {
        int status = e.getStatusCode().value() == 404 ? 404 : 502;
        return ResponseEntity
                .status(status)
                .body(new ErrorResponse(status, e.getResponseBodyAsString()));
    }
}
