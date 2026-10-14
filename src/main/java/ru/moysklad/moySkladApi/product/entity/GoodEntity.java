package ru.moysklad.moySkladApi.product.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;

@Getter
@Setter
@Entity
@DiscriminatorValue("PRODUCT")
@Table(name = "goods")
public class GoodEntity extends ProductEntity{
    @Column(nullable = false)
    private Double weight;

    @Column(nullable = false)
    private Double volume;

    @Column(nullable = false)
    @Embedded
    @AttributeOverrides({
        @AttributeOverride(name = "excise", column = @Column(name = "alcoholic_excise")),
        @AttributeOverride(name = "type", column = @Column(name = "alcoholic_type")),
        @AttributeOverride(name = "strength", column = @Column(name = "alcoholic_strength")),
        @AttributeOverride(name = "volume", column = @Column(name = "alcoholic_volume"))
    })
    private AlcoholicProductData alcoholic;

    public ProductType getType() { return ProductType.PRODUCT; }

    @Embeddable
    @Getter
    @Setter
    public static class AlcoholicProductData implements Serializable {
        private Boolean excise;
        private Integer type;
        private Double strength;
        private Double volume;
    }
}
