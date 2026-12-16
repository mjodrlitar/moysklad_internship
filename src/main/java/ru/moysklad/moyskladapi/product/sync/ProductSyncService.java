package ru.moysklad.moyskladapi.product.sync;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import ru.moysklad.moyskladapi.product.application.strategy.ProductStrategyDispatcher;
import ru.moysklad.moyskladapi.product.integration.moysklad.ProductClient;
import ru.moysklad.moyskladapi.product.integration.moysklad.dto.MoySkladApiProductRequest;
import ru.moysklad.moyskladapi.product.integration.moysklad.dto.MoySkladApiProductResponse;
import ru.moysklad.moyskladapi.product.persistence.entity.ProductEntity;
import ru.moysklad.moyskladapi.product.persistence.entity.ProductType;
import ru.moysklad.moyskladapi.product.persistence.entity.SyncStatus;
import ru.moysklad.moyskladapi.product.persistence.repository.CommonProductRepository;

import java.util.UUID;

//sends a locally saved product to MoySklad and stores the returned id.
//locks the product until the transaction commits, so concurrent deliveries wait and then see its moySkladId.
//the http call holds a db connection and the row lock. it cannot be rolled back with the db -
//externalCode lookup is still needed to recover an upstream product created before a local rollback
@Service
public class ProductSyncService {
    private static final Logger log = LoggerFactory.getLogger(ProductSyncService.class);

    private final CommonProductRepository productRepository;
    private final ProductStrategyDispatcher strategyDispatcher;
    private final ProductClient productClient;
    private final ProductSyncPublisher publisher;
    private final TransactionTemplate transactionTemplate;

    public ProductSyncService(
        CommonProductRepository productRepository,
        ProductStrategyDispatcher strategyDispatcher,
        ProductClient productClient,
        ProductSyncPublisher publisher,
        PlatformTransactionManager transactionManager
    ) {
        this.productRepository = productRepository;
        this.strategyDispatcher = strategyDispatcher;
        this.productClient = productClient;
        this.publisher = publisher;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    public void sync(ProductSyncMessage message) {
        validate(message);
        UUID moySkladId = transactionTemplate.execute(status -> {
            ProductEntity product = productRepository.findForUpdate(message.productId()).orElse(null);
            MoySkladApiProductRequest request = prepareRequest(message, product);
            if (request == null) {
                return null;
            }

            MoySkladApiProductResponse upstream = productClient
                .findByExternalCode(message.productType(), request.getExternalCode())
                .orElseGet(() -> productClient.create(request));
            if (upstream == null || upstream.getId() == null) {
                //retryable - most likely a temporary upstream problem
                throw new IllegalStateException("MoySklad returned an empty product response or omitted its id");
            }

            markSynced(product, upstream);
            if (product.getType() != ProductType.BUNDLE) {
                publisher.publishCacheRefresh(product.getId(), product.getType());
            }
            return upstream.getId();
        });
        if (moySkladId != null) {
            log.info("Product {} ({}) synchronized to MoySklad as {}",
                message.productId(), message.productType(), moySkladId);
        }
    }

    //called when the message is given up on (retries are over or the error isn't retryable)
    public void markFailed(UUID productId) {
        //use the same lock so a late failure cannot overwrite a successful sync
        transactionTemplate.executeWithoutResult(status -> productRepository.findForUpdate(productId)
            .filter(product -> product.getMoySkladId() == null)
            .ifPresent(product -> product.setSyncStatus(SyncStatus.FAILED)));
    }

    private void validate(ProductSyncMessage message) {
        if (message == null || message.productId() == null || message.productType() == null) {
            throw new NonRetryableSyncException("Product sync message must contain productId and productType");
        }
    }

    //null means there's nothing to do. must run inside a transaction: bundle components are loaded lazily
    private MoySkladApiProductRequest prepareRequest(ProductSyncMessage message, ProductEntity product) {
        if (product == null) {
            //the relay sends only committed rows, so the product existed and has been deleted since
            log.warn("Product {} from sync event {} no longer exists, skipping", message.productId(), message.eventId());
            return null;
        }
        if (product.getType() != message.productType()) {
            throw new NonRetryableSyncException(
                "Product " + product.getId() + " is " + product.getType() + ", but the message says " + message.productType()
            );
        }
        if (product.getMoySkladId() != null) {
            log.info("Product {} is already synchronized as {}, skipping duplicate event {}",
                product.getId(), product.getMoySkladId(), message.eventId());
            return null;
        }

        MoySkladApiProductRequest request = strategyDispatcher.strategyFor(product.getType()).toMoySkladRequest(product);
        request.setExternalCode(product.getId().toString());
        return request;
    }

    private void markSynced(ProductEntity product, MoySkladApiProductResponse upstream) {
        product.setMoySkladId(upstream.getId());
        if (upstream.getAccountId() != null) {
            product.setAccountId(upstream.getAccountId());
        }
        product.setSyncStatus(SyncStatus.SYNCED);
    }
}
