package ru.moysklad.moySkladApi.product.strategy;

import org.springframework.stereotype.Component;
import ru.moysklad.moySkladApi.product.dto.AlcoholicProductData;
import ru.moysklad.moySkladApi.product.dto.MoySkladApiProductRequest;
import ru.moysklad.moySkladApi.product.dto.ProductRequest;
import ru.moysklad.moySkladApi.product.dto.ProductResponse;
import ru.moysklad.moySkladApi.product.entity.GoodEntity;
import ru.moysklad.moySkladApi.product.entity.ProductEntity;
import ru.moysklad.moySkladApi.product.entity.ProductType;

@Component
public class GoodProductStrategy extends AbstractProductStrategy {
    @Override
    public ProductType type() {
        return ProductType.PRODUCT;
    }

    @Override
    public ProductEntity toEntity(ProductRequest request) {
        ProductRequest.GoodRequest goodRequest = requireGoodRequest(request);
        GoodEntity entity = new GoodEntity();
        copyRequestFields(entity, request);
        entity.setWeight(goodRequest.getWeight());
        entity.setVolume(goodRequest.getVolume());
        entity.setAlcoholic(toEntityAlcoholicData(goodRequest.getAlcoholic()));
        return entity;
    }

    @Override
    public ProductEntity updateEntity(ProductEntity existing, ProductRequest request) {
        requireMatchingType(existing, request);
        ProductEntity updated = toEntity(request);
        preserveLocalFields(updated, existing);
        return updated;
    }

    @Override
    public MoySkladApiProductRequest toMoySkladRequest(ProductEntity entity) {
        if (!(entity instanceof GoodEntity good)) {
            throw new IllegalArgumentException("PRODUCT type requires GoodEntity");
        }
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

    @Override
    public ProductResponse toResponse(ProductEntity entity) {
        if (!(entity instanceof GoodEntity good)) {
            throw new IllegalArgumentException("PRODUCT type requires GoodEntity");
        }
        return new ProductResponse.GoodResponse(
            good.getId(),
            good.getName(),
            good.getDescription(),
            good.getPrice(),
            good.getWeight(),
            good.getVolume(),
            toApiAlcoholicData(good.getAlcoholic())
        );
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

    private ProductRequest.GoodRequest requireGoodRequest(ProductRequest request) {
        if (!(request instanceof ProductRequest.GoodRequest goodRequest)
            || request.getType() != ProductType.PRODUCT) {
            throw new IllegalArgumentException("PRODUCT type requires GoodRequest");
        }
        return goodRequest;
    }
}
