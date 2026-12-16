package ru.moysklad.moyskladapi.product.sync;

//a sync error that won't go away on retry (broken message, data mismatch) - goes straight to the DLT
public class NonRetryableSyncException extends RuntimeException {
    public NonRetryableSyncException(String message) {
        super(message);
    }
}
