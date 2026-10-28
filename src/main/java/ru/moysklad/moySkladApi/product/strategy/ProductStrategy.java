package ru.moysklad.moySkladApi.product.strategy;

import ru.moysklad.moySkladApi.product.dto.MoySkladApiProductRequest;
import ru.moysklad.moySkladApi.product.dto.ProductRequest;
import ru.moysklad.moySkladApi.product.dto.ProductResponse;
import ru.moysklad.moySkladApi.product.entity.ProductEntity;
import ru.moysklad.moySkladApi.product.entity.ProductType;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProductStrategy<R extends ProductRequest, E extends ProductEntity> {
    ProductType type();

    List<E> findAll();

    Optional<E> findById(UUID id);

    E save(E entity);

    void delete(E entity);

    E toEntity(R request);

    E updateEntity(E existing, R request);

    MoySkladApiProductRequest toMoySkladRequest(E entity);

    ProductResponse toResponse(E entity);
}
