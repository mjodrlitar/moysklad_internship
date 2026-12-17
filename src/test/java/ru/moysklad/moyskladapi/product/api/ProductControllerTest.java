package ru.moysklad.moyskladapi.product.api;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;
import ru.moysklad.moyskladapi.product.api.dto.ProductRequest;
import ru.moysklad.moyskladapi.product.api.dto.ProductResponse;
import ru.moysklad.moyskladapi.product.application.ProductService;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ProductController.class)
class ProductControllerTest {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private ProductService productService;

    @Test
    void getReturnsProductByLocalId() throws Exception {
        UUID id = UUID.randomUUID();
        when(productService.findById(id)).thenReturn(
            new ProductResponse.ServiceResponse(id, "Delivery", null, BigDecimal.TEN));

        mockMvc.perform(get("/api/products/{id}", id))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(id.toString()))
            .andExpect(jsonPath("$.name").value("Delivery"))
            .andExpect(jsonPath("$.type").value("SERVICE"));
    }

    @Test
    void getReturnsNotFoundForUnknownId() throws Exception {
        UUID id = UUID.randomUUID();
        when(productService.findById(id)).thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND));

        mockMvc.perform(get("/api/products/{id}", id)).andExpect(status().isNotFound());
    }

    @Test
    void getRejectsInvalidUuid() throws Exception {
        mockMvc.perform(get("/api/products/not-a-uuid"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.title").value("Bad Request"));
        verifyNoInteractions(productService);
    }

    @Test
    void createReturnsCreatedProduct() throws Exception {
        UUID id = UUID.randomUUID();
        ProductResponse product = new ProductResponse.ServiceResponse(
            id, "Delivery", "Delivery service", BigDecimal.TEN
        );
        when(productService.create(any())).thenReturn(product);
        ProductRequest request =
            new ProductRequest.ServiceRequest("Delivery", "Delivery service", BigDecimal.TEN);

        mockMvc.perform(post("/api/products")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.id").value(id.toString()))
            .andExpect(jsonPath("$.name").value("Delivery"))
            .andExpect(jsonPath("$.type").value("SERVICE"));

        verify(productService).create(any());
    }

    @Test
    void createRejectsInvalidProduct() throws Exception {
        mockMvc.perform(post("/api/products")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"type":"SERVICE","name":" "}
                    """))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.violations[0].fieldName").value("name"));
    }

    @Test
    void createMapsDataIntegrityViolationToConflict() throws Exception {
        when(productService.create(any())).thenThrow(new DataIntegrityViolationException("Duplicate product"));

        mockMvc.perform(post("/api/products")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(
                    new ProductRequest.ServiceRequest("Delivery", null, BigDecimal.TEN)
                )))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.title").value("Conflict"));
    }
}
