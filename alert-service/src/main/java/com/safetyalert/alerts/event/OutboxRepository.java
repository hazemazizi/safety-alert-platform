package com.safetyalert.alerts.event;

import jakarta.persistence.LockModeType;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

interface OutboxRepository extends JpaRepository<OutboxEvent, Long> {

    /** Oldest first. The lock stops two running copies of this service from sending the same event. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    List<OutboxEvent> findTop100BySentAtIsNullOrderById();
}
