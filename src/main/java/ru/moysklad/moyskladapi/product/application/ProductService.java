package ru.moysklad.moyskladapi.product.application;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.Assert;
import org.springframework.web.server.ResponseStatusException;
import ru.moysklad.moyskladapi.product.api.dto.ProductRequest;
import ru.moysklad.moyskladapi.product.api.dto.ProductResponse;
import ru.moysklad.moyskladapi.product.application.strategy.ProductStrategyDispatcher;
import ru.moysklad.moyskladapi.product.cache.ProductCacheRepository;
import ru.moysklad.moyskladapi.product.persistence.entity.ProductType;
import ru.moysklad.moyskladapi.product.persistence.repository.CommonProductRepository;
import ru.moysklad.moyskladapi.product.sync.ProductSyncPublisher;

import java.util.Optional;
import java.util.UUID;

@Service
public class ProductService {
    private static final Logger log = LoggerFactory.getLogger(ProductService.class);
    private final ProductStrategyDispatcher strategyDispatcher;
    private final ProductSyncPublisher syncPublisher;
    private final ProductCacheRepository cache;
    private final CommonProductRepository productRepository;
    private final TransactionTemplate readTransaction;

    public ProductService(
        ProductStrategyDispatcher strategyDispatcher,
        ProductSyncPublisher syncPublisher,
        ProductCacheRepository cache,
        CommonProductRepository productRepository,
        PlatformTransactionManager transactionManager
    ) {
        this.strategyDispatcher = strategyDispatcher;
        this.syncPublisher = syncPublisher;
        this.cache = cache;
        this.productRepository = productRepository;
        this.readTransaction = new TransactionTemplate(transactionManager);
        this.readTransaction.setReadOnly(true);
    }

    public ProductResponse findById(UUID id) {
        Assert.notNull(id, "Product id must not be null");
        try {
            Optional<ProductResponse> cached = cache.findById(id);
            if (cached.isPresent()) {
                return cached.get();
            }
        } catch (RuntimeException e) {
            //connection errors and invalid JSON/snapshots must not hide a product stored in the DB
            log.warn("Could not read product {} from Redis; loading from the database", id, e);
        }

        //only the DB lookup and mapping need a transaction (bundle components are lazy).
        //Redis operations run outside it, and a cache hit does not start a transaction.
        ProductResponse product = loadSnapshot(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found: " + id));
        if (product.getType() != ProductType.BUNDLE) {
            try {
                cache.save(product);
            } catch (RuntimeException e) {
                log.warn("Could not cache product {}; returning the database snapshot", id, e);
            }
        }
        return product;
    }

    public void warmCache(UUID id, ProductType type) {
        if (type == ProductType.BUNDLE) {
            return;
        }
        loadSnapshot(id)
            .filter(product -> product.getType() == type)
            .ifPresent(cache::save);
    }

    private Optional<ProductResponse> loadSnapshot(UUID id) {
        return readTransaction.execute(status -> productRepository.findById(id)
            .map(strategyDispatcher::toResponse));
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
