package ru.moysklad.moySkladApi.product;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import ru.moysklad.moySkladApi.product.dto.MoySkladApiProductRequest;
import ru.moysklad.moySkladApi.product.dto.MoySkladApiProductResponse;
import ru.moysklad.moySkladApi.product.dto.ProductRequest;
import ru.moysklad.moySkladApi.product.dto.ProductResponse;
import ru.moysklad.moySkladApi.product.entity.BundleEntity;
import ru.moysklad.moySkladApi.product.entity.GoodEntity;
import ru.moysklad.moySkladApi.product.entity.ProductEntity;
import ru.moysklad.moySkladApi.product.entity.ProductType;
import ru.moysklad.moySkladApi.product.entity.ServiceEntity;
import ru.moysklad.moySkladApi.product.repo.ProductRepository;
import ru.moysklad.moySkladApi.product.strategy.BundleProductStrategy;
import ru.moysklad.moySkladApi.product.strategy.GoodProductStrategy;
import ru.moysklad.moySkladApi.product.strategy.ServiceProductStrategy;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Service
public class ProductService {
    private final ProductRepository productRepository;
    private final ProductClient productClient;
    private final GoodProductStrategy goodProductStrategy;
    private final ServiceProductStrategy serviceProductStrategy;
    private final BundleProductStrategy bundleProductStrategy;

    public ProductService(
        ProductRepository productRepository,
        ProductClient productClient,
        GoodProductStrategy goodProductStrategy,
        ServiceProductStrategy serviceProductStrategy,
        BundleProductStrategy bundleProductStrategy
    ) {
        this.productRepository = productRepository;
        this.productClient = productClient;
        this.goodProductStrategy = goodProductStrategy;
        this.serviceProductStrategy = serviceProductStrategy;
        this.bundleProductStrategy = bundleProductStrategy;
    }

    @Transactional(readOnly = true)
    public List<ProductResponse> getAll() {
        return productRepository.findAll().stream()
            .map(this::toResponse)
            .toList();
    }

    @Transactional(readOnly = true)
    public ProductResponse getById(UUID id) {
        return toResponse(findById(id));
    }

    public ProductResponse create(ProductRequest request) {
        Objects.requireNonNull(request, "Product request must not be null");

        ProductEntity saved = productRepository.save(toEntity(request));
        MoySkladApiProductResponse moySkladResponse =
            requireMoySkladResponse(productClient.create(toMoySkladRequest(saved)));

        applyMoySkladIdentity(saved, moySkladResponse);
        saved = productRepository.save(saved);
        return toResponse(saved);
    }

    @Transactional
    public ProductResponse update(UUID id, ProductRequest request) {
        Objects.requireNonNull(request, "Product request must not be null");

        ProductEntity existing = findById(id);
        if (request.getType() != existing.getType()) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Product type cannot be changed during update"
            );
        }
        if (existing.getMoySkladId() == null) {
            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "Product has not been synchronized to MoySklad yet"
            );
        }

        ProductEntity saved = productRepository.save(updateEntity(existing, request));

        MoySkladApiProductResponse upstreamResponse = requireMoySkladResponse(
            productClient.update(
                existing.getType(),
                existing.getMoySkladId(),
                toMoySkladRequest(saved)
            )
        );
        applyMoySkladIdentity(saved, upstreamResponse);
        saved = productRepository.save(saved);
        return toResponse(saved);
    }

    public void delete(UUID id) {
        ProductEntity existing = findById(id);
        if (existing.getMoySkladId() != null) {
            productClient.delete(existing.getType(), existing.getMoySkladId());
        }
        productRepository.delete(existing);
    }

    private ProductEntity findById(UUID id) {
        return productRepository.findById(id)
            .orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Product not found: " + id
            ));
    }

    private ProductEntity toEntity(ProductRequest request) {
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

    private ProductEntity updateEntity(ProductEntity entity, ProductRequest request) {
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

    //basically there are two strategy dispatchers: one for request-to-local flow and
    //the second one is for local-to-response flow type
    private MoySkladApiProductRequest toMoySkladRequest(ProductEntity entity) {
        return switch (entity) {
            case GoodEntity good -> goodProductStrategy.toMoySkladRequest(good);
            case ServiceEntity service -> serviceProductStrategy.toMoySkladRequest(service);
            case BundleEntity bundle -> bundleProductStrategy.toMoySkladRequest(bundle);
            default -> throw new IllegalArgumentException(
                "Unsupported product entity type: " + entity.getClass().getName()
            );
        };
    }

    private ProductResponse toResponse(ProductEntity entity) {
        return switch (entity) {
            case GoodEntity good -> goodProductStrategy.toResponse(good);
            case ServiceEntity service -> serviceProductStrategy.toResponse(service);
            case BundleEntity bundle -> bundleProductStrategy.toResponse(bundle);
            default -> throw new IllegalArgumentException(
                "Unsupported product entity type: " + entity.getClass().getName()
            );
        };
    }

    private void requireRequestType(ProductRequest request, ProductType expectedType) {
        if (request.getType() != expectedType) {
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

    private MoySkladApiProductResponse requireMoySkladResponse(MoySkladApiProductResponse response) {
        if (response == null || response.getId() == null) {
            throw new IllegalStateException("MoySklad returned an empty product response or omitted its id");
        }
        return response;
    }

    private void applyMoySkladIdentity(
        ProductEntity entity,
        MoySkladApiProductResponse upstreamResponse
    ) {
        entity.setMoySkladId(upstreamResponse.getId());
        if (upstreamResponse.getAccountId() != null) {
            entity.setAccountId(upstreamResponse.getAccountId());
        }
    }
}
