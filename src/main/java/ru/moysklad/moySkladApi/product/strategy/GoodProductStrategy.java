package ru.moysklad.moySkladApi.product.strategy;

import org.springframework.stereotype.Component;
import ru.moysklad.moySkladApi.product.dto.AlcoholicProductData;
import ru.moysklad.moySkladApi.product.dto.MoySkladApiProductRequest;
import ru.moysklad.moySkladApi.product.dto.ProductRequest;
import ru.moysklad.moySkladApi.product.dto.ProductResponse;
import ru.moysklad.moySkladApi.product.entity.GoodEntity;
import ru.moysklad.moySkladApi.product.entity.ProductType;
import ru.moysklad.moySkladApi.product.repo.GoodRepository;

@Component
public class GoodProductStrategy extends AbstractProductStrategy<ProductRequest.GoodRequest, GoodEntity> {
    public GoodProductStrategy(GoodRepository repository) {
        super(repository);
    }

    @Override
    public ProductType type() {
        return ProductType.PRODUCT;
    }

    @Override
    protected GoodEntity newEntity() {
        return new GoodEntity();
    }

    @Override
    protected void applySpecificFields(GoodEntity entity, ProductRequest.GoodRequest request) {
        entity.setWeight(request.getWeight());
        entity.setVolume(request.getVolume());
        entity.setAlcoholic(toEntityAlcoholicData(request.getAlcoholic()));
    }

    @Override
    public MoySkladApiProductRequest toMoySkladRequest(GoodEntity good) {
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
    public ProductResponse toResponse(GoodEntity good) {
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

}
