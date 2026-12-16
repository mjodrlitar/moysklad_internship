package ru.moysklad.moyskladapi.organization.api.dto;

// what data a client can retrieve from the server via its controller

import java.util.UUID;

public record OrganizationResponse(
    UUID id,
    Boolean shared,
    String name,
    String legalTitle,
    Boolean archived,
    String email
) {}
