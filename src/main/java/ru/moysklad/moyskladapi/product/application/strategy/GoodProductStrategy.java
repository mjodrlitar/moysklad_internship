package ru.moysklad.moyskladapi.product.application.strategy;

import org.springframework.stereotype.Component;
import ru.moysklad.moyskladapi.product.api.dto.AlcoholicProductData;
import ru.moysklad.moyskladapi.product.api.dto.ProductRequest;
import ru.moysklad.moyskladapi.product.api.dto.ProductResponse;
import ru.moysklad.moyskladapi.product.integration.moysklad.dto.MoySkladApiProductRequest;
import ru.moysklad.moyskladapi.product.persistence.entity.GoodEntity;
import ru.moysklad.moyskladapi.product.persistence.entity.ProductEntity;
import ru.moysklad.moyskladapi.product.persistence.entity.ProductType;
import ru.moysklad.moyskladapi.product.persistence.repository.GoodRepository;

@Component
public class GoodProductStrategy implements ProductStrategy {
    private final GoodRepository repository;

    public GoodProductStrategy(GoodRepository repository) {
        this.repository = repository;
    }

    @Override
    public ProductType type() {
        return ProductType.PRODUCT;
    }

    @Override
    public ProductResponse create(ProductRequest request) {
        return toResponse(repository.save(toEntity((ProductRequest.GoodRequest) request)));
    }

    @Override
    public MoySkladApiProductRequest toMoySkladRequest(ProductEntity product) {
        return toMoySkladRequest((GoodEntity) product);
    }

    @Override
    public ProductResponse toResponse(ProductEntity product) {
        return toResponse((GoodEntity) product);
    }

    private GoodEntity toEntity(ProductRequest.GoodRequest request) {
        GoodEntity entity = new GoodEntity();
        entity.setName(request.getName());
        entity.setDescription(request.getDescription());
        entity.setPrice(request.getPrice());
        applySpecificFields(entity, request);
        return entity;
    }

    private void applySpecificFields(GoodEntity entity, ProductRequest.GoodRequest request) {
        entity.setWeight(request.getWeight());
        entity.setVolume(request.getVolume());
        entity.setAlcoholic(toEntityAlcoholicData(request.getAlcoholic()));
    }

    private MoySkladApiProductRequest toMoySkladRequest(GoodEntity good) {
        return new MoySkladApiProductRequest.GoodRequest(
            good.getName(),
            good.getCode(),
            good.getDescription(),
            good.getPrice(),
            good.getWeight(),
            good.getVolume(),
            toMoySkladAlcoholicData(good.getAlcoholic())
        );
    }

    private ProductResponse.GoodResponse toResponse(GoodEntity good) {
        ProductResponse.GoodResponse response = new ProductResponse.GoodResponse(
            good.getId(),
            good.getName(),
            good.getDescription(),
            good.getPrice(),
            good.getWeight(),
            good.getVolume(),
            toApiAlcoholicData(good.getAlcoholic())
        );
        response.setSyncStatus(good.getSyncStatus());
        response.setMoySkladId(good.getMoySkladId());
        return response;
    }

    private GoodEntity.AlcoholicProductData toEntityAlcoholicData(
        AlcoholicProductData data
    ) {
        if (data == null) {
            return null;
        }
        GoodEntity.AlcoholicProductData entityData = new GoodEntity.AlcoholicProductData();
        entityData.setExcise(data.excise());
        entityData.setType(data.type());
        entityData.setStrength(data.strength());
        entityData.setVolume(data.volume());
        return entityData;
    }

    private MoySkladApiProductRequest.AlcoholicData toMoySkladAlcoholicData(
        GoodEntity.AlcoholicProductData data
    ) {
        if (data == null) {
            return null;
        }
        return new MoySkladApiProductRequest.AlcoholicData(
            data.getExcise(),
            data.getType(),
            data.getStrength(),
            data.getVolume()
        );
    }

    private AlcoholicProductData toApiAlcoholicData(
        GoodEntity.AlcoholicProductData data
    ) {
        if (data == null) {
            return null;
        }
        return new AlcoholicProductData(
            data.getExcise(),
            data.getType(),
            data.getStrength(),
            data.getVolume()
        );
    }

}
