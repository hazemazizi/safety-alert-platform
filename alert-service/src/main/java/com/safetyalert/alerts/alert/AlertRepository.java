package com.safetyalert.alerts.alert;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

interface AlertRepository extends JpaRepository<Alert, UUID> {

    List<Alert> findByReporterIdOrderByCreatedAtDesc(UUID reporterId);

    List<Alert> findByStatusAndLatitudeBetweenAndLongitudeBetween(
            AlertStatus status, double south, double north, double west, double east);

    /** Locks the row, so that when two responders act at once the second one sees the first one's change. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from Alert a where a.id = :id")
    Optional<Alert> findForUpdate(UUID id);
}
