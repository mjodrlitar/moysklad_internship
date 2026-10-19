package ru.moysklad.moySkladApi.organization.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record MoySkladListResponse<T>(
        List<T> rows
) {}
