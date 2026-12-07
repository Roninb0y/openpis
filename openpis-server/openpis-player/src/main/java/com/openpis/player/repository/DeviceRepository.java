package com.openpis.player.repository;

import com.openpis.player.entity.Device;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface DeviceRepository extends JpaRepository<Device, Long> {

    Optional<Device> findByCode(String code);

    Optional<Device> findByCodeIgnoreCase(String code);

    boolean existsByCode(String code);

    long countByStatus(String status);

    List<Device> findByLineNameIgnoreCase(String lineName);

    List<Device> findByGroupTagIgnoreCase(String groupTag);

    @Query("SELECT DISTINCT d.lineName FROM Device d WHERE d.lineName IS NOT NULL AND d.lineName <> '' ORDER BY d.lineName")
    List<String> findDistinctLineNames();

    @Query("SELECT DISTINCT d.groupTag FROM Device d WHERE d.groupTag IS NOT NULL AND d.groupTag <> '' ORDER BY d.groupTag")
    List<String> findDistinctGroupTags();

    @Query("SELECT d FROM Device d " +
            "WHERE (:status IS NULL OR :status = '' OR d.status = :status) " +
            "AND (:lineName IS NULL OR :lineName = '' OR LOWER(d.lineName) = LOWER(:lineName)) " +
            "AND (:groupTag IS NULL OR :groupTag = '' OR LOWER(d.groupTag) = LOWER(:groupTag)) " +
            "AND (:keyword IS NULL OR :keyword = '' " +
            "     OR LOWER(d.name) LIKE LOWER(CONCAT('%', :keyword, '%')) " +
            "     OR LOWER(d.code) LIKE LOWER(CONCAT('%', :keyword, '%')) " +
            "     OR LOWER(COALESCE(d.stationName, '')) LIKE LOWER(CONCAT('%', :keyword, '%')))")
    Page<Device> search(@Param("status") String status,
                        @Param("lineName") String lineName,
                        @Param("groupTag") String groupTag,
                        @Param("keyword") String keyword,
                        Pageable pageable);

    @Modifying
    @Query("UPDATE Device d SET d.status = 'offline' WHERE d.status = 'online' AND d.lastHeartbeat < :threshold")
    int markOfflineBefore(@Param("threshold") LocalDateTime threshold);
}
