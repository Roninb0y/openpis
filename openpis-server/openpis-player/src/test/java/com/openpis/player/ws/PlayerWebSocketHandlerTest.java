package com.openpis.player.ws;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.openpis.player.service.DeviceService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import java.net.URI;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PlayerWebSocketHandlerTest {

    @Mock
    private DeviceService deviceService;

    private PlayerWebSocketHandler handler;

    @BeforeEach
    void setUp() {
        handler = new PlayerWebSocketHandler(deviceService, new ObjectMapper());
    }

    @Test
    void closingOldSessionShouldNotEvictNewSessionForSameDevice() throws Exception {
        WebSocketSession oldSession = mockSession("s-old", "ws://localhost/ws/player?code=LINE1-P01");
        WebSocketSession newSession = mockSession("s-new", "ws://localhost/ws/player?code=LINE1-P01");

        handler.afterConnectionEstablished(oldSession);
        handler.afterConnectionEstablished(newSession);
        handler.afterConnectionClosed(oldSession, CloseStatus.NORMAL);

        assertTrue(handler.isConnected("LINE1-P01"));
        assertTrue(handler.getOnlineCodes().contains("LINE1-P01"));

        handler.sendToCodes(List.of("LINE1-P01"), "{\"type\":\"PLAN_CHANGED\"}");
        verify(newSession, times(1)).sendMessage(any(TextMessage.class));
        verify(oldSession, never()).sendMessage(any(TextMessage.class));
    }

    @Test
    void pingShouldReplyPongAndTriggerHeartbeat() throws Exception {
        WebSocketSession session = mockSession("s1", "ws://localhost/ws/player?code=TV-01");
        handler.afterConnectionEstablished(session);

        handler.handleTextMessage(session, new TextMessage("PING"));

        ArgumentCaptor<TextMessage> captor = ArgumentCaptor.forClass(TextMessage.class);
        verify(session, times(1)).sendMessage(captor.capture());
        assertEquals("PONG", captor.getValue().getPayload());
        verify(deviceService, times(2)).heartbeat("TV-01", null, null);
    }

    @Test
    void playingAckShouldUpdateSnapshot() {
        WebSocketSession session = mockSession("s1", "ws://localhost/ws/player?code=TV-02");
        handler.afterConnectionEstablished(session);

        handler.handleTextMessage(session, new TextMessage(
                "{\"type\":\"PLAYING_ACK\",\"programId\":5,\"programName\":\"早高峰栏目\",\"planName\":\"1号线日常计划\"}"));

        verify(deviceService).updatePlayingSnapshot("TV-02", 5L, "早高峰栏目", "1号线日常计划");
    }

    private WebSocketSession mockSession(String id, String uri) {
        WebSocketSession session = mock(WebSocketSession.class);
        lenient().when(session.getId()).thenReturn(id);
        lenient().when(session.getUri()).thenReturn(URI.create(uri));
        lenient().when(session.isOpen()).thenReturn(true);
        return session;
    }
}
