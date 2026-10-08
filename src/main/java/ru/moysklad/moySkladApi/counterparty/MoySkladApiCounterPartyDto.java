package ru.moysklad.moySkladApi.counterparty;


import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.time.LocalDateTime;
import java.util.UUID;

@JsonIgnoreProperties(ignoreUnknown = true)
public record MoySkladApiCounterPartyDto(
    UUID id,
    UUID accountId,
    Boolean shared,

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss.SSS")
    LocalDateTime updated,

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
