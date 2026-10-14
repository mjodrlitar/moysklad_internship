package ru.moysklad.moySkladApi.product.dto;

public record AlcoholicProductData(
    Boolean excise,
    Integer type,
    Double strength,
    Double volume
) {
}
