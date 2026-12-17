package ru.moysklad.moyskladapi.product.sync;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import ru.moysklad.moyskladapi.product.application.strategy.ProductStrategyDispatcher;
import ru.moysklad.moyskladapi.product.integration.moysklad.ProductClient;
import ru.moysklad.moyskladapi.product.integration.moysklad.dto.MoySkladApiProductRequest;
import ru.moysklad.moyskladapi.product.integration.moysklad.dto.MoySkladApiProductResponse;
import ru.moysklad.moyskladapi.product.persistence.entity.ProductEntity;
import ru.moysklad.moyskladapi.product.persistence.entity.ProductType;
import ru.moysklad.moyskladapi.product.persistence.entity.ServiceEntity;
import ru.moysklad.moyskladapi.product.persistence.entity.SyncStatus;
import ru.moysklad.moyskladapi.product.persistence.repository.CommonProductRepository;

import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

//concurrent deliveries share a db lock, even when handled by different service instances.
//the first http call waits while another connection checks that the products row is locked
@Testcontainers
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@SpringBootTest(properties = {
    "spring.datasource.driver-class-name=org.postgresql.Driver",
    "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.PostgreSQLDialect",
    "spring.kafka.listener.auto-startup=false",
    "spring.kafka.admin.auto-create=false",
    "app.outbox.relay.enabled=false"
})
class ProductSyncConcurrencyTest {
    private static final long TIMEOUT_SECONDS = 10;

    //one isolated postgres for this class, started and removed by testcontainers
    @Container
    private static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }

    @Autowired
    private ProductSyncService syncService;
    @Autowired
    private CommonProductRepository productRepository;
    @Autowired
    private ProductStrategyDispatcher strategyDispatcher;
    @Autowired
    private ProductSyncPublisher publisher;
    @Autowired
    private PlatformTransactionManager transactionManager;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    @MockitoBean
    private ProductClient productClient;

    @ParameterizedTest
    @ValueSource(ints = {2, 4})
    void concurrentDeliveriesCreateOnlyOneUpstreamProduct(int workerCount) throws Exception {
        UUID productId = saveProduct();
        UUID upstreamId = UUID.randomUUID();
        UUID accountId = UUID.randomUUID();
        ProductSyncMessage message = message(productId);
        ProductSyncService secondService = new ProductSyncService(
            productRepository, strategyDispatcher, productClient, publisher, transactionManager
        );
        CountDownLatch createStarted = new CountDownLatch(1);
        CountDownLatch finishCreate = new CountDownLatch(1);
        AtomicInteger creations = new AtomicInteger();
        when(productClient.findByExternalCode(ProductType.SERVICE, productId.toString()))
            .thenReturn(Optional.empty());
        when(productClient.create(any())).thenAnswer(invocation -> {
            MoySkladApiProductRequest request = invocation.getArgument(0);
            assertEquals(productId.toString(), request.getExternalCode());
            creations.incrementAndGet();
            createStarted.countDown();
            await(finishCreate, "The upstream response was not released");
            return upstream(upstreamId, accountId);
        });

        ExecutorService executor = Executors.newFixedThreadPool(workerCount);
        CountDownLatch workersReady = new CountDownLatch(workerCount);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<?>> tasks = new ArrayList<>();
        try {
            for (int i = 0; i < workerCount; i++) {
                ProductSyncService service = i % 2 == 0 ? syncService : secondService;
                tasks.add(executor.submit(() -> {
                    workersReady.countDown();
                    await(start, "Workers were not released");
                    service.sync(message);
                    return null;
                }));
            }
            await(workersReady, "Not all workers started");
            start.countDown();
            await(createStarted, "No worker reached upstream creation");

            //a separate connection must fail immediately - this proves the lock covers the http call
            DataAccessException lockFailure = assertThrows(DataAccessException.class, () -> jdbcTemplate.queryForObject(
                "select id from products where id = ? for update nowait", UUID.class, productId
            ));
            //postgres reports lock_not_available when another transaction holds the row lock
            SQLException sqlFailure = assertInstanceOf(SQLException.class, lockFailure.getCause());
            assertEquals("55P03", sqlFailure.getSQLState(), "Expected a row lock conflict");
            finishCreate.countDown();
            for (Future<?> task : tasks) {
                //get() also rethrows worker failures, so they fail the test
                task.get(TIMEOUT_SECONDS, TimeUnit.SECONDS);
            }

            assertEquals(1, creations.get());
            verify(productClient).findByExternalCode(ProductType.SERVICE, productId.toString());
            verify(productClient).create(any());
            ProductEntity saved = productRepository.findById(productId).orElseThrow();
            assertEquals(SyncStatus.SYNCED, saved.getSyncStatus());
            assertEquals(upstreamId, saved.getMoySkladId());
            assertEquals(accountId, saved.getAccountId());

            //a delayed failure for another delivery must not undo a successful sync
            secondService.markFailed(productId);
            assertEquals(SyncStatus.SYNCED, productRepository.findById(productId).orElseThrow().getSyncStatus());
        } finally {
            start.countDown();
            finishCreate.countDown();
            stop(executor, tasks);
            productRepository.deleteById(productId);
        }
    }

    @Test
    void differentProductsCanSynchronizeConcurrently() throws Exception {
        UUID firstId = saveProduct();
        UUID secondId = saveProduct();
        CountDownLatch bothCreating = new CountDownLatch(2);
        when(productClient.findByExternalCode(any(), any())).thenReturn(Optional.empty());
        when(productClient.create(any())).thenAnswer(invocation -> {
            //both products must reach http before either one finishes - there is no global lock
            bothCreating.countDown();
            await(bothCreating, "Different products blocked each other");
            return upstream(UUID.randomUUID(), UUID.randomUUID());
        });
        ExecutorService executor = Executors.newFixedThreadPool(2);
        List<Future<?>> tasks = new ArrayList<>();
        try {
            tasks.add(executor.submit(() -> syncService.sync(message(firstId))));
            tasks.add(executor.submit(() -> syncService.sync(message(secondId))));
            for (Future<?> task : tasks) {
                task.get(TIMEOUT_SECONDS, TimeUnit.SECONDS);
            }
            verify(productClient, times(2)).create(any());
            assertEquals(SyncStatus.SYNCED, productRepository.findById(firstId).orElseThrow().getSyncStatus());
            assertEquals(SyncStatus.SYNCED, productRepository.findById(secondId).orElseThrow().getSyncStatus());
        } finally {
            stop(executor, tasks);
            productRepository.deleteById(firstId);
            productRepository.deleteById(secondId);
        }
    }

    @Test
    void failedSyncRollsBackAndReleasesLockForRetry() throws Exception {
        UUID productId = saveProduct();
        UUID upstreamId = UUID.randomUUID();
        when(productClient.findByExternalCode(any(), any())).thenReturn(Optional.empty());
        when(productClient.create(any()))
            .thenThrow(new IllegalStateException("Upstream unavailable"))
            .thenReturn(upstream(upstreamId, UUID.randomUUID()));
        ExecutorService executor = Executors.newSingleThreadExecutor();
        List<Future<?>> tasks = new ArrayList<>();
        try {
            assertThrows(IllegalStateException.class, () -> syncService.sync(message(productId)));
            ProductEntity failed = productRepository.findById(productId).orElseThrow();
            assertEquals(SyncStatus.PENDING, failed.getSyncStatus());
            assertNull(failed.getMoySkladId());

            //retry from another thread, so it cannot reuse the failed call's transaction
            Future<?> retry = executor.submit(() -> syncService.sync(message(productId)));
            tasks.add(retry);
            retry.get(TIMEOUT_SECONDS, TimeUnit.SECONDS);
            ProductEntity saved = productRepository.findById(productId).orElseThrow();
            assertEquals(SyncStatus.SYNCED, saved.getSyncStatus());
            assertEquals(upstreamId, saved.getMoySkladId());
        } finally {
            stop(executor, tasks);
            productRepository.deleteById(productId);
        }
    }

    private UUID saveProduct() {
        ServiceEntity product = new ServiceEntity();
        product.setName("Concurrent delivery");
        //no transaction around the test - the product must be committed before other threads can read it
        return productRepository.saveAndFlush(product).getId();
    }

    private static void stop(ExecutorService executor, List<Future<?>> tasks) throws InterruptedException {
        tasks.forEach(task -> task.cancel(true));
        executor.shutdownNow();
        assertTrue(executor.awaitTermination(TIMEOUT_SECONDS, TimeUnit.SECONDS), "Sync workers did not terminate");
    }

    private static void await(CountDownLatch latch, String message) throws InterruptedException {
        assertTrue(latch.await(TIMEOUT_SECONDS, TimeUnit.SECONDS), message);
    }

    private static ProductSyncMessage message(UUID productId) {
        return new ProductSyncMessage(UUID.randomUUID(), productId, ProductType.SERVICE, Instant.now());
    }

    private static MoySkladApiProductResponse upstream(UUID id, UUID accountId) {
        MoySkladApiProductResponse.ServiceResponse response = new MoySkladApiProductResponse.ServiceResponse();
        response.setId(id);
        response.setAccountId(accountId);
        return response;
    }
}
