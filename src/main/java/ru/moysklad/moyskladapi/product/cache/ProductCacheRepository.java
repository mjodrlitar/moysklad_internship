package ru.moysklad.moyskladapi.product.cache;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;
import org.springframework.util.Assert;
import ru.moysklad.moyskladapi.product.api.dto.ProductResponse;
import ru.moysklad.moyskladapi.product.persistence.entity.ProductType;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

//JSON snapshots of goods and services, addressed by the local products.id.
//Redis/JSON errors propagate: the caller decides whether to fall back to the DB or retry an event.
//StringRedisTemplate already translates Redis exceptions; JPA exception translation is not needed here.
@Component
public class ProductCacheRepository {
    private static final String KEY_PREFIX = "products:v2:";
    //A read started before synchronization committed can reach Redis after the refresh.
    private static final DefaultRedisScript<Long> SAVE_WITHOUT_MOYSKLAD_ID = new DefaultRedisScript<>("""
        local current = redis.call('GET', KEYS[1])
        if current then
            local ok, snapshot = pcall(cjson.decode, current)
            if ok and type(snapshot) == 'table' and snapshot.id == ARGV[3]
                and snapshot.type == ARGV[4] and type(snapshot.moySkladId) == 'string' then
                return 0
            end
        end
        redis.call('SET', KEYS[1], ARGV[1], 'PX', ARGV[2])
        return 1
        """, Long.class);

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final Duration ttl;

    public ProductCacheRepository(
        StringRedisTemplate redisTemplate,
        ObjectMapper objectMapper,
        @Value("${app.product-cache.ttl}") Duration ttl
    ) {
        Assert.isTrue(ttl != null && ttl.toMillis() > 0, "Product cache TTL must be at least 1ms");
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
        this.ttl = ttl;
    }

    public void save(ProductResponse product) {
        validate(product);
        String key = key(product.getId());
        String json = objectMapper.writeValueAsString(product);
        if (product.getMoySkladId() == null) {
            redisTemplate.execute(SAVE_WITHOUT_MOYSKLAD_ID, List.of(key),
                json, Long.toString(ttl.toMillis()), product.getId().toString(), product.getType().name());
            return;
        }
        redisTemplate.opsForValue().set(key, json, ttl);
    }

    public Optional<ProductResponse> findById(UUID id) {
        String json = redisTemplate.opsForValue().get(key(id));
        if (json == null) {
            return Optional.empty();
        }
        ProductResponse product = objectMapper.readValue(json, ProductResponse.class);
        validate(product);
        if (!id.equals(product.getId())) {
            throw new IllegalStateException("Cached product id does not match its Redis key");
        }
        return Optional.of(product);
    }

    public void deleteById(UUID id) {
        redisTemplate.delete(key(id));
    }

    private static String key(UUID id) {
        Assert.notNull(id, "Product id must not be null");
        return KEY_PREFIX + id;
    }

    private static void validate(ProductResponse product) {
        Assert.notNull(product, "Cached product must not be null");
        Assert.notNull(product.getId(), "Product id must not be null");
        boolean supported = product instanceof ProductResponse.GoodResponse && product.getType() == ProductType.PRODUCT
            || product instanceof ProductResponse.ServiceResponse && product.getType() == ProductType.SERVICE;
        Assert.isTrue(supported, "Product cache supports only matching PRODUCT and SERVICE response types");
    }
}
