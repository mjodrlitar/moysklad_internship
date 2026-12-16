package ru.moysklad.moyskladapi.web.error;

import java.util.List;

public record ValidationErrorResponse(
    List<Violation> violations
) {}

record Violation(
    String fieldName,
    String message
) {}