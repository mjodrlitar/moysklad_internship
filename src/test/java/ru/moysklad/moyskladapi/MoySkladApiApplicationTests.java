package ru.moysklad.moyskladapi;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import ru.moysklad.moyskladapi.product.api.dto.AlcoholicProductData;
import ru.moysklad.moyskladapi.product.api.dto.ProductRequest;
import ru.moysklad.moyskladapi.product.api.dto.ProductResponse;
import ru.moysklad.moyskladapi.product.application.ProductService;
import ru.moysklad.moyskladapi.product.cache.ProductCacheRepository;
import ru.moysklad.moyskladapi.product.persistence.entity.ProductEntity;
import ru.moysklad.moyskladapi.product.persistence.entity.SyncStatus;
import ru.moysklad.moyskladapi.product.persistence.repository.CommonProductRepository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

//real JPA/H2 transactions and strategies, with only the cache mocked.
//no transaction around the test: create commits before the independent lookup starts.
@SpringBootTest(properties = "spring.jpa.open-in-view=false")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class MoySkladApiApplicationTests {
    @Autowired
    private ProductService productService;
    @Autowired
    private CommonProductRepository productRepository;
    @MockitoBean
    private ProductCacheRepository cache;

    @BeforeEach
    void cacheOperationsRunOutsideDatabaseTransaction() {
        when(cache.findById(any())).thenAnswer(invocation -> {
            assertFalse(TransactionSynchronizationManager.isActualTransactionActive());
            return Optional.empty();
        });
        doAnswer(invocation -> {
            assertFalse(TransactionSynchronizationManager.isActualTransactionActive());
            return null;
        }).when(cache).save(any());
    }

    @Test
    void contextLoads() {
    }

    @ParameterizedTest
    @MethodSource("requests")
    void createdProductCanBeReadBeforeKafkaProcessesIt(ProductRequest request) {
        ProductResponse created = productService.create(request);

        ProductResponse loaded = productService.findById(created.getId());

        assertThat(loaded).usingRecursiveComparison().isEqualTo(created);
        assertThat(loaded.getSyncStatus()).isEqualTo(SyncStatus.PENDING);
        verify(cache).save(loaded);
    }

    @Test
    void bundleComponentsAreMappedBeforeTheReadTransactionCloses() {
        ProductResponse component = productService.create(
            new ProductRequest.ServiceRequest("Delivery", null, BigDecimal.TEN));
        ProductEntity savedComponent = productRepository.findById(component.getId()).orElseThrow();
        savedComponent.setMoySkladId(UUID.randomUUID());
        savedComponent.setAccountId(UUID.randomUUID());
        savedComponent.setSyncStatus(SyncStatus.SYNCED);
        productRepository.saveAndFlush(savedComponent);
        ProductResponse created = productService.create(new ProductRequest.BundleRequest(
            "Kit", "Bundle description", new BigDecimal("20.00"),
            List.of(new ProductRequest.BundleComponentRequest(component.getId(), new BigDecimal("2.00")))
        ));

        ProductResponse loaded = productService.findById(created.getId());

        assertThat(loaded).isInstanceOf(ProductResponse.BundleResponse.class)
            .usingRecursiveComparison().isEqualTo(created);
        verify(cache, never()).save(any());
    }

    private static Stream<ProductRequest> requests() {
        return Stream.of(
            new ProductRequest.GoodRequest("Вино", "Описание товара", new BigDecimal("1250.00"),
                1.2, 0.75, new AlcoholicProductData(true, 401, 12.5, 0.75)),
            new ProductRequest.ServiceRequest("Доставка", "До двери", new BigDecimal("450.00"))
        );
    }
}
