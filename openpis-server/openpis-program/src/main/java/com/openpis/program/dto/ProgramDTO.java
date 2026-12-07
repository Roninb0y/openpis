package com.openpis.program.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

public class ProgramDTO {

    // ========== 请求 ==========

    @Data
    public static class BindingRequest {
        private String moduleId;
        private Long playlistId;
    }

    @Data
    public static class CreateRequest {
        @Size(max = 255, message = "栏目名称长度不能超过 255 个字符")
        private String name;
        private Long layoutId;
        private String playType;
        @Valid
        private List<BindingRequest> modulePlaylists;
    }

    @Data
    public static class UpdateRequest {
        @Size(max = 255, message = "栏目名称长度不能超过 255 个字符")
        private String name;
        private Long layoutId;
        private String playType;
        @Valid
        private List<BindingRequest> modulePlaylists;
    }

    // ========== 响应 ==========

    @Data
    public static class ListItem {
        private Long id;
        private String name;
        private Long layoutId;
        private String layoutName;
        private String playType;
        private Integer moduleCount;
        private LocalDateTime createdAt;
    }

    @Data
    public static class ModuleBinding {
        private String moduleId;
        private String moduleName;
        private String moduleType;
        private Long playlistId;
        private String playlistName;
        private String playlistType;
        private Integer itemCount;
    }

    @Data
    public static class Detail {
        private Long id;
        private String name;
        private Long layoutId;
        private String layoutName;
        private String playType;
        private Integer width;
        private Integer height;
        private List<ModuleBinding> modules;
        private LocalDateTime createdAt;
    }
}
