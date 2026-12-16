package ru.moysklad.moyskladapi.counterparty.api.dto;

import jakarta.validation.constraints.Email;

public record CounterpartyUpdateRequest(
        String name,
        String companyType,
        String legalTitle,
        String legalAddress,
        String inn,
        String kpp,

        @Email
        String email,

        String phone,
        String description
) {}

