package com.openpis.playlist.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

public class PlaylistDTO {

    // ========== 请求 ==========

    @Data
    public static class CreateRequest {
        @Size(max = 255, message = "播表名称长度不能超过 255 个字符")
        private String name;
        private String type;
        @Valid
        private List<ItemRequest> items;
    }

    @Data
    public static class UpdateRequest {
        @Size(max = 255, message = "播表名称长度不能超过 255 个字符")
        private String name;
        private String type;
        @Valid
        private List<ItemRequest> items;
    }

    @Data
    public static class ItemRequest {
        private Long materialId;
        private Integer sortOrder;
        @Min(value = 0, message = "播放时长不能小于 0")
        @Max(value = 86400, message = "播放时长不能超过 86400 秒")
        private Integer duration;
    }

    // ========== 响应 ==========

    @Data
    public static class ListResponse {
        private Long id;
        private String name;
        private String type;
        private Integer itemCount;
        private LocalDateTime createdAt;
    }

    @Data
    public static class DetailResponse {
        private Long id;
        private String name;
        private String type;
        private List<ItemDetail> items;
        private LocalDateTime createdAt;
    }

    @Data
    public static class ItemDetail {
        private Long id;
        private Long materialId;
        private String materialTitle;
        private String materialType;
        private String materialFilePath;
        private String materialThumbnail;
        private Integer materialDuration;
        private Integer sortOrder;
        private Integer duration;
    }
}
