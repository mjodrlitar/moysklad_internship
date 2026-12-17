package ru.moysklad.moyskladapi.counterparty.integration.moysklad.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record MoySkladApiCounterpartyRequest(
        @NotBlank
        String name,

        @NotBlank
        String companyType,

        @NotBlank
        String legalTitle,

        @NotBlank
        String legalAddress,

        @NotBlank
        String inn,

        String kpp,

        @Email
        String email,

        @NotBlank
        String phone,

        String description
){}

