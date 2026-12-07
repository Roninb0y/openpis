package com.openpis.plan.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.openpis.common.event.PlanChangedEvent;
import com.openpis.common.event.ResourceDeleteCheckEvent;
import com.openpis.common.exception.BizException;
import com.openpis.common.util.PageUtils;
import com.openpis.plan.dto.PlanDTO;
import com.openpis.plan.entity.Plan;
import com.openpis.plan.repository.PlanRepository;
import com.openpis.program.entity.Program;
import com.openpis.program.repository.ProgramRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class PlanService {

    private final PlanRepository planRepository;
    private final ProgramRepository programRepository;
    private final ObjectMapper objectMapper;
    private final ApplicationEventPublisher eventPublisher;

    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm");
    private static final Set<String> PLAN_TYPES = Set.of("daily", "weekly");
    private static final Set<String> TARGET_SCOPES = Set.of("ALL", "LINE", "GROUP", "DEVICE");

    /**
     * 分页查询计划列表
     */
    public Page<PlanDTO.ListItem> list(int page, int size, Integer status, String keyword) {
        Pageable pageable = PageUtils.of(page, size, Sort.by(Sort.Direction.DESC, "updatedAt"));
        Page<Plan> plans;

        boolean hasKeyword = StringUtils.hasText(keyword);
        boolean hasStatus = status != null;
        if (hasStatus && hasKeyword) {
            plans = planRepository.findByNameContainingIgnoreCaseAndStatus(keyword, status, pageable);
        } else if (hasStatus) {
            plans = planRepository.findByStatus(status, pageable);
        } else if (hasKeyword) {
            plans = planRepository.findByNameContainingIgnoreCase(keyword, pageable);
        } else {
            plans = planRepository.findAll(pageable);
        }

        return plans.map(this::toListItem);
    }

    /**
     * 创建计划（草稿状态）
     */
    @Transactional
    public PlanDTO.Detail create(PlanDTO.CreateRequest request) {
        if (!StringUtils.hasText(request.getName())) {
            throw new BizException("计划名称不能为空");
        }
        String targetScope = normalizeTargetScope(request.getTargetScope());
        String targetValue = normalizeTargetValue(targetScope, request.getTargetValue());
        validate(request.getPlanType(), targetScope, targetValue,
                request.getStartDate(), request.getEndDate(), request.getSchedule());

        Plan plan = new Plan();
        plan.setName(request.getName().trim());
        plan.setPlanType(request.getPlanType());
        plan.setTargetScope(targetScope);
        plan.setTargetValue(targetValue);
        plan.setStartDate(request.getStartDate());
        plan.setEndDate(request.getEndDate());
        plan.setSchedule(toJsonSchedule(request.getSchedule()));
        plan.setStatus(0);
        plan = planRepository.save(plan);

        return getDetail(plan.getId());
    }

    /**
     * 获取计划详情
     */
    public PlanDTO.Detail getDetail(Long id) {
        Plan plan = planRepository.findById(id)
                .orElseThrow(() -> new BizException("计划不存在"));
        return toDetail(plan);
    }

    /**
     * 更新计划
     */
    @Transactional
    public PlanDTO.Detail update(Long id, PlanDTO.UpdateRequest request) {
        Plan plan = planRepository.findById(id)
                .orElseThrow(() -> new BizException("计划不存在"));

        String planType = StringUtils.hasText(request.getPlanType()) ? request.getPlanType() : plan.getPlanType();
        String targetScope = StringUtils.hasText(request.getTargetScope())
                ? normalizeTargetScope(request.getTargetScope())
                : normalizeTargetScope(plan.getTargetScope());
        String targetValue = request.getTargetScope() != null || request.getTargetValue() != null
                ? normalizeTargetValue(targetScope, request.getTargetValue() != null ? request.getTargetValue() : plan.getTargetValue())
                : normalizeTargetValue(targetScope, plan.getTargetValue());
        LocalDate startDate = request.getStartDate() != null ? request.getStartDate() : plan.getStartDate();
        LocalDate endDate = request.getEndDate() != null ? request.getEndDate() : plan.getEndDate();
        PlanDTO.Schedule schedule = request.getSchedule() != null
                ? request.getSchedule() : fromJsonSchedule(plan.getSchedule());
        String name = StringUtils.hasText(request.getName()) ? request.getName().trim() : plan.getName();

        validate(planType, targetScope, targetValue, startDate, endDate, schedule);

        plan.setName(name);
        plan.setPlanType(planType);
        plan.setTargetScope(targetScope);
        plan.setTargetValue(targetValue);
        plan.setStartDate(startDate);
        plan.setEndDate(endDate);
        plan.setSchedule(toJsonSchedule(schedule));
        planRepository.save(plan);

        // 已发布的计划修改后，全量广播以便原目标与新目标终端均能同步刷新
        if (plan.getStatus() == 1) {
            eventPublisher.publishEvent(PlanChangedEvent.all());
        }
        return getDetail(id);
    }

    /**
     * 删除计划
     */
    @Transactional
    public void delete(Long id) {
        Plan plan = planRepository.findById(id)
                .orElseThrow(() -> new BizException("计划不存在"));
        planRepository.delete(plan);
        if (plan.getStatus() == 1) {
            eventPublisher.publishEvent(PlanChangedEvent.targeted(plan.getTargetScope(), plan.getTargetValue()));
        }
    }

    /**
     * 发布计划
     */
    @Transactional
    public void publish(Long id) {
        Plan plan = planRepository.findById(id)
                .orElseThrow(() -> new BizException("计划不存在"));
        plan.setStatus(1);
        planRepository.save(plan);
        eventPublisher.publishEvent(PlanChangedEvent.targeted(plan.getTargetScope(), plan.getTargetValue()));
        log.info("计划已发布: {} ({}), scope={}, target={}", plan.getName(), plan.getId(),
                plan.getTargetScope(), plan.getTargetValue());
    }

    /**
     * 撤销计划
     */
    @Transactional
    public void unpublish(Long id) {
        Plan plan = planRepository.findById(id)
                .orElseThrow(() -> new BizException("计划不存在"));
        plan.setStatus(0);
        planRepository.save(plan);
        eventPublisher.publishEvent(PlanChangedEvent.targeted(plan.getTargetScope(), plan.getTargetValue()));
        log.info("计划已撤销: {} ({}), scope={}, target={}", plan.getName(), plan.getId(),
                plan.getTargetScope(), plan.getTargetValue());
    }

    @EventListener
    public void onResourceDeleteCheck(ResourceDeleteCheckEvent event) {
        if ("program".equals(event.resourceType())) {
            Long programId = event.resourceId();
            for (Plan plan : planRepository.findAll()) {
                PlanDTO.Schedule schedule = fromJsonSchedule(plan.getSchedule());
                boolean referenced = schedule.getItems() != null && schedule.getItems().stream()
                        .anyMatch(item -> Objects.equals(item.getProgramId(), programId));
                if (referenced) {
                    throw new BizException(400, "该栏目正被计划「" + plan.getName() + "」引用，请先从计划中移除");
                }
            }
        }
    }

    // ========== 校验与转换 ==========

    private String normalizeTargetScope(String scope) {
        if (!StringUtils.hasText(scope)) {
            return "ALL";
        }
        return scope.trim().toUpperCase();
    }

    private String normalizeTargetValue(String targetScope, String targetValue) {
        if ("ALL".equals(targetScope)) {
            return null;
        }
        return StringUtils.hasText(targetValue) ? targetValue.trim() : null;
    }

    private void validate(String planType, String targetScope, String targetValue,
                          LocalDate startDate, LocalDate endDate, PlanDTO.Schedule schedule) {
        if (!StringUtils.hasText(planType) || !PLAN_TYPES.contains(planType)) {
            throw new BizException("计划类型必须是 daily 或 weekly");
        }
        if (!TARGET_SCOPES.contains(targetScope)) {
            throw new BizException("投放范围必须是 ALL / LINE / GROUP / DEVICE");
        }
        if (!"ALL".equals(targetScope) && !StringUtils.hasText(targetValue)) {
            throw new BizException("按线路/分组/终端投放时必须指定目标值");
        }
        if (startDate == null || endDate == null) {
            throw new BizException("生效日期不能为空");
        }
        if (startDate.isAfter(endDate)) {
            throw new BizException("开始日期不能晚于结束日期");
        }
        if (schedule == null || schedule.getItems() == null || schedule.getItems().isEmpty()) {
            throw new BizException("至少需要一条时间段配置");
        }

        Set<Long> programIds = schedule.getItems().stream()
                .map(PlanDTO.ScheduleItem::getProgramId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, Program> programMap = programIds.isEmpty()
                ? Collections.emptyMap()
                : programRepository.findAllById(programIds).stream()
                        .collect(Collectors.toMap(Program::getId, Function.identity()));

        for (PlanDTO.ScheduleItem item : schedule.getItems()) {
            if (item.getProgramId() == null || !programMap.containsKey(item.getProgramId())) {
                throw new BizException("时间段配置中引用了不存在的栏目");
            }
            if ("weekly".equals(planType)) {
                if (item.getDayOfWeek() == null || item.getDayOfWeek() < 1 || item.getDayOfWeek() > 7) {
                    throw new BizException("周计划的时间段必须指定星期（1~7）");
                }
            }
            LocalTime start = parseTime(item.getStartTime());
            LocalTime end = parseTime(item.getEndTime());
            if (start == null || end == null) {
                throw new BizException("时间格式必须为 HH:mm，如 08:30");
            }
            if (Boolean.TRUE.equals(item.getCrossMidnight())) {
                if (!end.isBefore(start)) {
                    throw new BizException("跨零点时间段的结束时间必须早于开始时间，如 22:00–02:00");
                }
            } else {
                if (!end.isAfter(start)) {
                    throw new BizException("结束时间必须晚于开始时间");
                }
            }
        }
    }

    private LocalTime parseTime(String time) {
        if (!StringUtils.hasText(time)) {
            return null;
        }
        try {
            return LocalTime.parse(time.trim(), TIME_FORMAT);
        } catch (Exception e) {
            return null;
        }
    }

    private PlanDTO.ListItem toListItem(Plan plan) {
        PlanDTO.ListItem dto = new PlanDTO.ListItem();
        dto.setId(plan.getId());
        dto.setName(plan.getName());
        dto.setPlanType(plan.getPlanType());
        dto.setTargetScope(normalizeTargetScope(plan.getTargetScope()));
        dto.setTargetValue(plan.getTargetValue());
        dto.setStartDate(plan.getStartDate());
        dto.setEndDate(plan.getEndDate());
        dto.setStatus(plan.getStatus());
        dto.setCreatedAt(plan.getCreatedAt());
        dto.setUpdatedAt(plan.getUpdatedAt());
        PlanDTO.Schedule schedule = fromJsonSchedule(plan.getSchedule());
        dto.setItemCount(schedule.getItems() != null ? schedule.getItems().size() : 0);
        return dto;
    }

    private PlanDTO.Detail toDetail(Plan plan) {
        PlanDTO.Detail dto = new PlanDTO.Detail();
        dto.setId(plan.getId());
        dto.setName(plan.getName());
        dto.setPlanType(plan.getPlanType());
        dto.setTargetScope(normalizeTargetScope(plan.getTargetScope()));
        dto.setTargetValue(plan.getTargetValue());
        dto.setStartDate(plan.getStartDate());
        dto.setEndDate(plan.getEndDate());
        dto.setStatus(plan.getStatus());
        dto.setCreatedAt(plan.getCreatedAt());
        dto.setUpdatedAt(plan.getUpdatedAt());

        PlanDTO.Schedule schedule = fromJsonSchedule(plan.getSchedule());
        List<PlanDTO.ScheduleItemDetail> items = new ArrayList<>();
        if (schedule.getItems() != null) {
            Set<Long> programIds = schedule.getItems().stream()
                    .map(PlanDTO.ScheduleItem::getProgramId)
                    .filter(Objects::nonNull)
                    .collect(Collectors.toSet());
            Map<Long, Program> programMap = programIds.isEmpty()
                    ? Collections.emptyMap()
                    : programRepository.findAllById(programIds).stream()
                            .collect(Collectors.toMap(Program::getId, Function.identity()));

            for (PlanDTO.ScheduleItem item : schedule.getItems()) {
                PlanDTO.ScheduleItemDetail detail = new PlanDTO.ScheduleItemDetail();
                detail.setProgramId(item.getProgramId());
                detail.setDayOfWeek(item.getDayOfWeek());
                detail.setStartTime(item.getStartTime());
                detail.setEndTime(item.getEndTime());
                detail.setCrossMidnight(Boolean.TRUE.equals(item.getCrossMidnight()));
                Program program = programMap.get(item.getProgramId());
                if (program != null) {
                    detail.setProgramName(program.getName());
                    detail.setPlayType(program.getPlayType());
                } else {
                    detail.setProgramName("栏目已删除");
                }
                items.add(detail);
            }
        }
        dto.setItems(items);
        return dto;
    }

    private String toJsonSchedule(PlanDTO.Schedule schedule) {
        try {
            return objectMapper.writeValueAsString(schedule);
        } catch (JsonProcessingException e) {
            throw new BizException("时间段配置序列化失败");
        }
    }

    private PlanDTO.Schedule fromJsonSchedule(String json) {
        try {
            if (!StringUtils.hasText(json)) {
                return new PlanDTO.Schedule();
            }
            return objectMapper.readValue(json, PlanDTO.Schedule.class);
        } catch (JsonProcessingException e) {
            log.warn("计划时间段 JSON 解析失败: {}", e.getMessage());
            return new PlanDTO.Schedule();
        }
    }
}
