package ru.moysklad.moyskladapi.product.integration.moysklad.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.Setter;
import ru.moysklad.moyskladapi.integration.moysklad.dto.MoySkladListResponse;
import ru.moysklad.moyskladapi.product.persistence.entity.ProductType;

import java.math.BigDecimal;
import java.util.UUID;

@Setter
@Getter
@JsonIgnoreProperties(ignoreUnknown = true)
public abstract class MoySkladApiProductResponse {
    protected UUID id;
    protected UUID accountId;
    protected String name;
    protected String code;
    protected String description;
    protected String externalCode;
    protected ProductType type;
    protected BigDecimal price;
    protected Boolean archived;
    protected Boolean discountProhibited;
    protected Integer vat;
    protected Boolean vatEnabled;
    protected Integer effectiveVat;
    protected Boolean effectiveVatEnabled;

    protected MoySkladApiProductResponse() {
    }

    protected MoySkladApiProductResponse(
        UUID id,
        UUID accountId,
        String name,
        String code,
        String description,
        String externalCode,
        ProductType type,
        BigDecimal price,
        Boolean archived,
        Boolean discountProhibited,
        Integer vat,
        Boolean vatEnabled,
        Integer effectiveVat,
        Boolean effectiveVatEnabled
    ) {
        this.id = id;
        this.accountId = accountId;
        this.name = name;
        this.code = code;
        this.description = description;
        this.externalCode = externalCode;
        this.type = type;
        this.price = price;
        this.archived = archived;
        this.discountProhibited = discountProhibited;
        this.vat = vat;
        this.vatEnabled = vatEnabled;
        this.effectiveVat = effectiveVat;
        this.effectiveVatEnabled = effectiveVatEnabled;
    }

    @Setter
    @Getter
    public static class GoodResponse extends MoySkladApiProductResponse {
        private Double weight;
        private Double volume;
        private MoySkladApiProductRequest.AlcoholicData alcoholic;

        public GoodResponse() {
            this.type = ProductType.PRODUCT;
        }

        public GoodResponse(UUID id, UUID accountId, String name, String code, String description,
                           String externalCode, BigDecimal price, Boolean archived,
                           Boolean discountProhibited, Integer vat, Boolean vatEnabled,
                           Integer effectiveVat, Boolean effectiveVatEnabled,
                           Double weight, Double volume, MoySkladApiProductRequest.AlcoholicData alcoholic) {
            super(id, accountId, name, code, description, externalCode, ProductType.PRODUCT,
                price, archived, discountProhibited, vat, vatEnabled, effectiveVat, effectiveVatEnabled);
            this.weight = weight;
            this.volume = volume;
            this.alcoholic = alcoholic;
        }

    }

    public static class ServiceResponse extends MoySkladApiProductResponse {
        public ServiceResponse() {
            this.type = ProductType.SERVICE;
        }

        public ServiceResponse(UUID id, UUID accountId, String name, String code, String description,
                              String externalCode, BigDecimal price, Boolean archived,
                              Boolean discountProhibited, Integer vat, Boolean vatEnabled,
                              Integer effectiveVat, Boolean effectiveVatEnabled) {
            super(id, accountId, name, code, description, externalCode, ProductType.SERVICE,
                price, archived, discountProhibited, vat, vatEnabled, effectiveVat, effectiveVatEnabled);
        }
    }

    @Getter
    public static class BundleResponse extends MoySkladApiProductResponse {
        private MoySkladListResponse<BundleComponentResponse> components;

        public BundleResponse() {
            this.type = ProductType.BUNDLE;
        }

        public BundleResponse(UUID id, UUID accountId, String name, String code, String description,
                             String externalCode, BigDecimal price, Boolean archived,
                             Boolean discountProhibited, Integer vat, Boolean vatEnabled,
                             Integer effectiveVat, Boolean effectiveVatEnabled,
                             MoySkladListResponse<BundleComponentResponse> components) {
            super(id, accountId, name, code, description, externalCode, ProductType.BUNDLE,
                price, archived, discountProhibited, vat, vatEnabled, effectiveVat, effectiveVatEnabled);
            this.components = components;
        }

    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record BundleComponentResponse(
        AssortmentReference assortment,
        BigDecimal quantity
    ) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record AssortmentReference(
        String id,
        String name,
        MetadataReference meta
    ) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record MetadataReference(
        String href,
        String type,
        String mediaType
    ) {}
}
