package ru.moysklad.moySkladApi.product;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ru.moysklad.moySkladApi.product.dto.ProductRequest;
import ru.moysklad.moySkladApi.product.dto.ProductResponse;
import ru.moysklad.moySkladApi.product.entity.ProductType;
import ru.moysklad.moySkladApi.product.strategy.ProductStrategyDispatcher;
import ru.moysklad.moySkladApi.product.sync.ProductSyncPublisher;

import java.math.BigDecimal;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProductServiceTest {
    @Mock
    private ProductStrategyDispatcher strategyDispatcher;
    @Mock
    private ProductSyncPublisher syncPublisher;

    @InjectMocks
    private ProductService productService;

    @Test
    void createSavesThroughStrategyAndSchedulesSync() {
        UUID id = UUID.randomUUID();
        ProductRequest.ServiceRequest request =
                new ProductRequest.ServiceRequest("Delivery", "Delivery service", BigDecimal.TEN);
        ProductResponse response =
                new ProductResponse.ServiceResponse(id, "Delivery", "Delivery service", BigDecimal.TEN);
        when(strategyDispatcher.apply(request)).thenReturn(response);

        assertSame(response, productService.create(request));

        verify(strategyDispatcher).apply(request);
        verify(syncPublisher).publish(id, ProductType.SERVICE);
    }

    @Test
    void createRejectsNullRequestBeforeDispatching() {
        assertThrows(IllegalArgumentException.class, () -> productService.create(null));
        verifyNoInteractions(strategyDispatcher, syncPublisher);
    }

    @Test
    void createRejectsRequestWithoutTypeBeforeDispatching() {
        ProductRequest.ServiceRequest request =
                new ProductRequest.ServiceRequest("Delivery", "Delivery service", BigDecimal.TEN);
        request.setType(null);

        assertThrows(IllegalArgumentException.class, () -> productService.create(request));
        verifyNoInteractions(strategyDispatcher, syncPublisher);
    }

    @Test
    void createRejectsRequestWithMismatchedSubtypeBeforeDispatching() {
        ProductRequest.ServiceRequest request =
                new ProductRequest.ServiceRequest("Delivery", "Delivery service", BigDecimal.TEN);
        request.setType(ProductType.PRODUCT);

        assertThrows(IllegalArgumentException.class, () -> productService.create(request));
        verifyNoInteractions(strategyDispatcher, syncPublisher);
    }
}
