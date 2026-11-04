package ru.moysklad.moySkladApi.product;

import org.springframework.stereotype.Service;
import ru.moysklad.moySkladApi.product.dto.ProductRequest;
import ru.moysklad.moySkladApi.product.dto.ProductResponse;
import ru.moysklad.moySkladApi.product.strategy.ProductStrategyDispatcher;

@Service
public class ProductService {
    private final ProductStrategyDispatcher strategyDispatcher;

    public ProductService(ProductStrategyDispatcher strategyDispatcher) {
        this.strategyDispatcher = strategyDispatcher;
    }

    public ProductResponse create(ProductRequest request) {
        return strategyDispatcher.apply(request);
    }
}
