package com.openpis.system.security;

import com.openpis.common.exception.BizException;
import com.openpis.common.util.JwtUtil;
import com.openpis.system.dto.ChangePasswordRequest;
import com.openpis.system.dto.LoginRequest;
import com.openpis.system.dto.LoginResponse;
import com.openpis.system.entity.User;
import com.openpis.system.repository.UserRepository;
import com.openpis.system.service.AuthService;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class JwtAndRbacTest {

    private JwtUtil jwtUtil;
    private PasswordEncoder passwordEncoder;

    @Mock
    private UserRepository userRepository;

    @BeforeEach
    void setUp() {
        jwtUtil = new JwtUtil();
        ReflectionTestUtils.setField(jwtUtil, "secret", "openpis_unit_test_secret_key_at_least_32_bytes!");
        ReflectionTestUtils.setField(jwtUtil, "expiration", 60000L);
        jwtUtil.init();
        passwordEncoder = new BCryptPasswordEncoder();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void jwtUtilShouldGenerateAndValidateToken() {
        String token = jwtUtil.generateToken("admin", "admin");
        assertTrue(jwtUtil.validateToken(token));
        assertEquals("admin", jwtUtil.getUsernameFromToken(token));
        assertEquals("admin", jwtUtil.getRoleFromToken(token));
        assertFalse(jwtUtil.validateToken(token + "tampered"));
    }

    @Test
    void jwtFilterShouldNotThrowWhenRoleClaimIsMissing() throws Exception {
        String tokenWithoutRole = jwtUtil.generateToken("operator", null);
        JwtAuthenticationFilter filter = new JwtAuthenticationFilter(jwtUtil);

        MockHttpServletRequest req = new MockHttpServletRequest();
        req.addHeader("Authorization", "Bearer " + tokenWithoutRole);
        MockHttpServletResponse res = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filter.doFilter(req, res, chain);

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        assertNotNull(auth);
        assertEquals("operator", auth.getName());
        assertTrue(auth.getAuthorities().stream()
                .anyMatch(a -> "ROLE_OPERATOR".equals(a.getAuthority())));
        verify(chain).doFilter(req, res);
    }

    @Test
    void authServiceShouldLoginAndChangePasswordSafely() {
        User user = new User();
        user.setId(1L);
        user.setUsername("admin");
        user.setPassword(passwordEncoder.encode("123456"));
        user.setRole("admin");

        when(userRepository.findByUsername("admin")).thenReturn(Optional.of(user));
        AuthService authService = new AuthService(userRepository, passwordEncoder, jwtUtil);

        LoginRequest loginReq = new LoginRequest();
        loginReq.setUsername("admin");
        loginReq.setPassword("123456");
        LoginResponse loginRes = authService.login(loginReq);
        assertEquals("admin", loginRes.getUsername());
        assertTrue(jwtUtil.validateToken(loginRes.getToken()));

        ChangePasswordRequest wrongOld = new ChangePasswordRequest();
        wrongOld.setOldPassword("wrong");
        wrongOld.setNewPassword("654321");
        assertThrows(BizException.class, () -> authService.changePassword("admin", wrongOld));

        ChangePasswordRequest validChange = new ChangePasswordRequest();
        validChange.setOldPassword("123456");
        validChange.setNewPassword("654321");
        authService.changePassword("admin", validChange);
        assertTrue(passwordEncoder.matches("654321", user.getPassword()));
    }
}
