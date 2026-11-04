package ru.moysklad.moySkladApi.product.strategy;

import org.springframework.http.HttpStatus;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import ru.moysklad.moySkladApi.product.ProductClient;
import ru.moysklad.moySkladApi.product.dto.MoySkladApiProductRequest;
import ru.moysklad.moySkladApi.product.dto.MoySkladApiProductResponse;
import ru.moysklad.moySkladApi.product.dto.ProductRequest;
import ru.moysklad.moySkladApi.product.dto.ProductResponse;
import ru.moysklad.moySkladApi.product.entity.BundleComponentEntity;
import ru.moysklad.moySkladApi.product.entity.BundleEntity;
import ru.moysklad.moySkladApi.product.entity.ProductEntity;
import ru.moysklad.moySkladApi.product.entity.ProductType;
import ru.moysklad.moySkladApi.product.repo.BundleRepository;
import ru.moysklad.moySkladApi.product.repo.GoodRepository;
import ru.moysklad.moySkladApi.product.repo.ServiceRepository;

import java.util.ArrayList;
import java.util.List;

@Component
public class BundleProductStrategy implements ProductStrategy {
    private final BundleRepository bundleRepository;
    private final GoodRepository goodRepository;
    private final ServiceRepository serviceRepository;
    private final ProductClient productClient;
    private final String moySkladApiBaseUrl;

    public BundleProductStrategy(
        BundleRepository bundleRepository,
        GoodRepository goodRepository,
        ServiceRepository serviceRepository,
        ProductClient productClient,
        @Value("${moysklad.apiBaseUrl}") String moySkladApiBaseUrl
    ) {
        this.bundleRepository = bundleRepository;
        this.goodRepository = goodRepository;
        this.serviceRepository = serviceRepository;
        this.productClient = productClient;
        this.moySkladApiBaseUrl = removeTrailingSlash(moySkladApiBaseUrl);
    }

    @Override
    public ProductType type() {
        return ProductType.BUNDLE;
    }

    @Override
    public ProductResponse handle(ProductRequest request) {
        if (!(request instanceof ProductRequest.BundleRequest bundleRequest)
            || request.getType() != type()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Request type does not match product subtype");
        }
        BundleEntity saved = bundleRepository.save(toEntity(bundleRequest));
        MoySkladApiProductResponse upstream = productClient.create(toMoySkladRequest(saved));
        applyMoySkladIdentity(saved, upstream);
        return toResponse(bundleRepository.save(saved));
    }

    private BundleEntity toEntity(ProductRequest.BundleRequest request) {
        requireRequestType(request);
        BundleEntity entity = new BundleEntity();
        applyRequest(entity, request);
        return entity;
    }

    private void applyRequest(BundleEntity entity, ProductRequest.BundleRequest request) {
        entity.setName(request.getName());
        entity.setDescription(request.getDescription());
        entity.setPrice(request.getPrice());
        applySpecificFields(entity, request);
    }

    private void applySpecificFields(BundleEntity entity, ProductRequest.BundleRequest request) {
        List<BundleComponentEntity> components = toComponents(entity, request);
        entity.getComponents().clear();
        entity.getComponents().addAll(components);
    }

    private void requireRequestType(ProductRequest.BundleRequest request) {
        if (request == null || request.getType() != type()) {
            throw new IllegalArgumentException("Product request type must match " + type());
        }
    }

    private MoySkladApiProductRequest toMoySkladRequest(BundleEntity bundle) {
        List<MoySkladApiProductRequest.BundleComponentRequest> components = bundle.getComponents().stream()
            .map(component -> {
                ProductEntity product = component.getProduct();
                if (product.getMoySkladId() == null) {
                    throw new IllegalStateException(
                        "Bundle component product has not been synchronized to MoySklad: " + product.getId()
                    );
                }
                String entityType = assortmentEntityType(product.getType());
                String href = moySkladApiBaseUrl + "/entity/" + entityType + "/" + product.getMoySkladId();
                return new MoySkladApiProductRequest.BundleComponentRequest(
                    new MoySkladApiProductRequest.AssortmentReference(
                        new MoySkladApiProductRequest.MetaReference(
                            href,
                            entityType,
                            "application/json"
                        )
                    ),
                    component.getQuantity()
                );
            })
            .toList();

        return new MoySkladApiProductRequest.BundleRequest(
            bundle.getName(),
            bundle.getCode(),
            bundle.getDescription(),
            bundle.getPrice(),
            components
        );
    }

    private ProductResponse toResponse(BundleEntity bundle) {
        List<ProductResponse.BundleComponentResponse> components = bundle.getComponents().stream()
            .map(component -> new ProductResponse.BundleComponentResponse(
                component.getProduct().getId(),
                component.getQuantity()
            ))
            .toList();

        return new ProductResponse.BundleResponse(
            bundle.getId(),
            bundle.getName(),
            bundle.getDescription(),
            bundle.getPrice(),
            components
        );
    }

    private void applyMoySkladIdentity(BundleEntity entity, MoySkladApiProductResponse response) {
        if (response == null || response.getId() == null) {
            throw new IllegalStateException("MoySklad returned an empty product response or omitted its id");
        }
        entity.setMoySkladId(response.getId());
        if (response.getAccountId() != null) {
            entity.setAccountId(response.getAccountId());
        }
    }

    private List<BundleComponentEntity> toComponents(
        BundleEntity bundle,
        ProductRequest.BundleRequest request
    ) {
        List<BundleComponentEntity> components = new ArrayList<>();
        for (ProductRequest.BundleComponentRequest componentRequest : request.getComponents()) {
            ProductEntity product = goodRepository.findById(componentRequest.productId())
                .<ProductEntity>map(entity -> entity)
                .or(() -> serviceRepository.findById(componentRequest.productId())
                    .<ProductEntity>map(entity -> entity))
                .or(() -> bundleRepository.findById(componentRequest.productId())
                    .<ProductEntity>map(entity -> entity))
                .orElseThrow(() -> new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Bundle component product does not exist: " + componentRequest.productId()
                ));
            if (product.getType() == ProductType.BUNDLE) {
                throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "A bundle can only contain a product or service: " + product.getId()
                );
            }
            if (product.getMoySkladId() == null || product.getAccountId() == null) {
                throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Bundle component product must be synchronized to MoySklad first: " + product.getId()
                );
            }

            BundleComponentEntity component = new BundleComponentEntity();
            component.setBundle(bundle);
            component.setProduct(product);
            component.setAccountId(product.getAccountId());
            component.setQuantity(componentRequest.quantity());
            components.add(component);
        }
        return components;
    }

    private String assortmentEntityType(ProductType type) {
        return switch (type) {
            case PRODUCT -> "product";
            case SERVICE -> "service";
            case BUNDLE -> throw new IllegalArgumentException("A bundle cannot be a component of another bundle");
        };
    }

    private String removeTrailingSlash(String url) {
        int end = url.length();
        while (end > 0 && url.charAt(end - 1) == '/') {
            end--;
        }
        return url.substring(0, end);
    }
}
