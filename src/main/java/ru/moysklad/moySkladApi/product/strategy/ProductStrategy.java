package ru.moysklad.moySkladApi.product.strategy;

import ru.moysklad.moySkladApi.product.dto.MoySkladApiProductRequest;
import ru.moysklad.moySkladApi.product.dto.ProductRequest;
import ru.moysklad.moySkladApi.product.dto.ProductResponse;
import ru.moysklad.moySkladApi.product.entity.ProductEntity;
import ru.moysklad.moySkladApi.product.entity.ProductType;

public interface ProductStrategy {
    ProductType type();

    ProductEntity toEntity(ProductRequest request);

    ProductEntity updateEntity(ProductEntity existing, ProductRequest request);

    MoySkladApiProductRequest toMoySkladRequest(ProductEntity entity);

    ProductResponse toResponse(ProductEntity entity);
}
