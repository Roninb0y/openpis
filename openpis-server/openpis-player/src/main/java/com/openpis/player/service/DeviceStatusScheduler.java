package com.openpis.player.service;

import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 定时巡检设备心跳，超过 90 秒未上报心跳的终端自动置为离线。
 */
@Component
@RequiredArgsConstructor
public class DeviceStatusScheduler {

    private static final int HEARTBEAT_TIMEOUT_SECONDS = 90;

    private final DeviceService deviceService;

    @Scheduled(fixedDelay = 30000)
    public void checkOfflineDevices() {
        deviceService.sweepOfflineDevices(HEARTBEAT_TIMEOUT_SECONDS);
    }
}
