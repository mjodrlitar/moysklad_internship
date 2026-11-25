package ru.moysklad.moySkladApi.product.sync;

import ru.moysklad.moySkladApi.product.entity.ProductType;

import java.time.Instant;
import java.util.UUID;

//kafka message asking to sync a locally saved product to MoySklad. it's a "thin" event: only a reference
//to the product, not its data - the consumer reloads the product from the db, so it always sends the current state
//and the message format doesn't change when a product gets new fields.
//sent as json, the record key is productId:
//{"eventId":"6f1c...","productId":"0b7e...","productType":"BUNDLE","occurredAt":"2026-11-11T17:40:12.345Z"}
public record ProductSyncMessage(
    //unique id of the event (the same as the outbox row id) - for tracing duplicates in logs
    UUID eventId,
    //products.id, also sent to MoySklad as externalCode
    UUID productId,
    //lets the consumer pick the strategy and check it against the db
    ProductType productType,
    //when the product was saved
    Instant occurredAt
) {
}
