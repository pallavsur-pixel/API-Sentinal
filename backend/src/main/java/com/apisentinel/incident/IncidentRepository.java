package com.apisentinel.incident;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface IncidentRepository extends JpaRepository<Incident, UUID> {
    Optional<Incident> findFirstByMonitor_IdAndStatus(UUID monitorId, IncidentStatus status);
    long countByMonitor_Id(UUID monitorId);
    long countByMonitor_IdAndStatus(UUID monitorId, IncidentStatus status);
    Optional<Incident> findByIdAndMonitor_User_Id(UUID incidentId, UUID userId);
    Page<Incident> findAllByMonitor_User_IdOrderByStartedAtDesc(UUID userId, Pageable pageable);
    Page<Incident> findAllByMonitor_User_IdAndStatusOrderByStartedAtDesc(UUID userId, IncidentStatus status, Pageable pageable);
    Page<Incident> findAllByMonitor_IdAndMonitor_User_IdOrderByStartedAtDesc(UUID monitorId, UUID userId, Pageable pageable);
    Page<Incident> findAllByMonitor_IdAndMonitor_User_IdAndStatusOrderByStartedAtDesc(UUID monitorId, UUID userId, IncidentStatus status, Pageable pageable);
    long countByMonitor_User_Id(UUID userId);
    long countByMonitor_User_IdAndStatus(UUID userId, IncidentStatus status);
}
