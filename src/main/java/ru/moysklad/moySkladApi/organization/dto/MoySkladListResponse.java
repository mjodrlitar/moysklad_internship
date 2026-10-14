package ru.moysklad.moySkladApi.organization.dto;

import java.util.List;

public record MoySkladListResponse<T>(
        List<T> rows
) {}
