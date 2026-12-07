package com.openpis.plan.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.openpis.common.event.PlanChangedEvent;
import com.openpis.common.event.ResourceDeleteCheckEvent;
import com.openpis.common.exception.BizException;
import com.openpis.plan.dto.PlanDTO;
import com.openpis.plan.entity.Plan;
import com.openpis.plan.repository.PlanRepository;
import com.openpis.program.entity.Program;
import com.openpis.program.repository.ProgramRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PlanServiceTest {

    @Mock
    private PlanRepository planRepository;

    @Mock
    private ProgramRepository programRepository;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    private PlanService planService;

    @BeforeEach
    void setUp() {
        planService = new PlanService(planRepository, programRepository, new ObjectMapper(), eventPublisher);
    }

    @Test
    void shouldRejectEndTimeNotAfterStartTimeWhenNotCrossMidnight() {
        Program p = new Program();
        p.setId(1L);
        when(programRepository.findAllById(any())).thenReturn(List.of(p));

        PlanDTO.CreateRequest req = buildRequest("ALL", null, "12:00", "08:00", false);
        BizException ex = assertThrows(BizException.class, () -> planService.create(req));
        assertEquals("结束时间必须晚于开始时间", ex.getMessage());
    }

    @Test
    void shouldAcceptCrossMidnightTimeSlotWhenFlagIsTrue() {
        Program p = new Program();
        p.setId(1L);
        p.setName("夜间栏目");
        p.setPlayType("loop");
        when(programRepository.findAllById(any())).thenReturn(List.of(p));
        when(planRepository.save(any(Plan.class))).thenAnswer(inv -> {
            Plan saved = inv.getArgument(0);
            saved.setId(10L);
            return saved;
        });
        when(planRepository.findById(10L)).thenAnswer(inv -> {
            Plan plan = new Plan();
            plan.setId(10L);
            plan.setName("夜间跨零点计划");
            plan.setPlanType("daily");
            plan.setTargetScope("LINE");
            plan.setTargetValue("1号线");
            plan.setStartDate(LocalDate.of(2026, 12, 7));
            plan.setEndDate(LocalDate.of(2026, 12, 7));
            plan.setStatus(0);
            plan.setSchedule("{\"items\":[{\"programId\":1,\"startTime\":\"22:00\",\"endTime\":\"02:00\",\"crossMidnight\":true}]}");
            return Optional.of(plan);
        });

        PlanDTO.CreateRequest req = buildRequest("LINE", "1号线", "22:00", "02:00", true);
        PlanDTO.Detail detail = planService.create(req);

        assertEquals("LINE", detail.getTargetScope());
        assertEquals("1号线", detail.getTargetValue());
        assertTrue(detail.getItems().get(0).getCrossMidnight());
    }

    @Test
    void shouldRequireTargetValueWhenScopeIsNotAll() {
        PlanDTO.CreateRequest req = buildRequest("DEVICE", "   ", "08:00", "12:00", false);
        BizException ex = assertThrows(BizException.class, () -> planService.create(req));
        assertTrue(ex.getMessage().contains("必须指定目标值"));
    }

    @Test
    void publishShouldEmitTargetedPlanChangedEvent() {
        Plan plan = new Plan();
        plan.setId(5L);
        plan.setName("站台屏计划");
        plan.setTargetScope("GROUP");
        plan.setTargetValue("站台屏");
        plan.setStatus(0);
        when(planRepository.findById(5L)).thenReturn(Optional.of(plan));

        planService.publish(5L);

        assertEquals(1, plan.getStatus());
        ArgumentCaptor<PlanChangedEvent> captor = ArgumentCaptor.forClass(PlanChangedEvent.class);
        verify(eventPublisher).publishEvent(captor.capture());
        assertEquals("GROUP", captor.getValue().getTargetScope());
        assertEquals("站台屏", captor.getValue().getTargetValue());
    }

    @Test
    void shouldVetoDeletingReferencedProgram() {
        Plan plan = new Plan();
        plan.setId(1L);
        plan.setName("日常计划");
        plan.setSchedule("{\"items\":[{\"programId\":99,\"startTime\":\"08:00\",\"endTime\":\"12:00\"}]}");
        when(planRepository.findAll()).thenReturn(List.of(plan));

        BizException ex = assertThrows(BizException.class,
                () -> planService.onResourceDeleteCheck(new ResourceDeleteCheckEvent("program", 99L)));
        assertTrue(ex.getMessage().contains("日常计划"));
    }

    private PlanDTO.CreateRequest buildRequest(String scope, String targetValue,
                                               String start, String end, boolean crossMidnight) {
        PlanDTO.ScheduleItem item = new PlanDTO.ScheduleItem();
        item.setProgramId(1L);
        item.setStartTime(start);
        item.setEndTime(end);
        item.setCrossMidnight(crossMidnight);

        PlanDTO.Schedule schedule = new PlanDTO.Schedule();
        schedule.setItems(List.of(item));

        PlanDTO.CreateRequest req = new PlanDTO.CreateRequest();
        req.setName("测试计划");
        req.setPlanType("daily");
        req.setTargetScope(scope);
        req.setTargetValue(targetValue);
        req.setStartDate(LocalDate.of(2026, 12, 7));
        req.setEndDate(LocalDate.of(2026, 12, 7));
        req.setSchedule(schedule);
        return req;
    }
}
