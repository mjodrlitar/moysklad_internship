package ru.moysklad.moyskladapi.organization.integration.moysklad.dto;

// describes a form of what we get when requesting MoySklad's API-Server

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.time.LocalDateTime;
import java.util.UUID;


@JsonIgnoreProperties(ignoreUnknown = true)
public record MoySkladApiOrganizationRequest(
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
    String email,
    Boolean payerVat,
    String director,
    String directorPosition,
    String chiefAccountant
) {}
