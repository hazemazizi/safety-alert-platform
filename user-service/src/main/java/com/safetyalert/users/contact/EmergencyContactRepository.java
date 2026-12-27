package com.safetyalert.users.contact;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.transaction.annotation.Transactional;

interface EmergencyContactRepository extends JpaRepository<EmergencyContact, UUID> {

    List<EmergencyContact> findByUserIdOrderByName(UUID userId);

    @Transactional
    long deleteByIdAndUserId(UUID id, UUID userId);
}
