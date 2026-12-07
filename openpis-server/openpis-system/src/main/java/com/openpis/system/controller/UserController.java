package com.openpis.system.controller;

import com.openpis.common.result.Result;
import com.openpis.system.dto.UserDTO;
import com.openpis.system.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/users")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    @GetMapping
    public Result<List<UserDTO.ListItem>> list() {
        return Result.success(userService.list());
    }

    @PostMapping
    public Result<UserDTO.ListItem> create(@Valid @RequestBody UserDTO.CreateRequest request) {
        return Result.success(userService.create(request));
    }

    @PutMapping("/{id}/role")
    public Result<UserDTO.ListItem> updateRole(@PathVariable Long id,
                                               Authentication authentication,
                                               @Valid @RequestBody UserDTO.UpdateRoleRequest request) {
        return Result.success(userService.updateRole(id, authentication.getName(), request));
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id, Authentication authentication) {
        userService.delete(id, authentication.getName());
        return Result.success();
    }
}
