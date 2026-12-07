package com.openpis.player.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.openpis.common.config.FileStorageConfig;
import com.openpis.common.event.PlanChangedEvent;
import com.openpis.common.exception.BizException;
import com.openpis.layout.dto.LayoutDTO;
import com.openpis.layout.entity.Layout;
import com.openpis.layout.repository.LayoutRepository;
import com.openpis.material.entity.Material;
import com.openpis.material.repository.MaterialRepository;
import com.openpis.plan.dto.PlanDTO;
import com.openpis.plan.entity.Plan;
import com.openpis.plan.repository.PlanRepository;
import com.openpis.player.dto.EmergencyDTO;
import com.openpis.playlist.entity.Playlist;
import com.openpis.playlist.entity.PlaylistItem;
import com.openpis.playlist.repository.PlaylistItemRepository;
import com.openpis.playlist.repository.PlaylistRepository;
import com.openpis.program.dto.ProgramDTO;
import com.openpis.program.entity.Program;
import com.openpis.program.repository.ProgramRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 紧急插播服务：支持轨道交通突发事件一键下发全屏通告或立即插播指定应急栏目，并触发定向 WebSocket 推送。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EmergencyService {

    private final PlanRepository planRepository;
    private final ProgramRepository programRepository;
    private final LayoutRepository layoutRepository;
    private final PlaylistRepository playlistRepository;
    private final PlaylistItemRepository playlistItemRepository;
    private final MaterialRepository materialRepository;
    private final FileStorageConfig fileStorageConfig;
    private final ScheduleArbitrator scheduleArbitrator;
    private final ObjectMapper objectMapper;
    private final ApplicationEventPublisher eventPublisher;

    private static final String BUILTIN_EMERGENCY_LAYOUT_NAME = "系统内置-全屏紧急通告布局";
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");

    public List<EmergencyDTO.ActiveItem> listActive() {
        LocalDate today = LocalDate.now();
        List<Plan> plans = planRepository.findByStatusAndStartDateLessThanEqualAndEndDateGreaterThanEqual(
                1, today, today.minusDays(1));
        if (plans.isEmpty()) {
            return Collections.emptyList();
        }
        Set<Long> programIds = scheduleArbitrator.extractProgramIds(plans);
        Map<Long, Program> programMap = programIds.isEmpty()
                ? Collections.emptyMap()
                : programRepository.findAllById(programIds).stream()
                        .collect(Collectors.toMap(Program::getId, Function.identity()));

        List<EmergencyDTO.ActiveItem> result = new ArrayList<>();
        for (Plan plan : plans) {
            PlanDTO.Schedule schedule = scheduleArbitrator.parseSchedule(plan.getSchedule());
            if (schedule.getItems() == null) {
                continue;
            }
            for (PlanDTO.ScheduleItem item : schedule.getItems()) {
                Program program = item.getProgramId() != null ? programMap.get(item.getProgramId()) : null;
                if (program != null && "emergency".equalsIgnoreCase(program.getPlayType())) {
                    EmergencyDTO.ActiveItem vo = new EmergencyDTO.ActiveItem();
                    vo.setPlanId(plan.getId());
                    vo.setPlanName(plan.getName());
                    vo.setProgramId(program.getId());
                    vo.setProgramName(program.getName());
                    vo.setTargetScope(StringUtils.hasText(plan.getTargetScope()) ? plan.getTargetScope() : "ALL");
                    vo.setTargetValue(plan.getTargetValue());
                    vo.setStartDate(plan.getStartDate());
                    vo.setEndDate(plan.getEndDate());
                    vo.setStartTime(item.getStartTime());
                    vo.setEndTime(item.getEndTime());
                    vo.setCrossMidnight(Boolean.TRUE.equals(item.getCrossMidnight()));
                    vo.setUpdatedAt(plan.getUpdatedAt());
                    result.add(vo);
                    break;
                }
            }
        }
        result.sort(Comparator.comparing(EmergencyDTO.ActiveItem::getUpdatedAt,
                Comparator.nullsLast(Comparator.reverseOrder())));
        return result;
    }

    @Transactional
    public EmergencyDTO.ActiveItem broadcast(EmergencyDTO.BroadcastRequest request) {
        String mode = StringUtils.hasText(request.getMode()) ? request.getMode().trim().toUpperCase() : "NOTICE";
        String targetScope = StringUtils.hasText(request.getTargetScope())
                ? request.getTargetScope().trim().toUpperCase() : "ALL";
        if (!Set.of("ALL", "LINE", "GROUP", "DEVICE").contains(targetScope)) {
            throw new BizException(400, "投放范围必须是 ALL / LINE / GROUP / DEVICE");
        }
        String targetValue = "ALL".equals(targetScope) ? null :
                (StringUtils.hasText(request.getTargetValue()) ? request.getTargetValue().trim() : null);
        if (!"ALL".equals(targetScope) && !StringUtils.hasText(targetValue)) {
            throw new BizException(400, "指定线路/分组/终端投放时必须填写目标值");
        }

        int durationMinutes = request.getDurationMinutes() != null ? request.getDurationMinutes() : 30;
        durationMinutes = Math.min(Math.max(durationMinutes, 1), 1440);

        Program targetProgram;
        if ("PROGRAM".equals(mode)) {
            if (request.getProgramId() == null) {
                throw new BizException(400, "请选择要紧急插播的栏目");
            }
            targetProgram = programRepository.findById(request.getProgramId())
                    .orElseThrow(() -> new BizException(404, "栏目不存在"));
            if (!"emergency".equalsIgnoreCase(targetProgram.getPlayType())) {
                targetProgram.setPlayType("emergency");
                targetProgram = programRepository.save(targetProgram);
            }
        } else {
            if (!StringUtils.hasText(request.getNoticeText())) {
                throw new BizException(400, "请输入紧急通告文本内容");
            }
            String title = StringUtils.hasText(request.getTitle())
                    ? request.getTitle().trim() : "紧急信息通告";
            targetProgram = createQuickNoticeProgram(title, request.getNoticeText().trim());
        }

        LocalDateTime now = LocalDateTime.now();
        LocalDate startDate = now.toLocalDate();
        LocalTime startTime = now.toLocalTime().withSecond(0).withNano(0);
        LocalTime endTime;
        boolean crossMidnight = false;
        if (durationMinutes >= 1440) {
            startTime = LocalTime.of(0, 0);
            endTime = LocalTime.of(23, 59);
        } else {
            LocalDateTime endDt = now.plusMinutes(durationMinutes);
            endTime = endDt.toLocalTime().withSecond(0).withNano(0);
            if (!endDt.toLocalDate().equals(startDate)) {
                crossMidnight = true;
                if (!endTime.isBefore(startTime)) {
                    endTime = startTime.minusMinutes(1);
                }
            } else if (!endTime.isAfter(startTime)) {
                endTime = startTime.plusMinutes(1);
            }
        }

        PlanDTO.ScheduleItem item = new PlanDTO.ScheduleItem();
        item.setProgramId(targetProgram.getId());
        item.setStartTime(startTime.format(TIME_FMT));
        item.setEndTime(endTime.format(TIME_FMT));
        item.setCrossMidnight(crossMidnight);

        PlanDTO.Schedule schedule = new PlanDTO.Schedule();
        schedule.setItems(List.of(item));

        Plan plan = new Plan();
        String planTitle = StringUtils.hasText(request.getTitle())
                ? request.getTitle().trim() : "紧急插播-" + targetProgram.getName();
        plan.setName("[紧急] " + planTitle);
        plan.setPlanType("daily");
        plan.setTargetScope(targetScope);
        plan.setTargetValue(targetValue);
        plan.setStartDate(startDate);
        plan.setEndDate(startDate);
        plan.setStatus(1);
        try {
            plan.setSchedule(objectMapper.writeValueAsString(schedule));
        } catch (JsonProcessingException e) {
            throw new BizException("紧急计划序列化失败");
        }
        plan = planRepository.save(plan);

        eventPublisher.publishEvent(PlanChangedEvent.targeted(targetScope, targetValue));
        log.info("已触发一键紧急插播: planId={}, scope={}, target={}, duration={}min",
                plan.getId(), targetScope, targetValue, durationMinutes);

        EmergencyDTO.ActiveItem vo = new EmergencyDTO.ActiveItem();
        vo.setPlanId(plan.getId());
        vo.setPlanName(plan.getName());
        vo.setProgramId(targetProgram.getId());
        vo.setProgramName(targetProgram.getName());
        vo.setTargetScope(targetScope);
        vo.setTargetValue(targetValue);
        vo.setStartDate(plan.getStartDate());
        vo.setEndDate(plan.getEndDate());
        vo.setStartTime(item.getStartTime());
        vo.setEndTime(item.getEndTime());
        vo.setCrossMidnight(crossMidnight);
        vo.setUpdatedAt(plan.getUpdatedAt());
        return vo;
    }

    @Transactional
    public void stop(Long planId) {
        Plan plan = planRepository.findById(planId)
                .orElseThrow(() -> new BizException(404, "计划不存在"));
        plan.setStatus(0);
        planRepository.save(plan);
        eventPublisher.publishEvent(PlanChangedEvent.targeted(plan.getTargetScope(), plan.getTargetValue()));
        log.info("已停止紧急插播: planId={}", planId);
    }

    private Program createQuickNoticeProgram(String title, String noticeText) {
        String relativeDir = "materials/text/";
        String fileName = "emergency_" + UUID.randomUUID().toString().replace("-", "") + ".txt";
        try {
            Path dirPath = Paths.get(fileStorageConfig.getUpload().getPath(), relativeDir).toAbsolutePath().normalize();
            Files.createDirectories(dirPath);
            Files.writeString(dirPath.resolve(fileName), noticeText, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new BizException("保存紧急通告文本失败: " + e.getMessage());
        }

        Material material = new Material();
        material.setTitle(title + ".txt");
        material.setType("text");
        material.setFilePath(relativeDir + fileName);
        material.setDuration(15);
        material.setDescription(noticeText);
        material.setStatus(1);
        material = materialRepository.save(material);

        Playlist playlist = new Playlist();
        playlist.setName("紧急通告-" + title);
        playlist.setType("text");
        playlist = playlistRepository.save(playlist);

        PlaylistItem pi = new PlaylistItem();
        pi.setPlaylistId(playlist.getId());
        pi.setMaterialId(material.getId());
        pi.setSortOrder(0);
        pi.setDuration(15);
        playlistItemRepository.save(pi);

        Layout layout = findOrCreateEmergencyLayout();

        ProgramDTO.BindingRequest binding = new ProgramDTO.BindingRequest();
        binding.setModuleId("m_emergency");
        binding.setPlaylistId(playlist.getId());

        Program program = new Program();
        program.setName("紧急通告-" + title);
        program.setLayoutId(layout.getId());
        program.setPlayType("emergency");
        try {
            program.setModulePlaylists(objectMapper.writeValueAsString(List.of(binding)));
        } catch (JsonProcessingException e) {
            throw new BizException("紧急栏目序列化失败");
        }
        return programRepository.save(program);
    }

    private Layout findOrCreateEmergencyLayout() {
        return layoutRepository.findAll().stream()
                .filter(l -> BUILTIN_EMERGENCY_LAYOUT_NAME.equals(l.getName()))
                .findFirst()
                .orElseGet(() -> {
                    LayoutDTO.ModuleConfig mod = new LayoutDTO.ModuleConfig();
                    mod.setId("m_emergency");
                    mod.setName("全屏紧急通告区");
                    mod.setType("text");
                    mod.setX(0.0);
                    mod.setY(0.0);
                    mod.setW(1920.0);
                    mod.setH(1080.0);
                    mod.setZIndex(1);

                    Layout layout = new Layout();
                    layout.setName(BUILTIN_EMERGENCY_LAYOUT_NAME);
                    layout.setResolution("1920x1080");
                    layout.setWidth(1920);
                    layout.setHeight(1080);
                    try {
                        layout.setModules(objectMapper.writeValueAsString(List.of(mod)));
                    } catch (JsonProcessingException e) {
                        throw new BizException("紧急布局序列化失败");
                    }
                    return layoutRepository.save(layout);
                });
    }
}
