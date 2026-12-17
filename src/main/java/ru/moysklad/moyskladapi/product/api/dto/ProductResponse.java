package ru.moysklad.moyskladapi.product.api.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import lombok.Getter;
import lombok.Setter;
import ru.moysklad.moyskladapi.product.persistence.entity.ProductType;
import ru.moysklad.moyskladapi.product.persistence.entity.SyncStatus;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Setter
@Getter
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonTypeInfo(
    use = JsonTypeInfo.Id.NAME,
    include = JsonTypeInfo.As.EXISTING_PROPERTY,
    property = "type",
    visible = true
)
@JsonSubTypes({
    @JsonSubTypes.Type(value = ProductResponse.GoodResponse.class, name = "PRODUCT"),
    @JsonSubTypes.Type(value = ProductResponse.ServiceResponse.class, name = "SERVICE"),
    @JsonSubTypes.Type(value = ProductResponse.BundleResponse.class, name = "BUNDLE")
})
public abstract class ProductResponse {
    protected UUID id;
    protected UUID moySkladId;
    protected String name;
    protected ProductType type;
    protected String description;
    protected BigDecimal price;
    //PENDING right after creation, becomes SYNCED once the async sync to MoySklad succeeds
    protected SyncStatus syncStatus;

    protected ProductResponse() {
    }

    protected ProductResponse(UUID id, String name, ProductType type, String description, BigDecimal price) {
        this.id = id;
        this.name = name;
        this.type = type;
        this.description = description;
        this.price = price;
    }

    @Setter
    @Getter
    public static class GoodResponse extends ProductResponse {
        private Double weight;
        private Double volume;
        private AlcoholicProductData alcoholic;

        public GoodResponse() {
            this.type = ProductType.PRODUCT;
        }

        public GoodResponse(UUID id, String name, String description, BigDecimal price,
                           Double weight, Double volume, AlcoholicProductData alcoholic) {
            super(id, name, ProductType.PRODUCT, description, price);
            this.weight = weight;
            this.volume = volume;
            this.alcoholic = alcoholic;
        }

    }

    public static class ServiceResponse extends ProductResponse {
        public ServiceResponse() {
            this.type = ProductType.SERVICE;
        }

        public ServiceResponse(UUID id, String name, String description, BigDecimal price) {
            super(id, name, ProductType.SERVICE, description, price);
        }
    }

    @Getter
    public static class BundleResponse extends ProductResponse {
        private List<BundleComponentResponse> components = new ArrayList<>();

        public BundleResponse() {
            this.type = ProductType.BUNDLE;
        }

        public BundleResponse(UUID id, String name, String description, BigDecimal price,
                             List<BundleComponentResponse> components) {
            super(id, name, ProductType.BUNDLE, description, price);
            this.components = components == null ? new ArrayList<>() : components;
        }

        public void setComponents(List<BundleComponentResponse> components) {
            this.components = components == null ? new ArrayList<>() : components;
        }
    }

    public record BundleComponentResponse(
        UUID productId,
        BigDecimal quantity
    ) {}
}
