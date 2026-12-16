package ru.moysklad.moyskladapi.counterparty.integration.moysklad.dto;


import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotBlank;

import java.time.LocalDateTime;
import java.util.UUID;

@JsonIgnoreProperties(ignoreUnknown = true)
public record MoySkladApiCounterpartyResponse(
    UUID id,
    UUID accountId,
    Boolean shared,

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss.SSS")
    LocalDateTime updated,

    @NotBlank
    String name,

    String externalCode,
    Boolean archived,

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss.SSS")
    LocalDateTime created,

    String legalTitle,
    String legalAddress,
    String inn,
    String kpp,
    String email,
    String phone,
    String description,
    Integer salesAmount
) {}
