package ru.moysklad.moyskladapi.product.integration.moysklad;

import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import ru.moysklad.moyskladapi.integration.moysklad.dto.MoySkladListResponse;
import ru.moysklad.moyskladapi.product.integration.moysklad.dto.MoySkladApiProductRequest;
import ru.moysklad.moyskladapi.product.integration.moysklad.dto.MoySkladApiProductResponse;
import ru.moysklad.moyskladapi.product.persistence.entity.ProductType;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Component
public class ProductClient {
    private final RestClient moySkladClient;

    public ProductClient(RestClient moySkladClient) { this.moySkladClient = moySkladClient; }

    private static final ParameterizedTypeReference<MoySkladListResponse<MoySkladApiProductResponse.GoodResponse>>
        GOOD_LIST_TYPE = new ParameterizedTypeReference<>() {};
    private static final ParameterizedTypeReference<MoySkladListResponse<MoySkladApiProductResponse.ServiceResponse>>
        SERVICE_LIST_TYPE = new ParameterizedTypeReference<>() {};
    private static final ParameterizedTypeReference<MoySkladListResponse<MoySkladApiProductResponse.BundleResponse>>
        BUNDLE_LIST_TYPE = new ParameterizedTypeReference<>() {};

    public List<MoySkladApiProductResponse> getAll() {
        List<MoySkladApiProductResponse> products = new ArrayList<>();
        for (ProductType type : ProductType.values()) {
            products.addAll(getAll(type));
        }
        return products;
    }

    public List<MoySkladApiProductResponse> getAll(ProductType type) {
        return switch(type) {
            case PRODUCT -> getGoods();
            case SERVICE -> getServices();
            case BUNDLE -> getBundles();
        };
    }

    public MoySkladApiProductResponse getById(ProductType type, UUID id) {
        return moySkladClient.get()
            .uri(entityPath(type) + "/{id}", id)
            .retrieve()
            .body(responseType(type));
    }

    //finds an entity by externalCode (= our products.id). keeps the sync idempotent: if a previous attempt created
    //the entity but crashed before saving its id locally, the retry reuses it instead of creating a duplicate
    public Optional<MoySkladApiProductResponse> findByExternalCode(ProductType type, String externalCode) {
        MoySkladListResponse<? extends MoySkladApiProductResponse> response = moySkladClient.get()
            .uri(uriBuilder -> uriBuilder
                .path(entityPath(type))
                .queryParam("filter", "externalCode=" + externalCode)
                .build())
            .retrieve()
            .body(listType(type));
        if (response == null || response.rows() == null || response.rows().isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(response.rows().getFirst());
    }

    public MoySkladApiProductResponse create(MoySkladApiProductRequest request) {
        return moySkladClient.post()
            .uri(entityPath(request.getType()))
            .body(request)
            .retrieve()
            .body(responseType(request.getType()));
    }

    public MoySkladApiProductResponse update(ProductType type, UUID id, MoySkladApiProductRequest request) {
        return moySkladClient.put()
            .uri(entityPath(type) + "/{id}", id)
            .body(request)
            .retrieve()
            .body(responseType(type));
    }

    public void delete(ProductType type, UUID id) {
        moySkladClient.delete()
            .uri(entityPath(type) + "/{id}", id)
            .retrieve()
            .toBodilessEntity();
    }

    private List<MoySkladApiProductResponse> getGoods() {
        MoySkladListResponse<MoySkladApiProductResponse.GoodResponse> response = moySkladClient.get()
            .uri(entityPath(ProductType.PRODUCT))
            .retrieve()
            .body(GOOD_LIST_TYPE);
        return response != null && response.rows() != null ? new ArrayList<>(response.rows()) : List.of();
    }

    private List<MoySkladApiProductResponse> getServices() {
        MoySkladListResponse<MoySkladApiProductResponse.ServiceResponse> response = moySkladClient.get()
            .uri(entityPath(ProductType.SERVICE))
            .retrieve()
            .body(SERVICE_LIST_TYPE);
        return response != null && response.rows() != null ? new ArrayList<>(response.rows()) : List.of();
    }

    private List<MoySkladApiProductResponse> getBundles() {
        MoySkladListResponse<MoySkladApiProductResponse.BundleResponse> response = moySkladClient.get()
            .uri(entityPath(ProductType.BUNDLE))
            .retrieve()
            .body(BUNDLE_LIST_TYPE);
        return response != null && response.rows() != null ? new ArrayList<>(response.rows()) : List.of();
    }

    private String entityPath(ProductType type) {
        return switch(type) {
            case PRODUCT -> "/entity/product";
            case SERVICE -> "/entity/service";
            case BUNDLE -> "/entity/bundle";
        };
    }

    private ParameterizedTypeReference<? extends MoySkladListResponse<? extends MoySkladApiProductResponse>> listType(
        ProductType type
    ) {
        return switch (type) {
            case PRODUCT -> GOOD_LIST_TYPE;
            case SERVICE -> SERVICE_LIST_TYPE;
            case BUNDLE -> BUNDLE_LIST_TYPE;
        };
    }

    private Class<? extends MoySkladApiProductResponse> responseType(ProductType type) {
        return switch(type) {
            case PRODUCT -> MoySkladApiProductResponse.GoodResponse.class;
            case SERVICE -> MoySkladApiProductResponse.ServiceResponse.class;
            case BUNDLE -> MoySkladApiProductResponse.BundleResponse.class;
        };
    }
}
