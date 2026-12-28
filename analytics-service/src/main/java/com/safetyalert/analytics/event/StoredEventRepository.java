package com.safetyalert.analytics.event;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface StoredEventRepository extends JpaRepository<StoredEvent, UUID> {
}
