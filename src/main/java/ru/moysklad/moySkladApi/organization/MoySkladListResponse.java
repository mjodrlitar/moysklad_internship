package ru.moysklad.moySkladApi.organization;

import java.util.List;

public record MoySkladListResponse<T>(
        List<T> rows
) {}
