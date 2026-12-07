package com.openpis.player.entity;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "device")
@Data
public class Device {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 255)
    private String name;

    @Column(nullable = false, unique = true, length = 128)
    private String code;

    /**
     * 所属线路（如：1号线、2号线）
     */
    @Column(name = "line_name", length = 64)
    private String lineName;

    /**
     * 所属站点（如：人民广场站）
     */
    @Column(name = "station_name", length = 64)
    private String stationName;

    /**
     * 终端屏幕分组标签（如：站台屏、站厅屏、车载屏）
     */
    @Column(name = "group_tag", length = 64)
    private String groupTag;

    /**
     * online / offline
     */
    @Column(length = 32)
    private String status = "offline";

    @Column(name = "last_heartbeat")
    private LocalDateTime lastHeartbeat;

    @Column(name = "current_program_id")
    private Long currentProgramId;

    @Column(name = "current_program_name", length = 255)
    private String currentProgramName;

    @Column(name = "current_plan_name", length = 255)
    private String currentPlanName;

    @Column(name = "last_ip", length = 64)
    private String lastIp;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}
