package ru.moysklad.moySkladApi.product.outbox;

import jakarta.persistence.LockModeType;
import jakarta.persistence.QueryHint;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.QueryHints;

import java.util.List;
import java.util.UUID;

public interface OutboxEventRepository extends JpaRepository<OutboxEvent, UUID> {
    //locks the oldest pending rows. lock timeout -2 is hibernate's SKIP LOCKED: with several app instances
    //each one takes its own rows instead of waiting for (and then publishing) the same ones
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "-2"))
    @Query("select e from OutboxEvent e order by e.createdAt")
    List<OutboxEvent> lockNextBatch(Pageable pageable);
}
