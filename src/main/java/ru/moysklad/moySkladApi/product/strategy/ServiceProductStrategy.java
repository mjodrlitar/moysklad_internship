package ru.moysklad.moySkladApi.product.strategy;

import org.springframework.stereotype.Component;
import ru.moysklad.moySkladApi.product.dto.MoySkladApiProductRequest;
import ru.moysklad.moySkladApi.product.dto.ProductRequest;
import ru.moysklad.moySkladApi.product.dto.ProductResponse;
import ru.moysklad.moySkladApi.product.entity.ProductType;
import ru.moysklad.moySkladApi.product.entity.ServiceEntity;
import ru.moysklad.moySkladApi.product.repo.ServiceRepository;

@Component
public class ServiceProductStrategy
    extends AbstractProductStrategy<ProductRequest.ServiceRequest, ServiceEntity> {
    public ServiceProductStrategy(ServiceRepository repository) {
        super(repository);
    }

    @Override
    public ProductType type() {
        return ProductType.SERVICE;
    }

    @Override
    protected ServiceEntity newEntity() {
        return new ServiceEntity();
    }

    @Override
    protected void applySpecificFields(ServiceEntity entity, ProductRequest.ServiceRequest request) {
    }

    @Override
    public MoySkladApiProductRequest toMoySkladRequest(ServiceEntity service) {
        return new MoySkladApiProductRequest.ServiceRequest(
            service.getName(),
            service.getCode(),
            service.getDescription(),
            service.getPrice()
        );
    }

    @Override
    public ProductResponse toResponse(ServiceEntity service) {
        return new ProductResponse.ServiceResponse(
            service.getId(),
            service.getName(),
            service.getDescription(),
            service.getPrice()
        );
    }
}
