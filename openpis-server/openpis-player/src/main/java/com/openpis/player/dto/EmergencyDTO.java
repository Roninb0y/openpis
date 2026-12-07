package com.openpis.player.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

public class EmergencyDTO {

    @Data
    public static class BroadcastRequest {
        /**
         * NOTICE：快速文本紧急通告；PROGRAM：指定已有栏目立即插播
         */
        private String mode = "NOTICE";

        @Size(max = 120, message = "插播标题长度不能超过 120 个字符")
        private String title;

        @Size(max = 2000, message = "通告文本长度不能超过 2000 个字符")
        private String noticeText;

        private Long programId;

        @Min(value = 1, message = "持续分钟数最少为 1 分钟")
        @Max(value = 1440, message = "持续分钟数最多为 1440 分钟")
        private Integer durationMinutes = 30;

        /**
         * ALL / LINE / GROUP / DEVICE
         */
        private String targetScope = "ALL";

        @Size(max = 128, message = "投放目标值长度不能超过 128 个字符")
        private String targetValue;
    }

    @Data
    public static class ActiveItem {
        private Long planId;
        private String planName;
        private Long programId;
        private String programName;
        private String targetScope;
        private String targetValue;
        private LocalDate startDate;
        private LocalDate endDate;
        private String startTime;
        private String endTime;
        private Boolean crossMidnight;
        private LocalDateTime updatedAt;
    }
}
