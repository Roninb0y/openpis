package com.openpis.material.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class MaterialUpdateRequest {

    @Size(max = 255, message = "素材标题长度不能超过 255 个字符")
    private String title;

    @Size(max = 2000, message = "描述长度不能超过 2000 个字符")
    private String description;

    @Min(value = 0, message = "播放时长不能小于 0")
    @Max(value = 86400, message = "播放时长不能超过 86400 秒")
    private Integer duration;
}
