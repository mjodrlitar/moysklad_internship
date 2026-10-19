package ru.moysklad.moySkladApi.product.strategy;

import org.springframework.http.HttpStatus;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import ru.moysklad.moySkladApi.product.dto.MoySkladApiProductRequest;
import ru.moysklad.moySkladApi.product.dto.ProductRequest;
import ru.moysklad.moySkladApi.product.dto.ProductResponse;
import ru.moysklad.moySkladApi.product.entity.BundleComponentEntity;
import ru.moysklad.moySkladApi.product.entity.BundleEntity;
import ru.moysklad.moySkladApi.product.entity.ProductEntity;
import ru.moysklad.moySkladApi.product.entity.ProductType;
import ru.moysklad.moySkladApi.product.repo.ProductRepository;

import java.util.ArrayList;
import java.util.List;

@Component
public class BundleProductStrategy extends AbstractProductStrategy {
    private final ProductRepository productRepository;
    private final String moySkladApiBaseUrl;

    public BundleProductStrategy(
        ProductRepository productRepository,
        @Value("${moysklad.apiBaseUrl}") String moySkladApiBaseUrl
    ) {
        this.productRepository = productRepository;
        this.moySkladApiBaseUrl = removeTrailingSlash(moySkladApiBaseUrl);
    }

    @Override
    public ProductType type() {
        return ProductType.BUNDLE;
    }

    @Override
    public ProductEntity toEntity(ProductRequest request) {
        ProductRequest.BundleRequest bundleRequest = requireBundleRequest(request);
        BundleEntity entity = new BundleEntity();
        copyRequestFields(entity, request);
        entity.setComponents(toComponents(entity, bundleRequest));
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
        if (!(entity instanceof BundleEntity bundle)) {
            throw new IllegalArgumentException("BUNDLE type requires BundleEntity");
        }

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

    @Override
    public ProductResponse toResponse(ProductEntity entity) {
        if (!(entity instanceof BundleEntity bundle)) {
            throw new IllegalArgumentException("BUNDLE type requires BundleEntity");
        }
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

    private List<BundleComponentEntity> toComponents(
        BundleEntity bundle,
        ProductRequest.BundleRequest request
    ) {
        List<BundleComponentEntity> components = new ArrayList<>();
        for (ProductRequest.BundleComponentRequest componentRequest : request.getComponents()) {
            ProductEntity product = productRepository.findById(componentRequest.productId())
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

    private ProductRequest.BundleRequest requireBundleRequest(ProductRequest request) {
        if (!(request instanceof ProductRequest.BundleRequest bundleRequest)
            || request.getType() != ProductType.BUNDLE) {
            throw new IllegalArgumentException("BUNDLE type requires BundleRequest");
        }
        return bundleRequest;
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
