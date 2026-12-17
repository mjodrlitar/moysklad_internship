package ru.moysklad.moyskladapi.product.api.dto;

public record AlcoholicProductData(
    Boolean excise,
    Integer type,
    Double strength,
    Double volume
) {}
