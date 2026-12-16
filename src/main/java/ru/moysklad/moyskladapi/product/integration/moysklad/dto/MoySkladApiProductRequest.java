package ru.moysklad.moyskladapi.product.integration.moysklad.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import ru.moysklad.moyskladapi.product.persistence.entity.ProductType;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

//using the same logic as for entities, but on the DTO level: one common abstract class from which the enum-based
//subclasses are inherited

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
    @JsonSubTypes.Type(value = MoySkladApiProductRequest.GoodRequest.class, name = "PRODUCT"),
    @JsonSubTypes.Type(value = MoySkladApiProductRequest.ServiceRequest.class, name = "SERVICE"),
    @JsonSubTypes.Type(value = MoySkladApiProductRequest.BundleRequest.class, name = "BUNDLE")
})
public abstract class MoySkladApiProductRequest {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    protected UUID id;

    @NotBlank
    protected String name;

    @NotNull
    protected ProductType type;

    protected String code;
    //our products.id - lets the sync find an already created MoySklad entity instead of creating a duplicate
    protected String externalCode;
    protected String description;
    protected BigDecimal price;
    protected Boolean discountProhibited;
    protected Integer vat;
    protected Boolean vatEnabled;
    protected Integer effectiveVat;
    protected Boolean effectiveVatEnabled;

    protected MoySkladApiProductRequest() {
    }

    protected MoySkladApiProductRequest(
        String name,
        ProductType type,
        String code,
        String description,
        BigDecimal price,
        Boolean discountProhibited,
        Integer vat,
        Boolean vatEnabled,
        Integer effectiveVat,
        Boolean effectiveVatEnabled
    ) {
        this.name = name;
        this.type = type;
        this.code = code;
        this.description = description;
        this.price = price;
        this.discountProhibited = discountProhibited;
        this.vat = vat;
        this.vatEnabled = vatEnabled;
        this.effectiveVat = effectiveVat;
        this.effectiveVatEnabled = effectiveVatEnabled;
    }

    @Setter
    @Getter
    public static class GoodRequest extends MoySkladApiProductRequest {
        private Double weight;
        private Double volume;
        private AlcoholicData alcoholic;

        public GoodRequest() {
            this.type = ProductType.PRODUCT;
        }

        public GoodRequest(String name, String code, String description, BigDecimal price,
                          Double weight, Double volume, AlcoholicData alcoholic) {
            super(name, ProductType.PRODUCT, code, description, price, null, null, null, null, null);
            this.weight = weight;
            this.volume = volume;
            this.alcoholic = alcoholic;
        }

    }

    public static class ServiceRequest extends MoySkladApiProductRequest {
        public ServiceRequest() {
            this.type = ProductType.SERVICE;
        }

        public ServiceRequest(String name, String code, String description, BigDecimal price) {
            super(name, ProductType.SERVICE, code, description, price, null, null, null, null, null);
        }
    }

    @Getter
    public static class BundleRequest extends MoySkladApiProductRequest {
        private List<BundleComponentRequest> components = new ArrayList<>();

        public BundleRequest() {
            this.type = ProductType.BUNDLE;
        }

        public BundleRequest(String name, String code, String description, BigDecimal price,
                            List<BundleComponentRequest> components) {
            super(name, ProductType.BUNDLE, code, description, price, null, null, null, null, null);
            this.components = components == null ? new ArrayList<>() : components;
        }

        public void setComponents(List<BundleComponentRequest> components) {
            this.components = components == null ? new ArrayList<>() : components;
        }
    }

    public record BundleComponentRequest(
        AssortmentReference assortment,
        BigDecimal quantity
    ) {}

    public record AssortmentReference(MetaReference meta) {}

    public record MetaReference(
        String href,
        String type,
        String mediaType
    ) {}

    public record AlcoholicData(
        Boolean excise,
        Integer type,
        Double strength,
        Double volume
    ) {}
}
