package com.openpis.player.controller;

import com.openpis.common.result.Result;
import com.openpis.player.dto.PlayerDTO;
import com.openpis.player.entity.Device;
import com.openpis.player.service.DeviceService;
import com.openpis.player.service.PlayerService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class PlayerController {

    private final PlayerService playerService;
    private final DeviceService deviceService;

    /**
     * 播放端获取当前应播计划。
     * @param code 设备编码（可选，用于心跳与分组匹配）
     * @param at   模拟时间（可选，ISO 格式 yyyy-MM-dd'T'HH:mm:ss，便于测试跨时间段切换）
     */
    @GetMapping("/player/current")
    public Result<PlayerDTO.CurrentResponse> current(@RequestParam(required = false) String code,
                                                     @RequestParam(required = false) String at,
                                                     HttpServletRequest request) {
        LocalDateTime now = LocalDateTime.now();
        boolean simulated = false;
        if (at != null && !at.isBlank()) {
            try {
                now = LocalDateTime.parse(at.trim());
                simulated = true;
            } catch (Exception ignored) {
            }
        }
        return Result.success(playerService.resolveCurrent(code, now, extractClientIp(request), simulated));
    }

    /**
     * 播放端批量上报播放日志
     */
    @PostMapping("/player/log")
    public Result<Void> reportLogs(@RequestBody List<PlayerDTO.PlayLogItem> logs) {
        playerService.reportLogs(logs);
        return Result.success();
    }

    /**
     * 设备心跳
     */
    @PostMapping("/device/heartbeat")
    public Result<Long> heartbeat(@RequestBody PlayerDTO.HeartbeatRequest body,
                                  HttpServletRequest request) {
        Device device = deviceService.heartbeat(
                body.getCode(),
                body.getName(),
                body.getLineName(),
                body.getStationName(),
                body.getGroupTag(),
                extractClientIp(request));
        return Result.success(device.getId());
    }

    private String extractClientIp(HttpServletRequest request) {
        if (request == null) {
            return null;
        }
        String forwarded = request.getHeader("X-Forwarded-For");
        if (StringUtils.hasText(forwarded)) {
            int comma = forwarded.indexOf(',');
            return (comma > 0 ? forwarded.substring(0, comma) : forwarded).trim();
        }
        return request.getRemoteAddr();
    }
}
