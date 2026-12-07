package com.openpis.player.listener;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.openpis.common.event.PlanChangedEvent;
import com.openpis.player.entity.Device;
import com.openpis.player.repository.DeviceRepository;
import com.openpis.player.ws.PlayerWebSocketHandler;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.util.StringUtils;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 计划变更事件转发器：
 * 使用 AFTER_COMMIT 确保数据库事务完全提交后再通过 WebSocket 通知终端拉取最新计划，
 * 避免终端并发拉取时读到未提交的旧计划数据。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PlanChangeRelay {

    private final PlayerWebSocketHandler playerWebSocketHandler;
    private final DeviceRepository deviceRepository;
    private final ObjectMapper objectMapper;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onPlanChanged(PlanChangedEvent event) {
        String payload = buildPayload(event);
        String scope = event.getTargetScope();
        String target = event.getTargetValue();

        if (PlanChangedEvent.SCOPE_DEVICE.equalsIgnoreCase(scope) && StringUtils.hasText(target)) {
            playerWebSocketHandler.sendToCodes(List.of(target.trim()), payload);
        } else if (PlanChangedEvent.SCOPE_LINE.equalsIgnoreCase(scope) && StringUtils.hasText(target)) {
            List<String> codes = deviceRepository.findByLineNameIgnoreCase(target.trim()).stream()
                    .map(Device::getCode)
                    .collect(Collectors.toList());
            playerWebSocketHandler.sendToCodes(codes, payload);
        } else if (PlanChangedEvent.SCOPE_GROUP.equalsIgnoreCase(scope) && StringUtils.hasText(target)) {
            List<String> codes = deviceRepository.findByGroupTagIgnoreCase(target.trim()).stream()
                    .map(Device::getCode)
                    .collect(Collectors.toList());
            playerWebSocketHandler.sendToCodes(codes, payload);
        } else {
            playerWebSocketHandler.broadcast(payload);
        }
    }

    private String buildPayload(PlanChangedEvent event) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("type", event.getEventType());
        body.put("scope", event.getTargetScope());
        if (StringUtils.hasText(event.getTargetValue())) {
            body.put("target", event.getTargetValue());
        }
        try {
            return objectMapper.writeValueAsString(body);
        } catch (JsonProcessingException e) {
            log.warn("序列化 PlanChangedEvent 失败: {}", e.getMessage());
            return "{\"type\":\"PLAN_CHANGED\"}";
        }
    }
}
