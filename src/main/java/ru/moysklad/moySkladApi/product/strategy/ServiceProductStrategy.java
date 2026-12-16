package ru.moysklad.moySkladApi.product.strategy;

import org.springframework.stereotype.Component;
import ru.moysklad.moySkladApi.product.dto.MoySkladApiProductRequest;
import ru.moysklad.moySkladApi.product.dto.ProductRequest;
import ru.moysklad.moySkladApi.product.dto.ProductResponse;
import ru.moysklad.moySkladApi.product.entity.ProductEntity;
import ru.moysklad.moySkladApi.product.entity.ProductType;
import ru.moysklad.moySkladApi.product.entity.ServiceEntity;
import ru.moysklad.moySkladApi.product.repo.ServiceRepository;

@Component
public class ServiceProductStrategy implements ProductStrategy {
    private final ServiceRepository repository;

    public ServiceProductStrategy(ServiceRepository repository) {
        this.repository = repository;
    }

    @Override
    public ProductType type() {
        return ProductType.SERVICE;
    }

    @Override
    public ProductResponse create(ProductRequest request) {
        return toResponse(repository.save(toEntity((ProductRequest.ServiceRequest) request)));
    }

    @Override
    public MoySkladApiProductRequest toMoySkladRequest(ProductEntity product) {
        return toMoySkladRequest((ServiceEntity) product);
    }

    @Override
    public ProductResponse toResponse(ProductEntity product) {
        return toResponse((ServiceEntity) product);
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

    private ProductResponse.ServiceResponse toResponse(ServiceEntity service) {
        ProductResponse.ServiceResponse response = new ProductResponse.ServiceResponse(
            service.getId(),
            service.getName(),
            service.getDescription(),
            service.getPrice()
        );
        response.setSyncStatus(service.getSyncStatus());
        response.setMoySkladId(service.getMoySkladId());
        return response;
    }

}
