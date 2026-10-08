package ru.moysklad.moySkladApi.counterparty;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record MoySkladApiCounterPartyRequest(
        String name,
        String companyType,
        String legalTitle,
        String legalAddress,
        String inn,
        String kpp,
        String email,
        String phone,
        String description
){}

