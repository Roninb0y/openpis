package com.openpis.player.service;

import com.openpis.common.exception.BizException;
import com.openpis.common.util.PageUtils;
import com.openpis.layout.repository.LayoutRepository;
import com.openpis.material.repository.MaterialRepository;
import com.openpis.plan.entity.Plan;
import com.openpis.plan.repository.PlanRepository;
import com.openpis.player.dto.DeviceDTO;
import com.openpis.player.entity.Device;
import com.openpis.player.repository.DeviceRepository;
import com.openpis.player.repository.PlayLogRepository;
import com.openpis.playlist.repository.PlaylistRepository;
import com.openpis.program.entity.Program;
import com.openpis.program.repository.ProgramRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class DeviceService {

    private final DeviceRepository deviceRepository;
    private final PlanRepository planRepository;
    private final ProgramRepository programRepository;
    private final PlayLogRepository playLogRepository;
    private final MaterialRepository materialRepository;
    private final PlaylistRepository playlistRepository;
    private final LayoutRepository layoutRepository;
    private final ScheduleArbitrator scheduleArbitrator;

    @Transactional
    public Device heartbeat(String code, String name, String lastIp) {
        return heartbeat(code, name, null, null, null, lastIp);
    }

    @Transactional
    public Device heartbeat(String code, String name, String lineName, String stationName, String groupTag, String lastIp) {
        if (!StringUtils.hasText(code)) {
            throw new BizException("设备编码不能为空");
        }
        String cleanCode = code.trim();
        Optional<Device> existing = deviceRepository.findByCode(cleanCode);
        if (existing.isPresent()) {
            return updateHeartbeatFields(existing.get(), name, lineName, stationName, groupTag, lastIp);
        }

        Device device = new Device();
        device.setCode(cleanCode);
        device.setName(StringUtils.hasText(name) ? name.trim() : "终端-" + cleanCode);
        applyOptionalMeta(device, lineName, stationName, groupTag);
        device.setStatus("online");
        device.setLastHeartbeat(LocalDateTime.now());
        if (StringUtils.hasText(lastIp)) {
            device.setLastIp(lastIp);
        }
        try {
            return deviceRepository.save(device);
        } catch (DataIntegrityViolationException ex) {
            // 并发首次心跳注册同一 code 时退回查询并更新
            Device raced = deviceRepository.findByCode(cleanCode)
                    .orElseThrow(() -> ex);
            return updateHeartbeatFields(raced, name, lineName, stationName, groupTag, lastIp);
        }
    }

    @Transactional
    public void updatePlayingSnapshot(String code, Long programId, String programName, String planName) {
        if (!StringUtils.hasText(code)) {
            return;
        }
        deviceRepository.findByCode(code.trim()).ifPresent(device -> {
            device.setCurrentProgramId(programId);
            device.setCurrentProgramName(programName);
            device.setCurrentPlanName(planName);
            deviceRepository.save(device);
        });
    }

    @Transactional
    public int sweepOfflineDevices(int timeoutSeconds) {
        LocalDateTime threshold = LocalDateTime.now().minusSeconds(timeoutSeconds);
        int count = deviceRepository.markOfflineBefore(threshold);
        if (count > 0) {
            log.info("设备心跳超时巡检：已将 {} 台终端置为离线", count);
        }
        return count;
    }

    public Page<DeviceDTO.ListItem> list(int page, int size, String status, String lineName,
                                         String groupTag, String keyword, Set<String> wsOnlineCodes) {
        Pageable pageable = PageUtils.of(page, size, Sort.by(Sort.Direction.DESC, "lastHeartbeat", "id"));
        Page<Device> devices = deviceRepository.search(status, lineName, groupTag, keyword, pageable);
        return devices.map(d -> toListItem(d, wsOnlineCodes != null && wsOnlineCodes.contains(d.getCode())));
    }

    public DeviceDTO.GroupOptions getGroupOptions() {
        DeviceDTO.GroupOptions options = new DeviceDTO.GroupOptions();
        options.setLines(deviceRepository.findDistinctLineNames());
        options.setGroups(deviceRepository.findDistinctGroupTags());
        return options;
    }

    public DeviceDTO.DashboardSummary getSummary(long wsConnectedCount) {
        DeviceDTO.DashboardSummary summary = new DeviceDTO.DashboardSummary();
        long total = deviceRepository.count();
        long online = deviceRepository.countByStatus("online");
        summary.setTotalDevices(total);
        summary.setOnlineDevices(online);
        summary.setOfflineDevices(Math.max(0, total - online));
        summary.setWsConnectedDevices(wsConnectedCount);

        summary.setActivePlans(planRepository.countByStatus(1));
        summary.setActiveEmergencyPlans(countActiveEmergencyPlans());
        summary.setTodayPlayCount(playLogRepository.countByStartedAtGreaterThanEqual(LocalDate.now().atStartOfDay()));

        summary.setTotalMaterials(materialRepository.count());
        summary.setTotalPlaylists(playlistRepository.count());
        summary.setTotalLayouts(layoutRepository.count());
        summary.setTotalPrograms(programRepository.count());
        return summary;
    }

    @Transactional
    public DeviceDTO.ListItem create(DeviceDTO.CreateRequest request, Set<String> wsOnlineCodes) {
        String cleanCode = request.getCode().trim();
        if (deviceRepository.existsByCode(cleanCode)) {
            throw new BizException(400, "设备编码已存在: " + cleanCode);
        }
        Device device = new Device();
        device.setCode(cleanCode);
        device.setName(request.getName().trim());
        applyOptionalMeta(device, request.getLineName(), request.getStationName(), request.getGroupTag());
        device.setStatus("offline");
        Device saved = deviceRepository.save(device);
        return toListItem(saved, wsOnlineCodes != null && wsOnlineCodes.contains(saved.getCode()));
    }

    @Transactional
    public DeviceDTO.ListItem update(Long id, DeviceDTO.UpdateRequest request, Set<String> wsOnlineCodes) {
        Device device = deviceRepository.findById(id)
                .orElseThrow(() -> new BizException(404, "设备不存在"));
        if (StringUtils.hasText(request.getName())) {
            device.setName(request.getName().trim());
        }
        if (request.getLineName() != null) {
            device.setLineName(trimOrNull(request.getLineName()));
        }
        if (request.getStationName() != null) {
            device.setStationName(trimOrNull(request.getStationName()));
        }
        if (request.getGroupTag() != null) {
            device.setGroupTag(trimOrNull(request.getGroupTag()));
        }
        Device saved = deviceRepository.save(device);
        return toListItem(saved, wsOnlineCodes != null && wsOnlineCodes.contains(saved.getCode()));
    }

    @Transactional
    public void delete(Long id) {
        if (!deviceRepository.existsById(id)) {
            throw new BizException(404, "设备不存在");
        }
        deviceRepository.deleteById(id);
    }

    public Optional<Device> findByCode(String code) {
        return StringUtils.hasText(code) ? deviceRepository.findByCode(code.trim()) : Optional.empty();
    }

    private long countActiveEmergencyPlans() {
        LocalDate today = LocalDate.now();
        List<Plan> activePlans = planRepository.findByStatusAndStartDateLessThanEqualAndEndDateGreaterThanEqual(
                1, today, today.minusDays(1));
        if (activePlans.isEmpty()) {
            return 0;
        }
        Set<Long> programIds = scheduleArbitrator.extractProgramIds(activePlans);
        if (programIds.isEmpty()) {
            return 0;
        }
        Map<Long, Program> programMap = programRepository.findAllById(programIds).stream()
                .collect(Collectors.toMap(Program::getId, Function.identity()));

        long count = 0;
        for (Plan plan : activePlans) {
            var schedule = scheduleArbitrator.parseSchedule(plan.getSchedule());
            if (schedule.getItems() == null) {
                continue;
            }
            boolean hasEmergency = schedule.getItems().stream()
                    .map(item -> programMap.get(item.getProgramId()))
                    .filter(Objects::nonNull)
                    .anyMatch(p -> "emergency".equalsIgnoreCase(p.getPlayType()));
            if (hasEmergency) {
                count++;
            }
        }
        return count;
    }

    private Device updateHeartbeatFields(Device device, String name, String lineName,
                                         String stationName, String groupTag, String lastIp) {
        device.setStatus("online");
        device.setLastHeartbeat(LocalDateTime.now());
        if (StringUtils.hasText(name)) {
            device.setName(name.trim());
        }
        applyOptionalMeta(device, lineName, stationName, groupTag);
        if (StringUtils.hasText(lastIp)) {
            device.setLastIp(lastIp);
        }
        return deviceRepository.save(device);
    }

    private void applyOptionalMeta(Device device, String lineName, String stationName, String groupTag) {
        if (StringUtils.hasText(lineName)) {
            device.setLineName(lineName.trim());
        }
        if (StringUtils.hasText(stationName)) {
            device.setStationName(stationName.trim());
        }
        if (StringUtils.hasText(groupTag)) {
            device.setGroupTag(groupTag.trim());
        }
    }

    private String trimOrNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private DeviceDTO.ListItem toListItem(Device d, boolean wsConnected) {
        DeviceDTO.ListItem dto = new DeviceDTO.ListItem();
        dto.setId(d.getId());
        dto.setCode(d.getCode());
        dto.setName(d.getName());
        dto.setLineName(d.getLineName());
        dto.setStationName(d.getStationName());
        dto.setGroupTag(d.getGroupTag());
        dto.setStatus(d.getStatus());
        dto.setWsConnected(wsConnected);
        dto.setLastHeartbeat(d.getLastHeartbeat());
        dto.setCurrentProgramId(d.getCurrentProgramId());
        dto.setCurrentProgramName(d.getCurrentProgramName());
        dto.setCurrentPlanName(d.getCurrentPlanName());
        dto.setLastIp(d.getLastIp());
        dto.setUpdatedAt(d.getUpdatedAt());
        return dto;
    }
}
