package ru.moysklad.moySkladApi.product;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.moysklad.moySkladApi.product.dto.ProductRequest;
import ru.moysklad.moySkladApi.product.dto.ProductResponse;
import ru.moysklad.moySkladApi.product.entity.ProductType;
import ru.moysklad.moySkladApi.product.strategy.ProductStrategyDispatcher;
import ru.moysklad.moySkladApi.product.sync.ProductSyncPublisher;

@Service
public class ProductService {
    private final ProductStrategyDispatcher strategyDispatcher;
    private final ProductSyncPublisher syncPublisher;

    public ProductService(ProductStrategyDispatcher strategyDispatcher, ProductSyncPublisher syncPublisher) {
        this.strategyDispatcher = strategyDispatcher;
        this.syncPublisher = syncPublisher;
    }

    //saves the product and, in the same transaction, puts its sync message into the outbox.
    //the response has syncStatus = PENDING, the MoySklad id is filled in asynchronously
    @Transactional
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
        ProductResponse response = strategyDispatcher.apply(request);
        syncPublisher.publish(response.getId(), response.getType());
        return response;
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
