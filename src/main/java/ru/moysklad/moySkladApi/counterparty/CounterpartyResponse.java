package ru.moysklad.moySkladApi.counterparty;

import java.util.UUID;

public record CounterpartyResponse(
        UUID id,
        String name,
        String email,
        String phone,
        String inn,
        String description,
        Boolean archived
) {}
