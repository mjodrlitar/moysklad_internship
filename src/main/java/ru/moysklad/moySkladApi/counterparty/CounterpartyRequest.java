package ru.moysklad.moySkladApi.counterparty;

public record CounterpartyRequest(
        String name,
        String companyType,
        String legalTitle,
        String legalAddress,
        String inn,
        String kpp,
        String email,
        String phone,
        String description
) {}