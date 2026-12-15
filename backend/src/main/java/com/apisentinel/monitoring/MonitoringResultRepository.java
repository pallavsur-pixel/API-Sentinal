package com.apisentinel.monitoring;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MonitoringResultRepository extends JpaRepository<MonitoringResult, UUID> {
    Optional<MonitoringResult> findFirstByMonitorIdOrderByCheckedAtDesc(UUID monitorId);
    Page<MonitoringResult> findAllByMonitorIdOrderByCheckedAtDesc(UUID monitorId, Pageable pageable);
    Page<MonitoringResult> findAllByMonitorIdAndStatusOrderByCheckedAtDesc(UUID monitorId, CheckStatus status, Pageable pageable);

    @Query(value = """
            SELECT COUNT(*) FROM (
              SELECT mr.check_status,
                     ROW_NUMBER() OVER (PARTITION BY mr.monitor_id ORDER BY mr.checked_at DESC, mr.created_at DESC) AS rn
              FROM monitoring_results mr
              JOIN monitors m ON m.id = mr.monitor_id
              WHERE m.user_id = :userId AND m.enabled = TRUE
            ) current_results
            WHERE current_results.rn = 1 AND current_results.check_status = :status
            """, nativeQuery = true)
    long countCurrentStatusForUser(@Param("userId") UUID userId, @Param("status") String status);
}
