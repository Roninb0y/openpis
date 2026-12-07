package com.openpis.system.service;

import com.openpis.common.exception.BizException;
import com.openpis.system.dto.UserDTO;
import com.openpis.system.entity.User;
import com.openpis.system.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public List<UserDTO.ListItem> list() {
        return userRepository.findAll(Sort.by(Sort.Direction.ASC, "id")).stream()
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    @Transactional
    public UserDTO.ListItem create(UserDTO.CreateRequest request) {
        if (userRepository.existsByUsername(request.getUsername())) {
            throw new BizException(400, "用户名已存在");
        }
        User user = new User();
        user.setUsername(request.getUsername().trim());
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setRole(request.getRole());
        return toDto(userRepository.save(user));
    }

    @Transactional
    public UserDTO.ListItem updateRole(Long id, String currentUsername, UserDTO.UpdateRoleRequest request) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new BizException(404, "用户不存在"));
        if ("admin".equals(user.getRole()) && !"admin".equals(request.getRole())) {
            if (user.getUsername().equals(currentUsername)) {
                throw new BizException(400, "不能降级当前登录的管理员账号");
            }
            if (userRepository.countByRole("admin") <= 1) {
                throw new BizException(400, "系统至少需要保留一名管理员");
            }
        }
        user.setRole(request.getRole());
        return toDto(userRepository.save(user));
    }

    @Transactional
    public void delete(Long id, String currentUsername) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new BizException(404, "用户不存在"));
        if (user.getUsername().equals(currentUsername)) {
            throw new BizException(400, "不能删除当前登录用户");
        }
        if ("admin".equals(user.getRole()) && userRepository.countByRole("admin") <= 1) {
            throw new BizException(400, "系统至少需要保留一名管理员");
        }
        userRepository.delete(user);
    }

    private UserDTO.ListItem toDto(User user) {
        UserDTO.ListItem dto = new UserDTO.ListItem();
        dto.setId(user.getId());
        dto.setUsername(user.getUsername());
        dto.setRole(user.getRole());
        dto.setCreatedAt(user.getCreatedAt());
        dto.setUpdatedAt(user.getUpdatedAt());
        return dto;
    }
}
