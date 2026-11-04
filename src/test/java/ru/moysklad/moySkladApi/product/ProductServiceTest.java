package ru.moysklad.moySkladApi.product;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ru.moysklad.moySkladApi.product.dto.ProductRequest;
import ru.moysklad.moySkladApi.product.dto.ProductResponse;
import ru.moysklad.moySkladApi.product.strategy.ProductStrategyDispatcher;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProductServiceTest {
    @Mock
    private ProductStrategyDispatcher strategyDispatcher;

    @InjectMocks
    private ProductService productService;

    @Test
    void createDelegatesRequestToProductStrategyDispatcher() {
        ProductRequest.ServiceRequest request =
                new ProductRequest.ServiceRequest("Delivery", "Delivery service", BigDecimal.TEN);
        ProductResponse response =
                new ProductResponse.ServiceResponse(null, "Delivery", "Delivery service", BigDecimal.TEN);
        when(strategyDispatcher.apply(request)).thenReturn(response);

        assertSame(response, productService.create(request));

        verify(strategyDispatcher).apply(request);
    }

    @Test
    void createRejectsNullRequestBeforeDispatching() {
        assertThrows(IllegalArgumentException.class, () -> productService.create(null));
        verifyNoInteractions(strategyDispatcher);
    }

    @Test
    void createRejectsRequestWithoutTypeBeforeDispatching() {
        ProductRequest.ServiceRequest request =
                new ProductRequest.ServiceRequest("Delivery", "Delivery service", BigDecimal.TEN);
        request.setType(null);

        assertThrows(IllegalArgumentException.class, () -> productService.create(request));
        verifyNoInteractions(strategyDispatcher);
    }

    @Test
    void createRejectsRequestWithMismatchedSubtypeBeforeDispatching() {
        ProductRequest.ServiceRequest request =
                new ProductRequest.ServiceRequest("Delivery", "Delivery service", BigDecimal.TEN);
        request.setType(ru.moysklad.moySkladApi.product.entity.ProductType.PRODUCT);

        assertThrows(IllegalArgumentException.class, () -> productService.create(request));
        verifyNoInteractions(strategyDispatcher);
    }
}
