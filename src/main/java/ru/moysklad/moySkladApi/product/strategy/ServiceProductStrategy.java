package ru.moysklad.moySkladApi.product.strategy;

import org.springframework.stereotype.Component;
import ru.moysklad.moySkladApi.product.dto.MoySkladApiProductRequest;
import ru.moysklad.moySkladApi.product.dto.ProductRequest;
import ru.moysklad.moySkladApi.product.dto.ProductResponse;
import ru.moysklad.moySkladApi.product.entity.ProductType;
import ru.moysklad.moySkladApi.product.entity.ServiceEntity;
import ru.moysklad.moySkladApi.product.repo.ServiceRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Component
public class ServiceProductStrategy implements ProductStrategy<ProductRequest.ServiceRequest, ServiceEntity> {
    private final ServiceRepository repository;

    public ServiceProductStrategy(ServiceRepository repository) {
        this.repository = repository;
    }

    @Override
    public ProductType type() {
        return ProductType.SERVICE;
    }

    @Override
    public List<ServiceEntity> findAll() {
        return repository.findAll();
    }

    @Override
    public Optional<ServiceEntity> findById(UUID id) {
        return repository.findById(id);
    }

    @Override
    public ServiceEntity save(ServiceEntity entity) {
        return repository.save(entity);
    }

    @Override
    public void delete(ServiceEntity entity) {
        repository.delete(entity);
    }

    @Override
    public ServiceEntity toEntity(ProductRequest.ServiceRequest request) {
        requireRequestType(request);
        ServiceEntity entity = new ServiceEntity();
        applyRequest(entity, request);
        return entity;
    }

    @Override
    public ServiceEntity updateEntity(ServiceEntity entity, ProductRequest.ServiceRequest request) {
        requireRequestType(request);
        if (entity.getType() != type()) {
            throw new IllegalArgumentException("Product entity type must match " + type());
        }
        applyRequest(entity, request);
        return entity;
    }

    private void applyRequest(ServiceEntity entity, ProductRequest.ServiceRequest request) {
        entity.setName(request.getName());
        entity.setDescription(request.getDescription());
        entity.setPrice(request.getPrice());
        applySpecificFields(entity, request);
    }

    private void applySpecificFields(ServiceEntity entity, ProductRequest.ServiceRequest request) {
    }

    private void requireRequestType(ProductRequest.ServiceRequest request) {
        if (request == null || request.getType() != type()) {
            throw new IllegalArgumentException("Product request type must match " + type());
        }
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
