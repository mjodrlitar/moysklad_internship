package ru.moysklad.moyskladapi.product.persistence.entity;

//state of a product's sync to MoySklad
public enum SyncStatus {
    //saved locally, waiting for the async sync
    PENDING,
    //created in MoySklad, moySkladId is set
    SYNCED,
    //sync gave up (retries are over or the error isn't retryable), the message is in the DLT
    FAILED
}
