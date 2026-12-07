package com.openpis.player.ws;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.openpis.player.service.DeviceService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.io.IOException;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 播放端 WebSocket 处理器：
 * - 终端连接后按设备编码登记会话（同编码重连不会因旧会话异步关闭误删新会话）
 * - 收到 "PING" 回复 "PONG"（线程安全写）并刷新心跳
 * - 收到 PLAYING_ACK 回执并记录终端当前在播栏目
 * - 支持全量广播与按设备编码定向推送
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PlayerWebSocketHandler extends TextWebSocketHandler {

    private final DeviceService deviceService;
    private final ObjectMapper objectMapper;

    private final Map<String, WebSocketSession> sessions = new ConcurrentHashMap<>();

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        String code = extractCode(session);
        if (!StringUtils.hasText(code)) {
            log.warn("拒绝未携带设备编码的 WebSocket 连接: sessionId={}", session.getId());
            try {
                session.close(CloseStatus.BAD_DATA);
            } catch (IOException ignored) {
            }
            return;
        }
        sessions.put(code, session);
        try {
            deviceService.heartbeat(code, null, null);
        } catch (Exception e) {
            log.warn("WebSocket 连接心跳更新失败: code={}, err={}", code, e.getMessage());
        }
        log.info("播放终端已连接: {}, 当前在线: {}", code, sessions.size());
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        String code = extractCode(session);
        if (StringUtils.hasText(code)) {
            // 仅当映射仍指向当前关闭的 session 时才移除，防止旧连接误删新会话
            boolean removed = sessions.remove(code, session);
            if (removed) {
                log.info("播放终端已断开: {}, 当前在线: {}", code, sessions.size());
            }
        }
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) {
        String payload = message.getPayload();
        String code = extractCode(session);
        if ("PING".equalsIgnoreCase(payload.trim())) {
            if (StringUtils.hasText(code)) {
                try {
                    deviceService.heartbeat(code, null, null);
                } catch (Exception ignored) {
                }
            }
            sendSafely(session, "PONG");
            return;
        }

        if (StringUtils.hasText(code) && payload.trim().startsWith("{")) {
            try {
                JsonNode node = objectMapper.readTree(payload);
                String type = node.path("type").asText("");
                if ("PLAYING_ACK".equalsIgnoreCase(type)) {
                    Long programId = node.hasNonNull("programId") ? node.get("programId").asLong() : null;
                    String programName = node.hasNonNull("programName") ? node.get("programName").asText() : null;
                    String planName = node.hasNonNull("planName") ? node.get("planName").asText() : null;
                    deviceService.updatePlayingSnapshot(code, programId, programName, planName);
                }
            } catch (Exception e) {
                log.debug("忽略无法解析的终端上行消息: {}", e.getMessage());
            }
        }
    }

    /**
     * 向所有在线终端广播消息
     */
    public void broadcast(String message) {
        int sent = 0;
        for (WebSocketSession session : sessions.values()) {
            if (sendSafely(session, message)) {
                sent++;
            }
        }
        log.info("已向 {} 个在线终端广播: {}", sent, message);
    }

    /**
     * 向指定设备编码集合定向发送消息
     */
    public void sendToCodes(Collection<String> codes, String message) {
        if (codes == null || codes.isEmpty()) {
            return;
        }
        int sent = 0;
        for (String code : codes) {
            if (!StringUtils.hasText(code)) {
                continue;
            }
            WebSocketSession session = sessions.get(code.trim());
            if (session != null && sendSafely(session, message)) {
                sent++;
            }
        }
        log.info("已向目标终端 {} 定向推送（实际送达 {} 个）: {}", codes, sent, message);
    }

    public boolean isConnected(String code) {
        if (!StringUtils.hasText(code)) {
            return false;
        }
        WebSocketSession s = sessions.get(code.trim());
        return s != null && s.isOpen();
    }

    public Set<String> getOnlineCodes() {
        Set<String> result = new HashSet<>();
        sessions.forEach((code, s) -> {
            if (s != null && s.isOpen()) {
                result.add(code);
            }
        });
        return Collections.unmodifiableSet(result);
    }

    private boolean sendSafely(WebSocketSession session, String payload) {
        if (session == null || !session.isOpen()) {
            return false;
        }
        try {
            synchronized (session) {
                if (session.isOpen()) {
                    session.sendMessage(new TextMessage(payload));
                    return true;
                }
            }
        } catch (IOException | IllegalStateException e) {
            log.warn("WebSocket 发送消息失败: sessionId={}, err={}", session.getId(), e.getMessage());
        }
        return false;
    }

    private String extractCode(WebSocketSession session) {
        URI uri = session.getUri();
        if (uri == null || uri.getRawQuery() == null) {
            return null;
        }
        for (String param : uri.getRawQuery().split("&")) {
            String[] pair = param.split("=", 2);
            if (pair.length == 2 && "code".equals(pair[0])) {
                String decoded = URLDecoder.decode(pair[1], StandardCharsets.UTF_8).trim();
                return decoded.isEmpty() ? null : decoded;
            }
        }
        return null;
    }
}
