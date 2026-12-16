package ru.moysklad.moyskladapi.product.application.strategy;

import ru.moysklad.moyskladapi.product.api.dto.ProductRequest;
import ru.moysklad.moyskladapi.product.api.dto.ProductResponse;
import ru.moysklad.moyskladapi.product.integration.moysklad.dto.MoySkladApiProductRequest;
import ru.moysklad.moyskladapi.product.persistence.entity.ProductEntity;
import ru.moysklad.moyskladapi.product.persistence.entity.ProductType;

public interface ProductStrategy {
    ProductType type();

    //saves the product locally, without a MoySklad id - the sync happens asynchronously
    ProductResponse create(ProductRequest request);

    //builds the API/cache snapshot; bundle components must be read inside a transaction
    ProductResponse toResponse(ProductEntity product);

    //builds the MoySklad request for an already saved product. must be called inside a transaction:
    //bundle components are loaded lazily
    MoySkladApiProductRequest toMoySkladRequest(ProductEntity product);
}
