package com.openpis.player.controller;

import com.openpis.common.result.Result;
import com.openpis.player.dto.EmergencyDTO;
import com.openpis.player.service.EmergencyService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/emergency")
@RequiredArgsConstructor
public class EmergencyController {

    private final EmergencyService emergencyService;

    @GetMapping("/active")
    public Result<List<EmergencyDTO.ActiveItem>> active() {
        return Result.success(emergencyService.listActive());
    }

    @PostMapping("/broadcast")
    public Result<EmergencyDTO.ActiveItem> broadcast(@Valid @RequestBody EmergencyDTO.BroadcastRequest request) {
        return Result.success(emergencyService.broadcast(request));
    }

    @PostMapping("/{planId}/stop")
    public Result<Void> stop(@PathVariable Long planId) {
        emergencyService.stop(planId);
        return Result.success();
    }
}
