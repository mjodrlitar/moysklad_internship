package ru.moysklad.moySkladApi.exceptions.validationError;

import java.util.List;

public record ValidationErrorResponse(
    List<Violation> violations
) {}

record Violation(
    String fieldName,
    String message
) {}