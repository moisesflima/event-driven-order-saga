package com.example.common.idempotency;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.util.Optional;
import java.util.UUID;

/**
 * Repository for processed messages.
 */
@Repository
public interface ProcessedMessageRepository extends JpaRepository<ProcessedMessage, UUID> {

    /**
     * Checks if a message has already been processed by a specific consumer.
     */
    @Query("SELECT CASE WHEN COUNT(pm) > 0 THEN true ELSE false END FROM ProcessedMessage pm WHERE pm.consumerName = :consumerName AND pm.eventId = :eventId")
    boolean existsByConsumerNameAndEventId(@Param("consumerName") String consumerName, @Param("eventId") UUID eventId);

    /**
     * Finds a processed message by consumer and event ID.
     */
    Optional<ProcessedMessage> findByConsumerNameAndEventId(@Param("consumerName") String consumerName, @Param("eventId") UUID eventId);
}