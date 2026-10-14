package ru.moysklad.moySkladApi.product.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@Entity
@DiscriminatorValue("BUNDLE")
@Table(name = "bundles")
public class BundleEntity extends ProductEntity{
    @OneToMany(mappedBy = "bundle", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<BundleComponentEntity> components = new ArrayList<>();

    public ProductType getType() { return ProductType.BUNDLE; }
}
