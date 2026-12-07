package com.openpis.system.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDateTime;

public class UserDTO {

    @Data
    public static class ListItem {
        private Long id;
        private String username;
        private String role;
        private LocalDateTime createdAt;
        private LocalDateTime updatedAt;
    }

    @Data
    public static class CreateRequest {
        @NotBlank(message = "用户名不能为空")
        @Size(min = 3, max = 32, message = "用户名长度需在 3~32 个字符之间")
        private String username;

        @NotBlank(message = "密码不能为空")
        @Size(min = 6, max = 64, message = "密码长度需在 6~64 位之间")
        private String password;

        @NotBlank(message = "角色不能为空")
        @Pattern(regexp = "admin|operator", message = "角色仅支持 admin 或 operator")
        private String role;
    }

    @Data
    public static class UpdateRoleRequest {
        @NotBlank(message = "角色不能为空")
        @Pattern(regexp = "admin|operator", message = "角色仅支持 admin 或 operator")
        private String role;
    }
}
