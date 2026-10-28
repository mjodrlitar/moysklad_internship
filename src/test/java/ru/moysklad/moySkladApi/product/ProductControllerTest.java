package ru.moysklad.moySkladApi.product;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import ru.moysklad.moySkladApi.product.dto.ProductRequest;
import ru.moysklad.moySkladApi.product.dto.ProductResponse;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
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
    void getAllReturnsProducts() throws Exception {
        UUID id = UUID.randomUUID();
        ProductResponse product = new ProductResponse.ServiceResponse(
            id, "Delivery", "Delivery service", BigDecimal.TEN
        );
        when(productService.getAll()).thenReturn(List.of(product));

        mockMvc.perform(get("/api/products"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].id").value(id.toString()))
            .andExpect(jsonPath("$[0].name").value("Delivery"))
            .andExpect(jsonPath("$[0].type").value("SERVICE"))
            .andExpect(jsonPath("$[0].description").value("Delivery service"))
            .andExpect(jsonPath("$[0].price").value(10));

        verify(productService).getAll();
    }

    @Test
    void getByIdReturnsProduct() throws Exception {
        UUID id = UUID.randomUUID();
        ProductResponse product = new ProductResponse.ServiceResponse(
            id, "Delivery", "Delivery service", BigDecimal.TEN
        );
        when(productService.getById(id)).thenReturn(product);

        mockMvc.perform(get("/api/products/{id}", id))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(id.toString()))
            .andExpect(jsonPath("$.name").value("Delivery"))
            .andExpect(jsonPath("$.type").value("SERVICE"));

        verify(productService).getById(id);
    }

    @Test
    void createReturnsCreatedProduct() throws Exception {
        UUID id = UUID.randomUUID();
        ProductResponse product = new ProductResponse.ServiceResponse(
            id, "Delivery", "Delivery service", BigDecimal.TEN
        );
        when(productService.create(any())).thenReturn(product);

        ProductRequest request = new ProductRequest.ServiceRequest(
            "Delivery", "Delivery service", BigDecimal.TEN
        );

        mockMvc.perform(post("/api/products")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.id").value(id.toString()))
            .andExpect(jsonPath("$.name").value("Delivery"))
            .andExpect(jsonPath("$.type").value("SERVICE"));

        ArgumentCaptor<ProductRequest> requestCaptor = ArgumentCaptor.forClass(ProductRequest.class);
        verify(productService).create(requestCaptor.capture());
        ProductRequest.ServiceRequest actualRequest = assertInstanceOf(
            ProductRequest.ServiceRequest.class, requestCaptor.getValue()
        );
        assertEquals(request.getName(), actualRequest.getName());
        assertEquals(request.getDescription(), actualRequest.getDescription());
        assertEquals(request.getPrice(), actualRequest.getPrice());
    }

    @Test
    void createRejectsInvalidProduct() throws Exception {
        String request = """
            {
              "type": "SERVICE",
              "name": " "
            }
            """;

        mockMvc.perform(post("/api/products")
                .contentType(MediaType.APPLICATION_JSON)
                .content(request))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.violations[0].fieldName").value("name"));
    }

    @Test
    void createRejectsMalformedJson() throws Exception {
        mockMvc.perform(post("/api/products")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.title").value("Bad Request"))
            .andExpect(jsonPath("$.detail").value(
                "The request body could not be read. Please check the JSON format and field values."
            ));
    }

    @Test
    void getByIdRejectsInvalidUuid() throws Exception {
        mockMvc.perform(get("/api/products/not-a-uuid"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.title").value("Bad Request"))
            .andExpect(jsonPath("$.detail").value("Parameter 'id' has an invalid format or value."));
    }

    @Test
    void createMapsInvalidArgumentToBadRequest() throws Exception {
        when(productService.create(any())).thenThrow(new IllegalArgumentException("Invalid product"));

        mockMvc.perform(post("/api/products")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(
                    new ProductRequest.ServiceRequest("Delivery", null, BigDecimal.TEN)
                )))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.title").value("Bad Request"))
            .andExpect(jsonPath("$.detail").value(
                "One or more request values are invalid. Please check the submitted data."
            ));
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
            .andExpect(jsonPath("$.title").value("Conflict"))
            .andExpect(jsonPath("$.detail").value(
                "The data could not be saved because it conflicts with an existing record or constraint."
            ));
    }

    @Test
    void updateReturnsUpdatedProduct() throws Exception {
        UUID id = UUID.randomUUID();
        ProductResponse product = new ProductResponse.ServiceResponse(
            id, "Delivery", "Updated service", BigDecimal.TEN
        );
        when(productService.update(any(), any())).thenReturn(product);

        ProductRequest request = new ProductRequest.ServiceRequest(
            "Delivery", "Updated service", BigDecimal.TEN
        );

        mockMvc.perform(put("/api/products/{id}", id)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(id.toString()))
            .andExpect(jsonPath("$.description").value("Updated service"));

        ArgumentCaptor<UUID> idCaptor = ArgumentCaptor.forClass(UUID.class);
        ArgumentCaptor<ProductRequest> requestCaptor = ArgumentCaptor.forClass(ProductRequest.class);
        verify(productService).update(idCaptor.capture(), requestCaptor.capture());
        assertEquals(id, idCaptor.getValue());
        ProductRequest.ServiceRequest actualRequest = assertInstanceOf(
            ProductRequest.ServiceRequest.class, requestCaptor.getValue()
        );
        assertEquals(request.getName(), actualRequest.getName());
        assertEquals(request.getDescription(), actualRequest.getDescription());
        assertEquals(request.getPrice(), actualRequest.getPrice());
    }

    @Test
    void deleteReturnsNoContent() throws Exception {
        UUID id = UUID.randomUUID();

        mockMvc.perform(delete("/api/products/{id}", id))
            .andExpect(status().isNoContent());

        verify(productService).delete(id);
    }
}
