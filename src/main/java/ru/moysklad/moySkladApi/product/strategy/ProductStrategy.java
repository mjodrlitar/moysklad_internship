package ru.moysklad.moySkladApi.product.strategy;

import ru.moysklad.moySkladApi.product.dto.MoySkladApiProductRequest;
import ru.moysklad.moySkladApi.product.dto.ProductRequest;
import ru.moysklad.moySkladApi.product.dto.ProductResponse;
import ru.moysklad.moySkladApi.product.entity.ProductEntity;
import ru.moysklad.moySkladApi.product.entity.ProductType;

public interface ProductStrategy<R extends ProductRequest, E extends ProductEntity> {
    ProductType type();

    E toEntity(R request);

    E updateEntity(E existing, R request);

    MoySkladApiProductRequest toMoySkladRequest(E entity);

    ProductResponse toResponse(E entity);
}
