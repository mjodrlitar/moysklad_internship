package ru.moysklad.moySkladApi.product.strategy;

import org.springframework.stereotype.Component;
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
        ProductRequest.ServiceRequest serviceRequest = (ProductRequest.ServiceRequest) request;
        ServiceEntity saved = repository.save(toEntity(serviceRequest));
        MoySkladApiProductResponse upstream = productClient.create(toMoySkladRequest(saved));
        if (upstream == null || upstream.getId() == null) {
            throw new IllegalStateException("MoySklad returned an empty product response or omitted its id");
        }
        saved.setMoySkladId(upstream.getId());
        if (upstream.getAccountId() != null) {
            saved.setAccountId(upstream.getAccountId());
        }
        return toResponse(repository.save(saved));
    }

    private ServiceEntity toEntity(ProductRequest.ServiceRequest request) {
        ServiceEntity entity = new ServiceEntity();
        entity.setName(request.getName());
        entity.setDescription(request.getDescription());
        entity.setPrice(request.getPrice());
        return entity;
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

}
