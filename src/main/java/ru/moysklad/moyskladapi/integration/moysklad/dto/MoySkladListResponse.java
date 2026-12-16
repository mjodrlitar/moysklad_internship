package ru.moysklad.moyskladapi.integration.moysklad.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record MoySkladListResponse<T>(
        List<T> rows
) {}
