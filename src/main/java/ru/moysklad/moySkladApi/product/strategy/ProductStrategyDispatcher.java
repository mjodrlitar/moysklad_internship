package ru.moysklad.moySkladApi.product.strategy;

import org.springframework.stereotype.Component;
import ru.moysklad.moySkladApi.product.dto.ProductRequest;
import ru.moysklad.moySkladApi.product.dto.ProductResponse;
import ru.moysklad.moySkladApi.product.entity.ProductType;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@Component
public class ProductStrategyDispatcher {
    private final Map<ProductType, ProductStrategy> holder;

    public ProductStrategyDispatcher(List<ProductStrategy> strategies) {
        Map<ProductType, ProductStrategy> strategiesByType = new EnumMap<>(ProductType.class);
        for (ProductStrategy strategy : strategies) {
            ProductStrategy previous = strategiesByType.put(strategy.type(), strategy);
            if (previous != null) {
                throw new IllegalArgumentException("Multiple strategies registered for " + strategy.type());
            }
        }
        this.holder = Map.copyOf(strategiesByType);
    }

    public ProductResponse apply(ProductRequest request) {
        if (request == null || request.getType() == null) {
            throw new IllegalArgumentException("Product request must declare a product type");
        }
        ProductStrategy strategy = holder.get(request.getType());
        if (strategy == null) {
            throw new IllegalArgumentException("No product strategy registered for " + request.getType());
        }
        return strategy.handle(request);
    }
}
