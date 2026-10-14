package ru.moysklad.moySkladApi.product.strategy;

import org.springframework.stereotype.Component;
import ru.moysklad.moySkladApi.product.dto.MoySkladApiProductRequest;
import ru.moysklad.moySkladApi.product.dto.ProductRequest;
import ru.moysklad.moySkladApi.product.dto.ProductResponse;
import ru.moysklad.moySkladApi.product.entity.ProductEntity;
import ru.moysklad.moySkladApi.product.entity.ProductType;
import ru.moysklad.moySkladApi.product.entity.ServiceEntity;

@Component
public class ServiceProductStrategy extends AbstractProductStrategy {
    @Override
    public ProductType type() {
        return ProductType.SERVICE;
    }

    @Override
    public ProductEntity toEntity(ProductRequest request) {
        requireServiceRequest(request);
        ServiceEntity entity = new ServiceEntity();
        copyRequestFields(entity, request);
        return entity;
    }

    @Override
    public ProductEntity updateEntity(ProductEntity existing, ProductRequest request) {
        requireMatchingType(existing, request);
        ProductEntity updated = toEntity(request);
        preserveLocalFields(updated, existing);
        return updated;
    }

    @Override
    public MoySkladApiProductRequest toMoySkladRequest(ProductEntity entity) {
        if (!(entity instanceof ServiceEntity service)) {
            throw new IllegalArgumentException("SERVICE type requires ServiceEntity");
        }
        return new MoySkladApiProductRequest.ServiceRequest(
            service.getName(),
            service.getCode(),
            service.getDescription(),
            service.getPrice()
        );
    }

    @Override
    public ProductResponse toResponse(ProductEntity entity) {
        if (!(entity instanceof ServiceEntity service)) {
            throw new IllegalArgumentException("SERVICE type requires ServiceEntity");
        }
        return new ProductResponse.ServiceResponse(
            service.getId(),
            service.getName(),
            service.getDescription(),
            service.getPrice()
        );
    }

    private void requireServiceRequest(ProductRequest request) {
        if (!(request instanceof ProductRequest.ServiceRequest)
            || request.getType() != ProductType.SERVICE) {
            throw new IllegalArgumentException("SERVICE type requires ServiceRequest");
        }
    }
}
