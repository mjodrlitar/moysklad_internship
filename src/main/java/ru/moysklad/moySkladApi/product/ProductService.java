package ru.moysklad.moySkladApi.product;

import org.springframework.stereotype.Service;
import ru.moysklad.moySkladApi.product.dto.ProductRequest;
import ru.moysklad.moySkladApi.product.dto.ProductResponse;
import ru.moysklad.moySkladApi.product.entity.ProductType;
import ru.moysklad.moySkladApi.product.strategy.ProductStrategyDispatcher;

@Service
public class ProductService {
    private final ProductStrategyDispatcher strategyDispatcher;

    public ProductService(ProductStrategyDispatcher strategyDispatcher) {
        this.strategyDispatcher = strategyDispatcher;
    }

    public ProductResponse create(ProductRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Product request must not be null");
        }
        if (request.getType() == null) {
            throw new IllegalArgumentException("Product request must declare a product type");
        }
        if (!matchesDeclaredType(request)) {
            throw new IllegalArgumentException(
                "Request subtype does not match product type " + request.getType()
            );
        }
        return strategyDispatcher.apply(request);
    }

    private boolean matchesDeclaredType(ProductRequest request) {
        ProductType type = request.getType();
        return switch (type) {
            case PRODUCT -> request instanceof ProductRequest.GoodRequest;
            case SERVICE -> request instanceof ProductRequest.ServiceRequest;
            case BUNDLE -> request instanceof ProductRequest.BundleRequest;
        };
    }
}
