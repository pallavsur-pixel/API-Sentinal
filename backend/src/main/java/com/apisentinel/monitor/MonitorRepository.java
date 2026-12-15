package com.apisentinel.monitor;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;

public interface MonitorRepository extends JpaRepository<Monitor, UUID> {
    List<Monitor> findAllByUserIdOrderByCreatedAtDesc(UUID userId);
    Optional<Monitor> findByIdAndUserId(UUID id, UUID userId);
    boolean existsByIdAndUserEmail(UUID id, String email);
    boolean existsByIdAndUserId(UUID id, UUID userId);
    long countByUserId(UUID userId);
    long countByUserIdAndEnabledTrue(UUID userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select m from Monitor m where m.id = :id")
    java.util.Optional<Monitor> findByIdForUpdate(@Param("id") UUID id);

    @Query("select distinct m from Monitor m left join fetch m.expectedStatusCodes where m.enabled = true")
    List<Monitor> findAllEnabledWithExpectedStatusCodes();
}
