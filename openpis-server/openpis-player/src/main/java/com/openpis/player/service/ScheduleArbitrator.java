package com.openpis.player.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.openpis.plan.dto.PlanDTO;
import com.openpis.plan.entity.Plan;
import com.openpis.player.entity.Device;
import com.openpis.program.entity.Program;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * 确定性播控调度仲裁引擎：
 * 1. 过滤已发布且命中目标投放范围（DEVICE > GROUP > LINE > ALL）的计划
 * 2. 按日期窗口、星期、时间段 [start, end) 匹配，规范支持跨零点时段（前一日延续至次日凌晨）
 * 3. 多计划冲突时按：播放类型优先级（emergency > insert > loop）
 *    → 目标精准度（DEVICE > GROUP > LINE > ALL）
 *    → 更新时间较新 → 计划 ID 较大 进行确定性仲裁
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ScheduleArbitrator {

    private final ObjectMapper objectMapper;

    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm");

    public record ResolvedPlan(Plan plan, Program program, PlanDTO.ScheduleItem matchedItem, int targetRank) {
    }

    public static int priorityOf(String playType) {
        if (!StringUtils.hasText(playType)) {
            return 2;
        }
        return switch (playType.trim().toLowerCase()) {
            case "emergency" -> 0;
            case "insert" -> 1;
            default -> 2;
        };
    }

    public Set<Long> extractProgramIds(Collection<Plan> plans) {
        Set<Long> ids = new HashSet<>();
        if (plans == null) {
            return ids;
        }
        for (Plan plan : plans) {
            PlanDTO.Schedule schedule = parseSchedule(plan.getSchedule());
            if (schedule.getItems() == null) {
                continue;
            }
            for (PlanDTO.ScheduleItem item : schedule.getItems()) {
                if (item.getProgramId() != null) {
                    ids.add(item.getProgramId());
                }
            }
        }
        return ids;
    }

    public Optional<ResolvedPlan> arbitrate(List<Plan> plans,
                                            Map<Long, Program> programMap,
                                            Device device,
                                            LocalDateTime now) {
        if (plans == null || plans.isEmpty() || programMap == null || programMap.isEmpty()) {
            return Optional.empty();
        }

        LocalDate today = now.toLocalDate();
        LocalDate yesterday = today.minusDays(1);
        int todayDow = now.getDayOfWeek().getValue();
        int yesterdayDow = yesterday.getDayOfWeek().getValue();
        LocalTime time = now.toLocalTime();

        ResolvedPlan best = null;

        for (Plan plan : plans) {
            if (plan.getStatus() == null || plan.getStatus() != 1) {
                continue;
            }
            int targetRank = resolveTargetRank(plan, device);
            if (targetRank < 0) {
                continue;
            }

            PlanDTO.Schedule schedule = parseSchedule(plan.getSchedule());
            if (schedule.getItems() == null) {
                continue;
            }

            for (PlanDTO.ScheduleItem item : schedule.getItems()) {
                if (!matchesSlot(plan, item, today, yesterday, todayDow, yesterdayDow, time)) {
                    continue;
                }
                Program program = item.getProgramId() != null ? programMap.get(item.getProgramId()) : null;
                if (program == null) {
                    continue;
                }
                ResolvedPlan candidate = new ResolvedPlan(plan, program, item, targetRank);
                if (best == null || isBetter(candidate, best)) {
                    best = candidate;
                }
            }
        }

        return Optional.ofNullable(best);
    }

    public PlanDTO.Schedule parseSchedule(String json) {
        if (!StringUtils.hasText(json)) {
            return new PlanDTO.Schedule();
        }
        try {
            return objectMapper.readValue(json, PlanDTO.Schedule.class);
        } catch (Exception e) {
            log.warn("计划时间段 JSON 解析失败: {}", e.getMessage());
            return new PlanDTO.Schedule();
        }
    }

    /**
     * 计算目标投放范围精准度：0=DEVICE, 1=GROUP, 2=LINE, 3=ALL, -1=不命中
     */
    int resolveTargetRank(Plan plan, Device device) {
        String scope = StringUtils.hasText(plan.getTargetScope())
                ? plan.getTargetScope().trim().toUpperCase()
                : "ALL";
        String targetValue = plan.getTargetValue();

        return switch (scope) {
            case "ALL" -> 3;
            case "LINE" -> (device != null && StringUtils.hasText(targetValue)
                    && StringUtils.hasText(device.getLineName())
                    && targetValue.trim().equalsIgnoreCase(device.getLineName().trim())) ? 2 : -1;
            case "GROUP" -> (device != null && StringUtils.hasText(targetValue)
                    && StringUtils.hasText(device.getGroupTag())
                    && targetValue.trim().equalsIgnoreCase(device.getGroupTag().trim())) ? 1 : -1;
            case "DEVICE" -> (device != null && StringUtils.hasText(targetValue)
                    && StringUtils.hasText(device.getCode())
                    && targetValue.trim().equalsIgnoreCase(device.getCode().trim())) ? 0 : -1;
            default -> -1;
        };
    }

    private boolean matchesSlot(Plan plan,
                                PlanDTO.ScheduleItem item,
                                LocalDate today,
                                LocalDate yesterday,
                                int todayDow,
                                int yesterdayDow,
                                LocalTime time) {
        LocalTime start = parseTime(item.getStartTime());
        LocalTime end = parseTime(item.getEndTime());
        if (start == null || end == null || start.equals(end)) {
            return false;
        }

        if (end.isAfter(start)) {
            // 普通当日时段 [start, end)
            if (!isDateInPlanWindow(plan, today) || !matchesDayOfWeek(plan, item, todayDow)) {
                return false;
            }
            return !time.isBefore(start) && time.isBefore(end);
        } else {
            // 跨零点时段（例如 22:00 ~ 02:00）
            if (!time.isBefore(start)) {
                // 当日 22:00 ~ 24:00 段
                return isDateInPlanWindow(plan, today) && matchesDayOfWeek(plan, item, todayDow);
            } else if (time.isBefore(end)) {
                // 次日凌晨 00:00 ~ 02:00 段（归属于昨日排期）
                return isDateInPlanWindow(plan, yesterday) && matchesDayOfWeek(plan, item, yesterdayDow);
            }
            return false;
        }
    }

    private boolean isDateInPlanWindow(Plan plan, LocalDate date) {
        if (plan.getStartDate() == null || plan.getEndDate() == null) {
            return false;
        }
        return !date.isBefore(plan.getStartDate()) && !date.isAfter(plan.getEndDate());
    }

    private boolean matchesDayOfWeek(Plan plan, PlanDTO.ScheduleItem item, int dow) {
        if ("daily".equals(plan.getPlanType())) {
            return true;
        }
        return item.getDayOfWeek() != null && item.getDayOfWeek() == dow;
    }

    private boolean isBetter(ResolvedPlan candidate, ResolvedPlan current) {
        int cPriority = priorityOf(candidate.program().getPlayType());
        int curPriority = priorityOf(current.program().getPlayType());
        if (cPriority != curPriority) {
            return cPriority < curPriority;
        }

        if (candidate.targetRank() != current.targetRank()) {
            return candidate.targetRank() < current.targetRank();
        }

        LocalDateTime cUpdated = candidate.plan().getUpdatedAt();
        LocalDateTime curUpdated = current.plan().getUpdatedAt();
        if (cUpdated != null && curUpdated != null && !cUpdated.equals(curUpdated)) {
            return cUpdated.isAfter(curUpdated);
        }
        if (cUpdated == null && curUpdated != null) {
            return false;
        }
        if (cUpdated != null && curUpdated == null) {
            return true;
        }

        long cId = candidate.plan().getId() != null ? candidate.plan().getId() : 0L;
        long curId = current.plan().getId() != null ? current.plan().getId() : 0L;
        return cId > curId;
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
}
