package ru.moysklad.moyskladapi.product.application.strategy;

import org.springframework.stereotype.Component;
import ru.moysklad.moyskladapi.product.api.dto.ProductRequest;
import ru.moysklad.moyskladapi.product.api.dto.ProductResponse;
import ru.moysklad.moyskladapi.product.persistence.entity.ProductEntity;
import ru.moysklad.moyskladapi.product.persistence.entity.ProductType;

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
        for (ProductType type : ProductType.values()) {
            if (!strategiesByType.containsKey(type)) {
                throw new IllegalStateException("No product strategy registered for " + type);
            }
        }
        this.holder = Map.copyOf(strategiesByType);
    }

    public ProductResponse apply(ProductRequest request) {
        return strategyFor(request.getType()).create(request);
    }

    public ProductResponse toResponse(ProductEntity entity) {
        return strategyFor(entity.getType()).toResponse(entity);
    }

    public ProductStrategy strategyFor(ProductType type) {
        return holder.get(type);
    }
}
