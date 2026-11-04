package ru.moysklad.moySkladApi.product.strategy;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import ru.moysklad.moySkladApi.product.ProductClient;
import ru.moysklad.moySkladApi.product.dto.MoySkladApiProductRequest;
import ru.moysklad.moySkladApi.product.dto.MoySkladApiProductResponse;
import ru.moysklad.moySkladApi.product.dto.ProductRequest;
import ru.moysklad.moySkladApi.product.dto.ProductResponse;
import ru.moysklad.moySkladApi.product.entity.ProductType;
import ru.moysklad.moySkladApi.product.entity.ServiceEntity;
import ru.moysklad.moySkladApi.product.repo.ServiceRepository;

@Component
public class ServiceProductStrategy implements ProductStrategy {
    private final ServiceRepository repository;
    private final ProductClient productClient;

    public ServiceProductStrategy(ServiceRepository repository, ProductClient productClient) {
        this.repository = repository;
        this.productClient = productClient;
    }

    @Override
    public ProductType type() {
        return ProductType.SERVICE;
    }

    @Override
    public ProductResponse handle(ProductRequest request) {
        if (!(request instanceof ProductRequest.ServiceRequest serviceRequest)
            || request.getType() != type()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Request type does not match product subtype");
        }
        ServiceEntity saved = repository.save(toEntity(serviceRequest));
        MoySkladApiProductResponse upstream = productClient.create(toMoySkladRequest(saved));
        applyMoySkladIdentity(saved, upstream);
        return toResponse(repository.save(saved));
    }

    private ServiceEntity toEntity(ProductRequest.ServiceRequest request) {
        requireRequestType(request);
        ServiceEntity entity = new ServiceEntity();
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

    private MoySkladApiProductRequest toMoySkladRequest(ServiceEntity service) {
        return new MoySkladApiProductRequest.ServiceRequest(
            service.getName(),
            service.getCode(),
            service.getDescription(),
            service.getPrice()
        );
    }

    private ProductResponse toResponse(ServiceEntity service) {
        return new ProductResponse.ServiceResponse(
            service.getId(),
            service.getName(),
            service.getDescription(),
            service.getPrice()
        );
    }

    private void applyMoySkladIdentity(ServiceEntity entity, MoySkladApiProductResponse response) {
        if (response == null || response.getId() == null) {
            throw new IllegalStateException("MoySklad returned an empty product response or omitted its id");
        }
        entity.setMoySkladId(response.getId());
        if (response.getAccountId() != null) {
            entity.setAccountId(response.getAccountId());
        }
    }
}
