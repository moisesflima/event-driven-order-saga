package com.example.inventoryservice.adapters.out.persistence;

import com.example.inventoryservice.domain.InventoryReservation;
import com.example.inventoryservice.domain.ReservationStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Repository for inventory reservations.
 */
@Repository
public interface InventoryReservationRepository extends JpaRepository<InventoryReservation, UUID> {

    Optional<InventoryReservation> findByOrderIdAndSku(String orderId, String sku);

    List<InventoryReservation> findByOrderId(String orderId);

    List<InventoryReservation> findBySku(String sku);

    @Query("SELECT r FROM InventoryReservation r WHERE r.orderId = :orderId AND r.status = 'RESERVED'")
    List<InventoryReservation> findActiveByOrderId(@Param("orderId") String orderId);
}