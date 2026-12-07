package com.openpis.system.controller;

import com.openpis.common.result.Result;
import com.openpis.system.dto.ChangePasswordRequest;
import com.openpis.system.dto.LoginRequest;
import com.openpis.system.dto.LoginResponse;
import com.openpis.system.dto.UserDTO;
import com.openpis.system.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/login")
    public Result<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        return Result.success(authService.login(request));
    }

    @GetMapping("/me")
    public Result<UserDTO.ListItem> me(Authentication authentication) {
        return Result.success(authService.currentUser(authentication.getName()));
    }

    @PutMapping("/password")
    public Result<Void> changePassword(Authentication authentication,
                                       @Valid @RequestBody ChangePasswordRequest request) {
        authService.changePassword(authentication.getName(), request);
        return Result.success();
    }
}
