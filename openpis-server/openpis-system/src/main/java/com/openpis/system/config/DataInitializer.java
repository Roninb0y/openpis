package com.openpis.system.config;

import com.openpis.system.entity.User;
import com.openpis.system.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class DataInitializer implements CommandLineRunner {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    public void run(String... args) {
        seedUserIfAbsent("admin", "123456", "admin");
        seedUserIfAbsent("operator", "123456", "operator");
    }

    private void seedUserIfAbsent(String username, String rawPassword, String role) {
        if (!userRepository.existsByUsername(username)) {
            User user = new User();
            user.setUsername(username);
            user.setPassword(passwordEncoder.encode(rawPassword));
            user.setRole(role);
            userRepository.save(user);
            log.info("初始化默认账号完成: username={}, role={}", username, role);
        }
    }
}
