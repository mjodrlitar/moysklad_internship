package ru.moysklad.moyskladapi.counterparty.api.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record CounterpartyRequest(
        @NotBlank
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