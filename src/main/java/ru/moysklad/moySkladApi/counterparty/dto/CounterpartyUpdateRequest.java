package ru.moysklad.moySkladApi.counterparty.dto;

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

