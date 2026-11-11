package ru.moysklad.moySkladApi.product.outbox;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

//a message waiting to be published to kafka. it's saved in the same transaction as the product itself,
//so either both are committed or neither is. OutboxRelay publishes pending rows and deletes them
@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "outbox_events", indexes = @Index(name = "idx_outbox_events_created_at", columnList = "created_at"))
public class OutboxEvent {
    private static final int MAX_ERROR_LENGTH = 1000;

    //the same as eventId inside the payload
    @Id
    private UUID id;

    @Column(nullable = false)
    private String topic;

    //kafka record key - the product id, so all messages of one product go to the same partition in order
    @Column(name = "message_key", nullable = false)
    private String messageKey;

    //already serialized json, the relay sends it as is
    @Column(nullable = false, length = 4000)
    private String payload;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    //failed publish attempts and the last error - to see why a row is stuck
    @Column(nullable = false)
    private int attempts;

    @Column(length = MAX_ERROR_LENGTH)
    private String lastError;

    public static OutboxEvent create(UUID id, String topic, String messageKey, String payload) {
        OutboxEvent event = new OutboxEvent();
        event.id = id;
        event.topic = topic;
        event.messageKey = messageKey;
        event.payload = payload;
        event.createdAt = Instant.now();
        return event;
    }

    public void registerFailure(String error) {
        attempts++;
        lastError = error == null || error.length() <= MAX_ERROR_LENGTH ? error : error.substring(0, MAX_ERROR_LENGTH);
    }
}
