package com.openpis.player.controller;

import com.openpis.common.event.PlanChangedEvent;
import com.openpis.common.result.Result;
import com.openpis.player.dto.DeviceDTO;
import com.openpis.player.service.DeviceService;
import com.openpis.player.ws.PlayerWebSocketHandler;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/devices")
@RequiredArgsConstructor
public class DeviceController {

    private final DeviceService deviceService;
    private final PlayerWebSocketHandler playerWebSocketHandler;
    private final ApplicationEventPublisher eventPublisher;

    @GetMapping
    public Result<Page<DeviceDTO.ListItem>> list(@RequestParam(defaultValue = "1") int page,
                                                 @RequestParam(defaultValue = "10") int size,
                                                 @RequestParam(required = false) String status,
                                                 @RequestParam(required = false) String lineName,
                                                 @RequestParam(required = false) String groupTag,
                                                 @RequestParam(required = false) String keyword) {
        return Result.success(deviceService.list(
                page, size, status, lineName, groupTag, keyword, playerWebSocketHandler.getOnlineCodes()));
    }

    @GetMapping("/summary")
    public Result<DeviceDTO.DashboardSummary> summary() {
        return Result.success(deviceService.getSummary(playerWebSocketHandler.getOnlineCodes().size()));
    }

    @GetMapping("/groups")
    public Result<DeviceDTO.GroupOptions> groups() {
        return Result.success(deviceService.getGroupOptions());
    }

    @PostMapping
    public Result<DeviceDTO.ListItem> create(@Valid @RequestBody DeviceDTO.CreateRequest request) {
        return Result.success(deviceService.create(request, playerWebSocketHandler.getOnlineCodes()));
    }

    @PutMapping("/{id}")
    public Result<DeviceDTO.ListItem> update(@PathVariable Long id,
                                             @Valid @RequestBody DeviceDTO.UpdateRequest request) {
        return Result.success(deviceService.update(id, request, playerWebSocketHandler.getOnlineCodes()));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<Void> delete(@PathVariable Long id) {
        deviceService.delete(id);
        return Result.success();
    }

    /**
     * 远程刷新指定终端或全线终端（code=ALL 时需要 ADMIN 权限）
     */
    @PostMapping("/{code}/reload")
    public Result<Void> reload(@PathVariable String code, Authentication authentication) {
        if ("ALL".equalsIgnoreCase(code)) {
            boolean isAdmin = authentication != null && authentication.getAuthorities().stream()
                    .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
            if (!isAdmin) {
                throw new AccessDeniedException("全线终端重载需要管理员权限");
            }
            eventPublisher.publishEvent(PlanChangedEvent.forceReload(PlanChangedEvent.SCOPE_ALL, null));
        } else {
            eventPublisher.publishEvent(PlanChangedEvent.forceReload(PlanChangedEvent.SCOPE_DEVICE, code));
        }
        return Result.success();
    }
}
