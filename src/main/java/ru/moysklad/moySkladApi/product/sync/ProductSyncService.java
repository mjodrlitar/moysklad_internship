package ru.moysklad.moySkladApi.product.sync;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import ru.moysklad.moySkladApi.product.ProductClient;
import ru.moysklad.moySkladApi.product.dto.MoySkladApiProductRequest;
import ru.moysklad.moySkladApi.product.dto.MoySkladApiProductResponse;
import ru.moysklad.moySkladApi.product.entity.ProductEntity;
import ru.moysklad.moySkladApi.product.entity.SyncStatus;
import ru.moysklad.moySkladApi.product.repo.CommonProductRepository;
import ru.moysklad.moySkladApi.product.strategy.ProductStrategyDispatcher;

import java.util.UUID;

//sends a locally saved product to MoySklad and stores the returned id.
//kafka and the outbox deliver at-least-once, so it has to be idempotent:
//- a product that already has a moySkladId is skipped;
//- the product is sent with externalCode = products.id and MoySklad is searched by it before creating,
//  so a retry after "created in MoySklad, crashed before saving the id" reuses that entity instead of making a duplicate.
//the http call runs outside of any db transaction, so a slow MoySklad doesn't hold a connection and locks
@Service
public class ProductSyncService {
    private static final Logger log = LoggerFactory.getLogger(ProductSyncService.class);

    private final CommonProductRepository productRepository;
    private final ProductStrategyDispatcher strategyDispatcher;
    private final ProductClient productClient;
    private final TransactionTemplate transactionTemplate;

    public ProductSyncService(
        CommonProductRepository productRepository,
        ProductStrategyDispatcher strategyDispatcher,
        ProductClient productClient,
        PlatformTransactionManager transactionManager
    ) {
        this.productRepository = productRepository;
        this.strategyDispatcher = strategyDispatcher;
        this.productClient = productClient;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    public void sync(ProductSyncMessage message) {
        validate(message);
        //short transaction #1: load the product and build the request
        MoySkladApiProductRequest request = transactionTemplate.execute(status -> prepareRequest(message));
        if (request == null) {
            return;
        }

        //no transaction around the http call
        MoySkladApiProductResponse upstream = productClient
            .findByExternalCode(message.productType(), request.getExternalCode())
            .orElseGet(() -> productClient.create(request));
        if (upstream == null || upstream.getId() == null) {
            //retryable - most likely a temporary upstream problem
            throw new IllegalStateException("MoySklad returned an empty product response or omitted its id");
        }

        //short transaction #2: save the MoySklad id
        transactionTemplate.executeWithoutResult(status -> markSynced(message.productId(), upstream));
        log.info("Product {} ({}) synchronized to MoySklad as {}",
            message.productId(), message.productType(), upstream.getId());
    }

    //called when the message is given up on (retries are over or the error isn't retryable)
    public void markFailed(UUID productId) {
        transactionTemplate.executeWithoutResult(status -> productRepository.findById(productId)
            .filter(product -> product.getMoySkladId() == null)
            .ifPresent(product -> product.setSyncStatus(SyncStatus.FAILED)));
    }

    private void validate(ProductSyncMessage message) {
        if (message == null || message.productId() == null || message.productType() == null) {
            throw new NonRetryableSyncException("Product sync message must contain productId and productType");
        }
    }

    //null means there's nothing to do. must run inside a transaction: bundle components are loaded lazily
    private MoySkladApiProductRequest prepareRequest(ProductSyncMessage message) {
        ProductEntity product = productRepository.findById(message.productId()).orElse(null);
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

    private void markSynced(UUID productId, MoySkladApiProductResponse upstream) {
        ProductEntity product = productRepository.findById(productId).orElse(null);
        if (product == null) {
            log.warn("Product {} was deleted while being synchronized; MoySklad entity {} is left orphaned",
                productId, upstream.getId());
            return;
        }
        //already saved by a parallel duplicate - don't overwrite
        if (product.getMoySkladId() != null) {
            return;
        }
        product.setMoySkladId(upstream.getId());
        if (upstream.getAccountId() != null) {
            product.setAccountId(upstream.getAccountId());
        }
        product.setSyncStatus(SyncStatus.SYNCED);
    }
}
