package ru.moysklad.moyskladapi.product.sync;

import ru.moysklad.moyskladapi.product.persistence.entity.ProductType;

import java.time.Instant;
import java.util.UUID;

//The sync and cache-refresh topics carry the same product reference.
//Consumers load the current product state from the database.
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
