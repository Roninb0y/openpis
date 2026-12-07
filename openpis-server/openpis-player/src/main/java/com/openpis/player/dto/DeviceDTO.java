package com.openpis.player.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

public class DeviceDTO {

    @Data
    public static class CreateRequest {
        @NotBlank(message = "设备编码不能为空")
        @Size(max = 128, message = "设备编码长度不能超过 128 个字符")
        private String code;

        @NotBlank(message = "设备名称不能为空")
        @Size(max = 255, message = "设备名称长度不能超过 255 个字符")
        private String name;

        @Size(max = 64, message = "线路名称长度不能超过 64 个字符")
        private String lineName;

        @Size(max = 64, message = "站点名称长度不能超过 64 个字符")
        private String stationName;

        @Size(max = 64, message = "分组标签长度不能超过 64 个字符")
        private String groupTag;
    }

    @Data
    public static class UpdateRequest {
        @Size(max = 255, message = "设备名称长度不能超过 255 个字符")
        private String name;

        @Size(max = 64, message = "线路名称长度不能超过 64 个字符")
        private String lineName;

        @Size(max = 64, message = "站点名称长度不能超过 64 个字符")
        private String stationName;

        @Size(max = 64, message = "分组标签长度不能超过 64 个字符")
        private String groupTag;
    }

    @Data
    public static class ListItem {
        private Long id;
        private String code;
        private String name;
        private String lineName;
        private String stationName;
        private String groupTag;
        private String status;
        private boolean wsConnected;
        private LocalDateTime lastHeartbeat;
        private Long currentProgramId;
        private String currentProgramName;
        private String currentPlanName;
        private String lastIp;
        private LocalDateTime updatedAt;
    }

    @Data
    public static class GroupOptions {
        private List<String> lines;
        private List<String> groups;
    }

    @Data
    public static class DashboardSummary {
        private long totalDevices;
        private long onlineDevices;
        private long offlineDevices;
        private long wsConnectedDevices;
        private long activePlans;
        private long activeEmergencyPlans;
        private long todayPlayCount;
        private long totalMaterials;
        private long totalPlaylists;
        private long totalLayouts;
        private long totalPrograms;
    }
}
