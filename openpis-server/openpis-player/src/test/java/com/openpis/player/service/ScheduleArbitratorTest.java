package com.openpis.player.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.openpis.plan.entity.Plan;
import com.openpis.player.entity.Device;
import com.openpis.program.entity.Program;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class ScheduleArbitratorTest {

    private ScheduleArbitrator arbitrator;

    @BeforeEach
    void setUp() {
        arbitrator = new ScheduleArbitrator(new ObjectMapper());
    }

    @Test
    void shouldPrioritizeEmergencyOverInsertAndLoop() {
        LocalDate today = LocalDate.of(2026, 12, 7);
        LocalDateTime now = today.atTime(10, 0);

        Program loopProg = program(1L, "loop");
        Program insertProg = program(2L, "insert");
        Program emergencyProg = program(3L, "emergency");

        Plan loopPlan = dailyPlan(1L, "ALL", null, today, today, "08:00", "20:00", 1L, now.minusHours(3));
        Plan insertPlan = dailyPlan(2L, "ALL", null, today, today, "08:00", "20:00", 2L, now.minusHours(2));
        Plan emergencyPlan = dailyPlan(3L, "ALL", null, today, today, "08:00", "20:00", 3L, now.minusHours(4));

        Optional<ScheduleArbitrator.ResolvedPlan> resolved = arbitrator.arbitrate(
                List.of(loopPlan, insertPlan, emergencyPlan),
                Map.of(1L, loopProg, 2L, insertProg, 3L, emergencyProg),
                device("P01", "1号线", "站台屏"),
                now
        );

        assertTrue(resolved.isPresent());
        assertEquals(3L, resolved.get().plan().getId());
        assertEquals("emergency", resolved.get().program().getPlayType());
    }

    @Test
    void shouldPrioritizeMoreSpecificTargetScopeOnEqualPlayType() {
        LocalDate today = LocalDate.of(2026, 12, 7);
        LocalDateTime now = today.atTime(10, 0);

        Program loopProg = program(1L, "loop");
        Plan allPlan = dailyPlan(1L, "ALL", null, today, today, "08:00", "20:00", 1L, now);
        Plan linePlan = dailyPlan(2L, "LINE", "1号线", today, today, "08:00", "20:00", 1L, now.minusHours(1));
        Plan groupPlan = dailyPlan(3L, "GROUP", "站台屏", today, today, "08:00", "20:00", 1L, now.minusHours(2));
        Plan devicePlan = dailyPlan(4L, "DEVICE", "P01", today, today, "08:00", "20:00", 1L, now.minusHours(3));
        Plan otherDevicePlan = dailyPlan(5L, "DEVICE", "P99", today, today, "08:00", "20:00", 1L, now);

        Device dev = device("P01", "1号线", "站台屏");
        Map<Long, Program> programs = Map.of(1L, loopProg);

        // DEVICE 精准投放胜过 GROUP / LINE / ALL
        assertEquals(4L, arbitrator.arbitrate(List.of(allPlan, linePlan, groupPlan, devicePlan, otherDevicePlan), programs, dev, now)
                .orElseThrow().plan().getId());

        // 无 DEVICE 命中时 GROUP 胜过 LINE / ALL
        assertEquals(3L, arbitrator.arbitrate(List.of(allPlan, linePlan, groupPlan, otherDevicePlan), programs, dev, now)
                .orElseThrow().plan().getId());

        // 无 GROUP 命中时 LINE 胜过 ALL
        assertEquals(2L, arbitrator.arbitrate(List.of(allPlan, linePlan, otherDevicePlan), programs, dev, now)
                .orElseThrow().plan().getId());
    }

    @Test
    void shouldTieBreakSamePriorityAndScopeByUpdatedAtThenId() {
        LocalDate today = LocalDate.of(2026, 12, 7);
        LocalDateTime now = today.atTime(10, 0);
        Program loopProg = program(1L, "loop");

        Plan older = dailyPlan(10L, "ALL", null, today, today, "08:00", "20:00", 1L, now.minusMinutes(10));
        Plan newer = dailyPlan(11L, "ALL", null, today, today, "08:00", "20:00", 1L, now);
        assertEquals(11L, arbitrator.arbitrate(List.of(older, newer), Map.of(1L, loopProg), null, now)
                .orElseThrow().plan().getId());

        Plan sameTimeHigherId = dailyPlan(20L, "ALL", null, today, today, "08:00", "20:00", 1L, now);
        assertEquals(20L, arbitrator.arbitrate(List.of(newer, sameTimeHigherId), Map.of(1L, loopProg), null, now)
                .orElseThrow().plan().getId());
    }

    @Test
    void shouldHandleCrossMidnightSlotIncludingCarryOverMorning() {
        // 2026-12-07 是周一 (dayOfWeek = 1)
        LocalDate monday = LocalDate.of(2026, 12, 7);
        LocalDate tuesday = LocalDate.of(2026, 12, 8);
        Program nightProg = program(1L, "loop");

        Plan weeklyNight = new Plan();
        weeklyNight.setId(1L);
        weeklyNight.setName("周一夜间维护播表");
        weeklyNight.setPlanType("weekly");
        weeklyNight.setTargetScope("ALL");
        weeklyNight.setStartDate(monday);
        weeklyNight.setEndDate(monday);
        weeklyNight.setStatus(1);
        weeklyNight.setUpdatedAt(monday.atTime(12, 0));
        weeklyNight.setSchedule("{\"items\":[{\"programId\":1,\"dayOfWeek\":1,\"startTime\":\"22:00\",\"endTime\":\"02:00\",\"crossMidnight\":true}]}");

        Map<Long, Program> programs = Map.of(1L, nightProg);

        // 周一 23:30 命中
        assertTrue(arbitrator.arbitrate(List.of(weeklyNight), programs, null, monday.atTime(23, 30)).isPresent());
        // 周二凌晨 01:30 延续昨日周一的跨零点排期，仍应命中
        assertTrue(arbitrator.arbitrate(List.of(weeklyNight), programs, null, tuesday.atTime(1, 30)).isPresent());
        // 周二凌晨 02:00 到达结束边界，不再命中
        assertTrue(arbitrator.arbitrate(List.of(weeklyNight), programs, null, tuesday.atTime(2, 0)).isEmpty());
        // 周一中午 12:00 不命中
        assertTrue(arbitrator.arbitrate(List.of(weeklyNight), programs, null, monday.atTime(12, 0)).isEmpty());
    }

    @Test
    void shouldNeverMatchDegenerateEqualStartAndEndTime() {
        LocalDate today = LocalDate.of(2026, 12, 7);
        Program prog = program(1L, null); // null playType 也应安全降级为 loop
        Plan degenerate = dailyPlan(1L, "ALL", null, today, today, "08:00", "08:00", 1L, today.atStartOfDay());

        Optional<ScheduleArbitrator.ResolvedPlan> resolved = arbitrator.arbitrate(
                List.of(degenerate),
                Map.of(1L, prog),
                null,
                today.atTime(10, 0)
        );
        assertTrue(resolved.isEmpty());
    }

    private Program program(Long id, String playType) {
        Program p = new Program();
        p.setId(id);
        p.setName("Program-" + id);
        p.setPlayType(playType);
        p.setLayoutId(1L);
        return p;
    }

    private Device device(String code, String lineName, String groupTag) {
        Device d = new Device();
        d.setCode(code);
        d.setLineName(lineName);
        d.setGroupTag(groupTag);
        return d;
    }

    private Plan dailyPlan(Long id, String scope, String targetValue,
                           LocalDate start, LocalDate end,
                           String startTime, String endTime,
                           Long programId, LocalDateTime updatedAt) {
        Plan plan = new Plan();
        plan.setId(id);
        plan.setName("Plan-" + id);
        plan.setPlanType("daily");
        plan.setTargetScope(scope);
        plan.setTargetValue(targetValue);
        plan.setStartDate(start);
        plan.setEndDate(end);
        plan.setStatus(1);
        plan.setUpdatedAt(updatedAt);
        plan.setSchedule(String.format(
                "{\"items\":[{\"programId\":%d,\"startTime\":\"%s\",\"endTime\":\"%s\"}]}",
                programId, startTime, endTime));
        return plan;
    }
}
