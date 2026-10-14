package ru.moysklad.moySkladApi.product;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import ru.moysklad.moySkladApi.product.dto.MoySkladApiProductResponse;
import ru.moysklad.moySkladApi.product.dto.ProductRequest;
import ru.moysklad.moySkladApi.product.dto.ProductResponse;
import ru.moysklad.moySkladApi.product.entity.ProductEntity;
import ru.moysklad.moySkladApi.product.entity.ProductType;
import ru.moysklad.moySkladApi.product.repo.ProductRepository;
import ru.moysklad.moySkladApi.product.strategy.ProductStrategy;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class ProductService {
    private final ProductRepository productRepository;
    private final ProductClient productClient;

    //it's basically just it: every type matches a specific strategy inside a map
    private final Map<ProductType, ProductStrategy> strategies;

    public ProductService(
        ProductRepository productRepository,
        ProductClient productClient,
        List<ProductStrategy> strategies
    ) {
        this.productRepository = productRepository;
        this.productClient = productClient;
        this.strategies = strategies.stream()
            .collect(Collectors.toUnmodifiableMap(ProductStrategy::type, Function.identity()));
    }

    @Transactional(readOnly = true)
    public List<ProductResponse> getAll() {
        return productRepository.findAll().stream()
            .map(entity -> strategyByType(entity.getType()).toResponse(entity))
            .toList();
    }

    @Transactional(readOnly = true)
    public ProductResponse getById(UUID id) {
        ProductEntity entity = findById(id);
        return strategyByType(entity.getType()).toResponse(entity);
    }

    public ProductResponse create(ProductRequest request) {
        Objects.requireNonNull(request, "Product request must not be null");
        ProductStrategy strategy = strategyByType(request.getType());

        ProductEntity saved = productRepository.save(strategy.toEntity(request));
        MoySkladApiProductResponse moySkladResponse =
            requireMoySkladResponse(productClient.create(strategy.toMoySkladRequest(saved)));

        applyMoySkladIdentity(saved, moySkladResponse);
        saved = productRepository.save(saved);
        return strategy.toResponse(saved);
    }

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

        ProductStrategy strategy = strategyByType(existing.getType());
        ProductEntity saved = productRepository.save(strategy.updateEntity(existing, request));

        MoySkladApiProductResponse upstreamResponse = requireMoySkladResponse(
            productClient.update(
                existing.getType(),
                existing.getMoySkladId(),
                strategy.toMoySkladRequest(saved)
            )
        );
        applyMoySkladIdentity(saved, upstreamResponse);
        saved = productRepository.save(saved);
        return strategy.toResponse(saved);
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

    //matches a given entity type a proper strategy
    private ProductStrategy strategyByType(ProductType type) {
        Objects.requireNonNull(type, "Product type must not be null");
        ProductStrategy strategy = strategies.get(type);
        if (strategy == null) {
            throw new IllegalArgumentException("No product strategy configured for type " + type);
        }
        return strategy;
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
