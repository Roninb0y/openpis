package com.openpis.layout.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.openpis.common.event.PlanChangedEvent;
import com.openpis.common.event.ResourceDeleteCheckEvent;
import com.openpis.common.exception.BizException;
import com.openpis.common.util.PageUtils;
import com.openpis.layout.dto.LayoutDTO;
import com.openpis.layout.entity.Layout;
import com.openpis.layout.repository.LayoutRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.Collections;
import java.util.List;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class LayoutService {

    private final LayoutRepository layoutRepository;
    private final ObjectMapper objectMapper;
    private final ApplicationEventPublisher eventPublisher;

    private static final Set<String> MODULE_TYPES = Set.of("video", "image", "text", "flash");

    /**
     * 分页查询布局列表
     */
    public Page<LayoutDTO.ListItem> list(int page, int size, String keyword) {
        Pageable pageable = PageUtils.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<Layout> layouts;

        if (StringUtils.hasText(keyword)) {
            layouts = layoutRepository.findByNameContainingIgnoreCase(keyword, pageable);
        } else {
            layouts = layoutRepository.findAll(pageable);
        }

        return layouts.map(layout -> {
            LayoutDTO.ListItem dto = new LayoutDTO.ListItem();
            dto.setId(layout.getId());
            dto.setName(layout.getName());
            dto.setResolution(layout.getResolution());
            dto.setWidth(layout.getWidth());
            dto.setHeight(layout.getHeight());
            dto.setCreatedAt(layout.getCreatedAt());
            dto.setModuleCount(parseModules(layout.getModules()).size());
            return dto;
        });
    }

    /**
     * 创建布局
     */
    @Transactional
    public LayoutDTO.Detail create(LayoutDTO.CreateRequest request) {
        if (!StringUtils.hasText(request.getName())) {
            throw new BizException("布局名称不能为空");
        }
        if (request.getWidth() == null || request.getHeight() == null
                || request.getWidth() <= 0 || request.getHeight() <= 0) {
            throw new BizException("分辨率不合法");
        }
        List<LayoutDTO.ModuleConfig> modules = request.getModules() != null
                ? request.getModules() : Collections.emptyList();
        validateModules(modules);

        Layout layout = new Layout();
        layout.setName(request.getName().trim());
        layout.setResolution(StringUtils.hasText(request.getResolution())
                ? request.getResolution() : request.getWidth() + "x" + request.getHeight());
        layout.setWidth(request.getWidth());
        layout.setHeight(request.getHeight());
        layout.setModules(toJson(modules));
        layout = layoutRepository.save(layout);

        return toDetail(layout);
    }

    /**
     * 获取布局详情
     */
    public LayoutDTO.Detail getDetail(Long id) {
        Layout layout = layoutRepository.findById(id)
                .orElseThrow(() -> new BizException("布局不存在"));
        return toDetail(layout);
    }

    /**
     * 更新布局
     */
    @Transactional
    public LayoutDTO.Detail update(Long id, LayoutDTO.UpdateRequest request) {
        Layout layout = layoutRepository.findById(id)
                .orElseThrow(() -> new BizException("布局不存在"));

        if (StringUtils.hasText(request.getName())) {
            layout.setName(request.getName().trim());
        }
        if (request.getWidth() != null) {
            if (request.getWidth() <= 0) {
                throw new BizException("分辨率不合法");
            }
            layout.setWidth(request.getWidth());
        }
        if (request.getHeight() != null) {
            if (request.getHeight() <= 0) {
                throw new BizException("分辨率不合法");
            }
            layout.setHeight(request.getHeight());
        }
        if (StringUtils.hasText(request.getResolution())) {
            layout.setResolution(request.getResolution());
        } else if (request.getWidth() != null || request.getHeight() != null) {
            layout.setResolution(layout.getWidth() + "x" + layout.getHeight());
        }
        if (request.getModules() != null) {
            validateModules(request.getModules());
            layout.setModules(toJson(request.getModules()));
        }
        layoutRepository.save(layout);
        eventPublisher.publishEvent(PlanChangedEvent.all());

        return toDetail(layout);
    }

    /**
     * 删除布局
     */
    @Transactional
    public void delete(Long id) {
        if (!layoutRepository.existsById(id)) {
            throw new BizException("布局不存在");
        }
        eventPublisher.publishEvent(new ResourceDeleteCheckEvent("layout", id));
        layoutRepository.deleteById(id);
    }

    public List<LayoutDTO.ModuleConfig> parseModules(String json) {
        try {
            if (!StringUtils.hasText(json)) {
                return Collections.emptyList();
            }
            return objectMapper.readValue(json, new TypeReference<List<LayoutDTO.ModuleConfig>>() {});
        } catch (JsonProcessingException e) {
            log.warn("布局模块 JSON 解析失败: {}", e.getMessage());
            return Collections.emptyList();
        }
    }

    private void validateModules(List<LayoutDTO.ModuleConfig> modules) {
        for (LayoutDTO.ModuleConfig mod : modules) {
            if (!StringUtils.hasText(mod.getId())) {
                throw new BizException("布局模块 ID 不能为空");
            }
            if (!StringUtils.hasText(mod.getType()) || !MODULE_TYPES.contains(mod.getType())) {
                throw new BizException("布局模块类型不合法: " + mod.getType());
            }
            if (mod.getW() == null || mod.getH() == null || mod.getW() <= 0 || mod.getH() <= 0) {
                throw new BizException("布局模块宽高必须大于 0");
            }
        }
    }

    private LayoutDTO.Detail toDetail(Layout layout) {
        LayoutDTO.Detail dto = new LayoutDTO.Detail();
        dto.setId(layout.getId());
        dto.setName(layout.getName());
        dto.setResolution(layout.getResolution());
        dto.setWidth(layout.getWidth());
        dto.setHeight(layout.getHeight());
        dto.setCreatedAt(layout.getCreatedAt());
        dto.setModules(parseModules(layout.getModules()));
        return dto;
    }

    private String toJson(List<LayoutDTO.ModuleConfig> modules) {
        try {
            return objectMapper.writeValueAsString(modules);
        } catch (JsonProcessingException e) {
            throw new BizException("模块配置序列化失败");
        }
    }
}
