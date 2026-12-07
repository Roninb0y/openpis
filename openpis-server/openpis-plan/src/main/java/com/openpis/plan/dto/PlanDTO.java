package com.openpis.plan.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public class PlanDTO {

    // ========== schedule 结构 ==========

    @Data
    public static class Schedule {
        @Valid
        private List<ScheduleItem> items;
    }

    @Data
    public static class ScheduleItem {
        private Long programId;
        /**
         * 仅周计划使用：1~7 表示周一~周日
         */
        private Integer dayOfWeek;
        private String startTime;
        private String endTime;
        /**
         * 是否允许跨零点（如 22:00 ~ 02:00）
         */
        private Boolean crossMidnight;
    }

    // ========== 请求 ==========

    @Data
    public static class CreateRequest {
        @Size(max = 255, message = "计划名称长度不能超过 255 个字符")
        private String name;
        private String planType;
        private String targetScope;
        @Size(max = 128, message = "投放目标值长度不能超过 128 个字符")
        private String targetValue;
        private LocalDate startDate;
        private LocalDate endDate;
        @Valid
        private Schedule schedule;
    }

    @Data
    public static class UpdateRequest {
        @Size(max = 255, message = "计划名称长度不能超过 255 个字符")
        private String name;
        private String planType;
        private String targetScope;
        @Size(max = 128, message = "投放目标值长度不能超过 128 个字符")
        private String targetValue;
        private LocalDate startDate;
        private LocalDate endDate;
        @Valid
        private Schedule schedule;
    }

    // ========== 响应 ==========

    @Data
    public static class ListItem {
        private Long id;
        private String name;
        private String planType;
        private String targetScope;
        private String targetValue;
        private LocalDate startDate;
        private LocalDate endDate;
        private Integer status;
        private Integer itemCount;
        private LocalDateTime createdAt;
        private LocalDateTime updatedAt;
    }

    @Data
    public static class ScheduleItemDetail {
        private Long programId;
        private String programName;
        private String playType;
        private Integer dayOfWeek;
        private String startTime;
        private String endTime;
        private Boolean crossMidnight;
    }

    @Data
    public static class Detail {
        private Long id;
        private String name;
        private String planType;
        private String targetScope;
        private String targetValue;
        private LocalDate startDate;
        private LocalDate endDate;
        private Integer status;
        private List<ScheduleItemDetail> items;
        private LocalDateTime createdAt;
        private LocalDateTime updatedAt;
    }
}
