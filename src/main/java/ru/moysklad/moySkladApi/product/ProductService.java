package ru.moysklad.moySkladApi.product;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import ru.moysklad.moySkladApi.product.dto.MoySkladApiProductRequest;
import ru.moysklad.moySkladApi.product.dto.MoySkladApiProductResponse;
import ru.moysklad.moySkladApi.product.dto.ProductRequest;
import ru.moysklad.moySkladApi.product.dto.ProductResponse;
import ru.moysklad.moySkladApi.product.entity.ProductEntity;
import ru.moysklad.moySkladApi.product.strategy.ProductStrategyDispatcher;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Service
public class ProductService {
    private final ProductClient productClient;
    private final ProductStrategyDispatcher strategyDispatcher;

    public ProductService(
        ProductClient productClient,
        ProductStrategyDispatcher strategyDispatcher
    ) {
        this.productClient = productClient;
        this.strategyDispatcher = strategyDispatcher;
    }

    @Transactional(readOnly = true)
    public List<ProductResponse> getAll() {
        return strategyDispatcher.findAll().stream()
            .map(this::toResponse)
            .toList();
    }

    @Transactional(readOnly = true)
    public ProductResponse getById(UUID id) {
        return toResponse(findById(id));
    }

    public ProductResponse create(ProductRequest request) {
        Objects.requireNonNull(request, "Product request must not be null");

        ProductEntity saved = strategyDispatcher.save(toEntity(request));
        MoySkladApiProductResponse moySkladResponse =
            requireMoySkladResponse(productClient.create(toMoySkladRequest(saved)));

        applyMoySkladIdentity(saved, moySkladResponse);
        saved = strategyDispatcher.save(saved);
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

        ProductEntity saved = strategyDispatcher.save(updateEntity(existing, request));

        MoySkladApiProductResponse upstreamResponse = requireMoySkladResponse(
            productClient.update(
                existing.getType(),
                existing.getMoySkladId(),
                toMoySkladRequest(saved)
            )
        );
        applyMoySkladIdentity(saved, upstreamResponse);
        saved = strategyDispatcher.save(saved);
        return toResponse(saved);
    }

    public void delete(UUID id) {
        ProductEntity existing = findById(id);
        if (existing.getMoySkladId() != null) {
            productClient.delete(existing.getType(), existing.getMoySkladId());
        }
        strategyDispatcher.delete(existing);
    }

    private ProductEntity findById(UUID id) {
        return strategyDispatcher.findById(id)
            .orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Product not found: " + id
            ));
    }

    private ProductEntity toEntity(ProductRequest request) {
        return strategyDispatcher.toEntity(request);
    }

    private ProductEntity updateEntity(ProductEntity entity, ProductRequest request) {
        return strategyDispatcher.updateEntity(entity, request);
    }

    private MoySkladApiProductRequest toMoySkladRequest(ProductEntity entity) {
        return strategyDispatcher.toMoySkladRequest(entity);
    }

    private ProductResponse toResponse(ProductEntity entity) {
        return strategyDispatcher.toResponse(entity);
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
