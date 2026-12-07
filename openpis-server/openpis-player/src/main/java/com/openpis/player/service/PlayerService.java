package com.openpis.player.service;

import com.openpis.common.config.FileStorageConfig;
import com.openpis.layout.dto.LayoutDTO;
import com.openpis.layout.entity.Layout;
import com.openpis.layout.repository.LayoutRepository;
import com.openpis.layout.service.LayoutService;
import com.openpis.material.entity.Material;
import com.openpis.material.repository.MaterialRepository;
import com.openpis.plan.entity.Plan;
import com.openpis.plan.repository.PlanRepository;
import com.openpis.player.dto.PlayerDTO;
import com.openpis.player.entity.Device;
import com.openpis.player.entity.PlayLog;
import com.openpis.player.repository.PlayLogRepository;
import com.openpis.playlist.entity.Playlist;
import com.openpis.playlist.entity.PlaylistItem;
import com.openpis.playlist.repository.PlaylistItemRepository;
import com.openpis.playlist.repository.PlaylistRepository;
import com.openpis.program.dto.ProgramDTO;
import com.openpis.program.entity.Program;
import com.openpis.program.repository.ProgramRepository;
import com.openpis.program.service.ProgramService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 播放端核心服务：
 * 1. 设备心跳与在线状态委托给 DeviceService（避免同类内部自调用绕过事务代理）
 * 2. 播放日志批量上报（按设备编码去重更新心跳）
 * 3. 当前应播计划解析（通过 ScheduleArbitrator 仲裁，并批量加载布局/播表/素材消除 N+1 查询）
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PlayerService {

    private final DeviceService deviceService;
    private final ScheduleArbitrator scheduleArbitrator;
    private final PlayLogRepository playLogRepository;
    private final PlanRepository planRepository;
    private final ProgramRepository programRepository;
    private final ProgramService programService;
    private final LayoutRepository layoutRepository;
    private final LayoutService layoutService;
    private final PlaylistRepository playlistRepository;
    private final PlaylistItemRepository playlistItemRepository;
    private final MaterialRepository materialRepository;
    private final FileStorageConfig fileStorageConfig;

    private static final DateTimeFormatter DATETIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    public Device heartbeat(String code, String name) {
        return deviceService.heartbeat(code, name, null);
    }

    @Transactional
    public void reportLogs(List<PlayerDTO.PlayLogItem> logs) {
        if (logs == null || logs.isEmpty()) {
            return;
        }
        // 对同一批次中的 deviceCode 去重，避免每条日志重复触发一次心跳 SQL
        Set<String> uniqueCodes = logs.stream()
                .map(PlayerDTO.PlayLogItem::getDeviceCode)
                .filter(StringUtils::hasText)
                .map(String::trim)
                .collect(Collectors.toSet());
        Map<String, Device> deviceMap = new HashMap<>();
        for (String code : uniqueCodes) {
            try {
                deviceMap.put(code, deviceService.heartbeat(code, null, null));
            } catch (Exception e) {
                log.warn("日志上报刷新设备心跳失败: code={}, err={}", code, e.getMessage());
            }
        }

        List<PlayLog> entities = new ArrayList<>();
        for (PlayerDTO.PlayLogItem item : logs) {
            if (item.getMaterialId() == null) {
                continue;
            }
            Device device = StringUtils.hasText(item.getDeviceCode())
                    ? deviceMap.get(item.getDeviceCode().trim()) : null;

            PlayLog logEntity = new PlayLog();
            logEntity.setDeviceId(device != null ? device.getId() : null);
            logEntity.setProgramId(item.getProgramId());
            logEntity.setMaterialId(item.getMaterialId());
            logEntity.setStartedAt(parseDateTime(item.getStartedAt()));
            logEntity.setEndedAt(parseDateTime(item.getEndedAt()));
            entities.add(logEntity);
        }
        if (!entities.isEmpty()) {
            playLogRepository.saveAll(entities);
        }
    }

    public PlayerDTO.CurrentResponse resolveCurrent(String code, LocalDateTime now) {
        return resolveCurrent(code, now, null, false);
    }

    public PlayerDTO.CurrentResponse resolveCurrent(String code, LocalDateTime now, String clientIp, boolean simulated) {
        Device device = null;
        if (StringUtils.hasText(code)) {
            if (!simulated) {
                try {
                    device = deviceService.heartbeat(code, null, clientIp);
                } catch (Exception e) {
                    log.warn("播放端心跳更新失败: code={}, err={}", code, e.getMessage());
                    device = deviceService.findByCode(code).orElse(null);
                }
            } else {
                device = deviceService.findByCode(code).orElse(null);
            }
        }

        LocalDate today = now.toLocalDate();
        // 向前多取一天以便支持跨零点时段（昨日 22:00 ~ 今日 02:00）
        List<Plan> plans = planRepository.findByStatusAndStartDateLessThanEqualAndEndDateGreaterThanEqual(
                1, today, today.minusDays(1));
        if (plans.isEmpty()) {
            clearSnapshotIfReal(code, simulated);
            return null;
        }

        Set<Long> programIds = scheduleArbitrator.extractProgramIds(plans);
        if (programIds.isEmpty()) {
            clearSnapshotIfReal(code, simulated);
            return null;
        }
        Map<Long, Program> programMap = programRepository.findAllById(programIds).stream()
                .collect(Collectors.toMap(Program::getId, Function.identity()));

        Optional<ScheduleArbitrator.ResolvedPlan> resolvedOpt =
                scheduleArbitrator.arbitrate(plans, programMap, device, now);
        if (resolvedOpt.isEmpty()) {
            clearSnapshotIfReal(code, simulated);
            return null;
        }

        ScheduleArbitrator.ResolvedPlan resolved = resolvedOpt.get();
        PlayerDTO.CurrentResponse response = buildResponse(resolved.plan(), resolved.program(), now);
        if (response == null) {
            clearSnapshotIfReal(code, simulated);
            return null;
        }

        if (!simulated && StringUtils.hasText(code)) {
            try {
                deviceService.updatePlayingSnapshot(code, response.getProgramId(),
                        response.getProgramName(), response.getPlanName());
            } catch (Exception e) {
                log.debug("更新终端在播快照失败: {}", e.getMessage());
            }
        }
        return response;
    }

    private void clearSnapshotIfReal(String code, boolean simulated) {
        if (!simulated && StringUtils.hasText(code)) {
            try {
                deviceService.updatePlayingSnapshot(code, null, null, null);
            } catch (Exception ignored) {
            }
        }
    }

    private PlayerDTO.CurrentResponse buildResponse(Plan plan, Program program, LocalDateTime now) {
        Layout layout = program.getLayoutId() != null
                ? layoutRepository.findById(program.getLayoutId()).orElse(null)
                : null;
        if (layout == null) {
            log.warn("栏目 {}({}) 引用的布局 {} 不存在，跳过本次下发",
                    program.getName(), program.getId(), program.getLayoutId());
            return null;
        }

        PlayerDTO.CurrentResponse response = new PlayerDTO.CurrentResponse();
        response.setPlanId(plan.getId());
        response.setPlanName(plan.getName());
        response.setTargetScope(StringUtils.hasText(plan.getTargetScope()) ? plan.getTargetScope() : "ALL");
        response.setTargetValue(plan.getTargetValue());
        response.setProgramId(program.getId());
        response.setProgramName(program.getName());
        response.setPlayType(program.getPlayType());
        response.setLayoutWidth(layout.getWidth());
        response.setLayoutHeight(layout.getHeight());
        response.setServerTime(now);
        response.setVersion(plan.getId() + ":" + (plan.getUpdatedAt() != null ? plan.getUpdatedAt() : ""));

        List<LayoutDTO.ModuleConfig> layoutModules = new ArrayList<>(layoutService.parseModules(layout.getModules()));
        layoutModules.sort(Comparator.comparingInt(m -> m.getZIndex() == null ? 0 : m.getZIndex()));

        // 解析模块->播表绑定并批量查询 Playlist / PlaylistItem / Material
        Map<String, Long> bindings = new HashMap<>();
        for (ProgramDTO.BindingRequest b : programService.parseBindings(program.getModulePlaylists())) {
            if (StringUtils.hasText(b.getModuleId()) && b.getPlaylistId() != null) {
                bindings.put(b.getModuleId(), b.getPlaylistId());
            }
        }

        Set<Long> playlistIds = new HashSet<>(bindings.values());
        Map<Long, Playlist> playlistMap = playlistIds.isEmpty()
                ? Collections.emptyMap()
                : playlistRepository.findAllById(playlistIds).stream()
                        .collect(Collectors.toMap(Playlist::getId, Function.identity()));

        List<PlaylistItem> allItems = playlistIds.isEmpty()
                ? Collections.emptyList()
                : playlistItemRepository.findByPlaylistIdInOrderBySortOrderAsc(playlistIds);
        Map<Long, List<PlaylistItem>> itemsByPlaylist = allItems.stream()
                .collect(Collectors.groupingBy(PlaylistItem::getPlaylistId, LinkedHashMap::new, Collectors.toList()));

        Set<Long> materialIds = allItems.stream()
                .map(PlaylistItem::getMaterialId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, Material> materialMap = materialIds.isEmpty()
                ? Collections.emptyMap()
                : materialRepository.findAllById(materialIds).stream()
                        .collect(Collectors.toMap(Material::getId, Function.identity()));

        List<PlayerDTO.ModuleVO> modules = new ArrayList<>();
        for (LayoutDTO.ModuleConfig module : layoutModules) {
            PlayerDTO.ModuleVO moduleVO = new PlayerDTO.ModuleVO();
            moduleVO.setModuleId(module.getId());
            moduleVO.setName(module.getName());
            moduleVO.setType(module.getType());
            moduleVO.setX(module.getX());
            moduleVO.setY(module.getY());
            moduleVO.setW(module.getW());
            moduleVO.setH(module.getH());
            moduleVO.setZIndex(module.getZIndex());

            Long playlistId = bindings.get(module.getId());
            if (playlistId != null) {
                Playlist playlist = playlistMap.get(playlistId);
                if (playlist != null) {
                    moduleVO.setPlaylist(buildPlaylistVO(playlist,
                            itemsByPlaylist.getOrDefault(playlistId, Collections.emptyList()), materialMap));
                }
            }
            modules.add(moduleVO);
        }
        response.setModules(modules);
        return response;
    }

    private PlayerDTO.PlaylistVO buildPlaylistVO(Playlist playlist,
                                                 List<PlaylistItem> playlistItems,
                                                 Map<Long, Material> materialMap) {
        PlayerDTO.PlaylistVO playlistVO = new PlayerDTO.PlaylistVO();
        playlistVO.setId(playlist.getId());
        playlistVO.setName(playlist.getName());
        playlistVO.setType(playlist.getType());

        List<PlayerDTO.PlaylistItemVO> items = new ArrayList<>();
        for (PlaylistItem item : playlistItems) {
            Material material = materialMap.get(item.getMaterialId());
            if (material == null || !StringUtils.hasText(material.getFilePath())) {
                continue;
            }
            PlayerDTO.PlaylistItemVO vo = new PlayerDTO.PlaylistItemVO();
            vo.setMaterialId(material.getId());
            vo.setTitle(material.getTitle());
            vo.setMaterialType(material.getType());
            vo.setUrl(fileStorageConfig.fileUrl(material.getFilePath()));
            vo.setDuration(effectiveDuration(item.getDuration(), material.getDuration(), material.getType()));
            items.add(vo);
        }
        playlistVO.setItems(items);
        return playlistVO;
    }

    private Integer effectiveDuration(Integer itemDuration, Integer materialDuration, String materialType) {
        if (itemDuration != null && itemDuration > 0) {
            return itemDuration;
        }
        if (materialDuration != null && materialDuration > 0) {
            return materialDuration;
        }
        if ("image".equals(materialType)) {
            return 10;
        }
        if ("text".equals(materialType)) {
            return 30;
        }
        return 0; // 视频按自然播完处理
    }

    private LocalDateTime parseDateTime(String s) {
        if (!StringUtils.hasText(s)) {
            return null;
        }
        String v = s.trim();
        try {
            return LocalDateTime.parse(v, DATETIME_FORMAT);
        } catch (Exception ignored) {
        }
        try {
            return LocalDateTime.parse(v);
        } catch (Exception ignored) {
        }
        try {
            return Instant.parse(v).atZone(ZoneId.systemDefault()).toLocalDateTime();
        } catch (Exception ignored) {
        }
        return null;
    }
}
