package ru.moysklad.moyskladapi.product.api.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;
import ru.moysklad.moyskladapi.product.persistence.entity.ProductType;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Getter
@Setter
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonTypeInfo(
    use = JsonTypeInfo.Id.NAME,
    include = JsonTypeInfo.As.EXISTING_PROPERTY,
    property = "type",
    visible = true
)
@JsonSubTypes({
    @JsonSubTypes.Type(value = ProductRequest.GoodRequest.class, name = "PRODUCT"),
    @JsonSubTypes.Type(value = ProductRequest.ServiceRequest.class, name = "SERVICE"),
    @JsonSubTypes.Type(value = ProductRequest.BundleRequest.class, name = "BUNDLE")
})
public abstract class ProductRequest {
    @NotBlank
    protected String name;

    @NotNull
    protected ProductType type;

    protected String description;
    protected BigDecimal price;

    protected ProductRequest() {
    }

    protected ProductRequest(String name, ProductType type, String description, BigDecimal price) {
        this.name = name;
        this.type = type;
        this.description = description;
        this.price = price;
    }

    @Setter
    @Getter
    public static class GoodRequest extends ProductRequest {
        @NotNull
        private Double weight;
        @NotNull
        private Double volume;
        @Valid
        private AlcoholicProductData alcoholic;

        public GoodRequest() {
            this.type = ProductType.PRODUCT;
        }

        public GoodRequest(String name, String description, BigDecimal price,
                          Double weight, Double volume, AlcoholicProductData alcoholic) {
            super(name, ProductType.PRODUCT, description, price);
            this.weight = weight;
            this.volume = volume;
            this.alcoholic = alcoholic;
        }

    }

    public static class ServiceRequest extends ProductRequest {
        public ServiceRequest() {
            this.type = ProductType.SERVICE;
        }

        public ServiceRequest(String name, String description, BigDecimal price) {
            super(name, ProductType.SERVICE, description, price);
        }
    }

    @Getter
    public static class BundleRequest extends ProductRequest {
        @NotEmpty
        @Valid
        private List<BundleComponentRequest> components = new ArrayList<>();

        public BundleRequest() {
            this.type = ProductType.BUNDLE;
        }

        public BundleRequest(String name, String description, BigDecimal price,
                            List<BundleComponentRequest> components) {
            super(name, ProductType.BUNDLE, description, price);
            this.components = components == null ? new ArrayList<>() : components;
        }

        public void setComponents(List<BundleComponentRequest> components) {
            this.components = components == null ? new ArrayList<>() : components;
        }
    }

    public record BundleComponentRequest(
        @NotNull
        UUID productId,

        @NotNull @DecimalMin(value = "0.0", inclusive = false)
        BigDecimal quantity
    ) {}
}
