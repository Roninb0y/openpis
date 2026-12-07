package com.openpis.layout.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

public class LayoutDTO {

    @Data
    public static class ModuleConfig {
        private String id;
        private String name;
        private String type;    // video / image / text / flash
        private Double x;
        private Double y;
        private Double w;
        private Double h;
        /**
         * Lombok 生成的 getZIndex() 会被 Jackson 解析成 "zindex"，
         * 手写 getter/setter 并 @JsonIgnore，统一只暴露 "zIndex"
         */
        @JsonProperty("zIndex")
        private Integer zIndex;

        @JsonIgnore
        public Integer getZIndex() {
            return zIndex;
        }

        @JsonIgnore
        public void setZIndex(Integer zIndex) {
            this.zIndex = zIndex;
        }
    }

    @Data
    public static class CreateRequest {
        @Size(max = 255, message = "布局名称长度不能超过 255 个字符")
        private String name;
        @Size(max = 32, message = "分辨率字符串长度不能超过 32 个字符")
        private String resolution;
        private Integer width;
        private Integer height;
        @Valid
        private List<ModuleConfig> modules;
    }

    @Data
    public static class UpdateRequest {
        @Size(max = 255, message = "布局名称长度不能超过 255 个字符")
        private String name;
        @Size(max = 32, message = "分辨率字符串长度不能超过 32 个字符")
        private String resolution;
        private Integer width;
        private Integer height;
        @Valid
        private List<ModuleConfig> modules;
    }

    @Data
    public static class ListItem {
        private Long id;
        private String name;
        private String resolution;
        private Integer width;
        private Integer height;
        private Integer moduleCount;
        private LocalDateTime createdAt;
    }

    @Data
    public static class Detail {
        private Long id;
        private String name;
        private String resolution;
        private Integer width;
        private Integer height;
        private List<ModuleConfig> modules;
        private LocalDateTime createdAt;
    }
}
