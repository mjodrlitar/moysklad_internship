package ru.moysklad.moySkladApi.product.strategy;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import ru.moysklad.moySkladApi.product.dto.MoySkladApiProductRequest;
import ru.moysklad.moySkladApi.product.dto.ProductRequest;
import ru.moysklad.moySkladApi.product.dto.ProductResponse;
import ru.moysklad.moySkladApi.product.entity.BundleEntity;
import ru.moysklad.moySkladApi.product.entity.GoodEntity;
import ru.moysklad.moySkladApi.product.entity.ProductEntity;
import ru.moysklad.moySkladApi.product.entity.ProductType;
import ru.moysklad.moySkladApi.product.entity.ServiceEntity;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

// if i've done everything correctly, we won't change any code here in the future,
// except for adding new product types.
// all the logic should be kept in the strategy implementations


@Component
public class ProductStrategyDispatcher {
    private final GoodProductStrategy goodProductStrategy;
    private final ServiceProductStrategy serviceProductStrategy;
    private final BundleProductStrategy bundleProductStrategy;

    public ProductStrategyDispatcher(
        GoodProductStrategy goodProductStrategy,
        ServiceProductStrategy serviceProductStrategy,
        BundleProductStrategy bundleProductStrategy
    ) {
        this.goodProductStrategy = goodProductStrategy;
        this.serviceProductStrategy = serviceProductStrategy;
        this.bundleProductStrategy = bundleProductStrategy;
    }

    public ProductEntity toEntity(ProductRequest request) {
        if (request == null || request.getType() == null) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Product request must declare a product type"
            );
        }
        return switch (request) {
            case ProductRequest.GoodRequest goodRequest -> {
                requireRequestType(goodRequest, ProductType.PRODUCT);
                yield goodProductStrategy.toEntity(goodRequest);
            }
            case ProductRequest.ServiceRequest serviceRequest -> {
                requireRequestType(serviceRequest, ProductType.SERVICE);
                yield serviceProductStrategy.toEntity(serviceRequest);
            }
            case ProductRequest.BundleRequest bundleRequest -> {
                requireRequestType(bundleRequest, ProductType.BUNDLE);
                yield bundleProductStrategy.toEntity(bundleRequest);
            }
            default -> throw new IllegalArgumentException(
                "Unsupported product request type: " + request.getClass().getName()
            );
        };
    }

    public ProductEntity updateEntity(ProductEntity entity, ProductRequest request) {
        if (entity == null) {
            throw new IllegalArgumentException("Product entity must not be null");
        }
        requireRequestType(request, entity.getType());
        return switch (entity) {
            case GoodEntity good -> switch (request) {
                case ProductRequest.GoodRequest goodRequest ->
                    goodProductStrategy.updateEntity(good, goodRequest);
                default -> throw incompatibleRequest(entity, request);
            };
            case ServiceEntity service -> switch (request) {
                case ProductRequest.ServiceRequest serviceRequest ->
                    serviceProductStrategy.updateEntity(service, serviceRequest);
                default -> throw incompatibleRequest(entity, request);
            };
            case BundleEntity bundle -> switch (request) {
                case ProductRequest.BundleRequest bundleRequest ->
                    bundleProductStrategy.updateEntity(bundle, bundleRequest);
                default -> throw incompatibleRequest(entity, request);
            };
            default -> throw new IllegalArgumentException(
                "Unsupported product entity type: " + entity.getClass().getName()
            );
        };
    }

    public MoySkladApiProductRequest toMoySkladRequest(ProductEntity entity) {
        return switch (entity) {
            case GoodEntity good -> goodProductStrategy.toMoySkladRequest(good);
            case ServiceEntity service -> serviceProductStrategy.toMoySkladRequest(service);
            case BundleEntity bundle -> bundleProductStrategy.toMoySkladRequest(bundle);
            default -> throw new IllegalArgumentException(
                "Unsupported product entity type: " + entity.getClass().getName()
            );
        };
    }

    public ProductResponse toResponse(ProductEntity entity) {
        return switch (entity) {
            case GoodEntity good -> goodProductStrategy.toResponse(good);
            case ServiceEntity service -> serviceProductStrategy.toResponse(service);
            case BundleEntity bundle -> bundleProductStrategy.toResponse(bundle);
            default -> throw new IllegalArgumentException(
                "Unsupported product entity type: " + entity.getClass().getName()
            );
        };
    }

    public List<ProductEntity> findAll() {
        List<ProductEntity> products = new ArrayList<>();
        products.addAll(goodProductStrategy.findAll());
        products.addAll(serviceProductStrategy.findAll());
        products.addAll(bundleProductStrategy.findAll());
        return products;
    }

    public Optional<ProductEntity> findById(UUID id) {
        return goodProductStrategy.findById(id)
            .<ProductEntity>map(entity -> entity)
            .or(() -> serviceProductStrategy.findById(id).<ProductEntity>map(entity -> entity))
            .or(() -> bundleProductStrategy.findById(id).<ProductEntity>map(entity -> entity));
    }

    public ProductEntity save(ProductEntity entity) {
        return switch (entity) {
            case GoodEntity good -> goodProductStrategy.save(good);
            case ServiceEntity service -> serviceProductStrategy.save(service);
            case BundleEntity bundle -> bundleProductStrategy.save(bundle);
            default -> throw new IllegalArgumentException(
                "Unsupported product entity type: " + entity.getClass().getName()
            );
        };
    }

    public void delete(ProductEntity entity) {
        switch (entity) {
            case GoodEntity good -> goodProductStrategy.delete(good);
            case ServiceEntity service -> serviceProductStrategy.delete(service);
            case BundleEntity bundle -> bundleProductStrategy.delete(bundle);
            default -> throw new IllegalArgumentException(
                "Unsupported product entity type: " + entity.getClass().getName()
            );
        }
    }

    private void requireRequestType(ProductRequest request, ProductType expectedType) {
        if (request == null || request.getType() != expectedType) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Request type does not match its product subtype"
            );
        }
    }

    private ResponseStatusException incompatibleRequest(ProductEntity entity, ProductRequest request) {
        return new ResponseStatusException(
            HttpStatus.BAD_REQUEST,
            "Request subtype does not match product entity type " + entity.getType()
        );
    }
}
