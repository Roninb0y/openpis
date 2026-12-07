package com.openpis.playlist.service;

import com.openpis.common.event.PlanChangedEvent;
import com.openpis.common.event.ResourceDeleteCheckEvent;
import com.openpis.common.exception.BizException;
import com.openpis.common.util.PageUtils;
import com.openpis.material.entity.Material;
import com.openpis.material.repository.MaterialRepository;
import com.openpis.playlist.dto.PlaylistDTO;
import com.openpis.playlist.entity.Playlist;
import com.openpis.playlist.entity.PlaylistItem;
import com.openpis.playlist.repository.PlaylistItemRepository;
import com.openpis.playlist.repository.PlaylistRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PlaylistService {

    private final PlaylistRepository playlistRepository;
    private final PlaylistItemRepository playlistItemRepository;
    private final MaterialRepository materialRepository;
    private final ApplicationEventPublisher eventPublisher;

    private static final Set<String> PLAYLIST_TYPES = Set.of("video", "image", "text");

    /**
     * 分页查询播表列表（批量聚合统计 itemCount，避免 N+1 查询）
     */
    public Page<PlaylistDTO.ListResponse> list(int page, int size, String type, String keyword) {
        Pageable pageable = PageUtils.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<Playlist> playlists;

        boolean hasType = StringUtils.hasText(type);
        boolean hasKeyword = StringUtils.hasText(keyword);
        if (hasType && hasKeyword) {
            playlists = playlistRepository.findByNameContainingIgnoreCaseAndType(keyword, type, pageable);
        } else if (hasType) {
            playlists = playlistRepository.findByType(type, pageable);
        } else if (hasKeyword) {
            playlists = playlistRepository.findByNameContainingIgnoreCase(keyword, pageable);
        } else {
            playlists = playlistRepository.findAll(pageable);
        }

        List<Long> playlistIds = playlists.getContent().stream()
                .map(Playlist::getId)
                .collect(Collectors.toList());
        Map<Long, Integer> countMap = new HashMap<>();
        if (!playlistIds.isEmpty()) {
            for (Object[] row : playlistItemRepository.countByPlaylistIds(playlistIds)) {
                Long pid = ((Number) row[0]).longValue();
                int cnt = ((Number) row[1]).intValue();
                countMap.put(pid, cnt);
            }
        }

        return playlists.map(playlist -> {
            PlaylistDTO.ListResponse dto = new PlaylistDTO.ListResponse();
            dto.setId(playlist.getId());
            dto.setName(playlist.getName());
            dto.setType(playlist.getType());
            dto.setItemCount(countMap.getOrDefault(playlist.getId(), 0));
            dto.setCreatedAt(playlist.getCreatedAt());
            return dto;
        });
    }

    /**
     * 创建播表
     */
    @Transactional
    public PlaylistDTO.DetailResponse create(PlaylistDTO.CreateRequest request) {
        if (!StringUtils.hasText(request.getName())) {
            throw new BizException("播表名称不能为空");
        }
        String type = StringUtils.hasText(request.getType()) ? request.getType() : "video";
        if (!PLAYLIST_TYPES.contains(type)) {
            throw new BizException("播表类型不合法");
        }

        Playlist playlist = new Playlist();
        playlist.setName(request.getName().trim());
        playlist.setType(type);
        playlist = playlistRepository.save(playlist);

        saveItems(playlist.getId(), type, request.getItems());
        return getDetail(playlist.getId());
    }

    /**
     * 获取播表详情（含播表项 + 媒体信息，批量查询避免 N+1）
     */
    public PlaylistDTO.DetailResponse getDetail(Long id) {
        Playlist playlist = playlistRepository.findById(id)
                .orElseThrow(() -> new BizException("播表不存在"));

        List<PlaylistItem> items = playlistItemRepository.findByPlaylistIdOrderBySortOrderAsc(id);

        Set<Long> materialIds = items.stream()
                .map(PlaylistItem::getMaterialId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, Material> materialMap = materialIds.isEmpty()
                ? Collections.emptyMap()
                : materialRepository.findAllById(materialIds).stream()
                        .collect(Collectors.toMap(Material::getId, Function.identity()));

        PlaylistDTO.DetailResponse dto = new PlaylistDTO.DetailResponse();
        dto.setId(playlist.getId());
        dto.setName(playlist.getName());
        dto.setType(playlist.getType());
        dto.setCreatedAt(playlist.getCreatedAt());

        List<PlaylistDTO.ItemDetail> itemDetails = items.stream().map(item -> {
            PlaylistDTO.ItemDetail detail = new PlaylistDTO.ItemDetail();
            detail.setId(item.getId());
            detail.setMaterialId(item.getMaterialId());
            detail.setSortOrder(item.getSortOrder());
            detail.setDuration(item.getDuration());

            Material material = materialMap.get(item.getMaterialId());
            if (material != null) {
                detail.setMaterialTitle(material.getTitle());
                detail.setMaterialType(material.getType());
                detail.setMaterialFilePath(material.getFilePath());
                detail.setMaterialThumbnail(material.getThumbnail());
                detail.setMaterialDuration(material.getDuration());
            }
            return detail;
        }).collect(Collectors.toList());

        dto.setItems(itemDetails);
        return dto;
    }

    /**
     * 更新播表（播表项全量替换：先删后增）
     */
    @Transactional
    public PlaylistDTO.DetailResponse update(Long id, PlaylistDTO.UpdateRequest request) {
        Playlist playlist = playlistRepository.findById(id)
                .orElseThrow(() -> new BizException("播表不存在"));

        if (StringUtils.hasText(request.getName())) {
            playlist.setName(request.getName().trim());
        }
        if (StringUtils.hasText(request.getType())) {
            if (!PLAYLIST_TYPES.contains(request.getType())) {
                throw new BizException("播表类型不合法");
            }
            playlist.setType(request.getType());
        }
        playlistRepository.save(playlist);

        if (request.getItems() != null) {
            playlistItemRepository.deleteByPlaylistId(id);
            saveItems(id, playlist.getType(), request.getItems());
        } else {
            // 若仅切换了类型而未传 items，校验现有素材与新类型是否兼容
            List<PlaylistItem> existing = playlistItemRepository.findByPlaylistIdOrderBySortOrderAsc(id);
            validateExistingCompatibility(playlist.getType(), existing);
        }

        eventPublisher.publishEvent(PlanChangedEvent.all());
        return getDetail(id);
    }

    /**
     * 删除播表
     */
    @Transactional
    public void delete(Long id) {
        if (!playlistRepository.existsById(id)) {
            throw new BizException("播表不存在");
        }
        eventPublisher.publishEvent(new ResourceDeleteCheckEvent("playlist", id));
        playlistItemRepository.deleteByPlaylistId(id);
        playlistRepository.deleteById(id);
    }

    @EventListener
    public void onResourceDeleteCheck(ResourceDeleteCheckEvent event) {
        if ("material".equals(event.resourceType()) && playlistItemRepository.existsByMaterialId(event.resourceId())) {
            throw new BizException(400, "该素材正被播表引用，请先从播表中移除");
        }
    }

    private void saveItems(Long playlistId, String playlistType, List<PlaylistDTO.ItemRequest> itemRequests) {
        if (itemRequests == null || itemRequests.isEmpty()) {
            return;
        }
        Set<Long> materialIds = itemRequests.stream()
                .map(PlaylistDTO.ItemRequest::getMaterialId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, Material> materialMap = materialIds.isEmpty()
                ? Collections.emptyMap()
                : materialRepository.findAllById(materialIds).stream()
                        .collect(Collectors.toMap(Material::getId, Function.identity()));

        List<PlaylistItem> items = new ArrayList<>();
        int order = 0;
        for (PlaylistDTO.ItemRequest itemReq : itemRequests) {
            if (itemReq.getMaterialId() == null) {
                continue;
            }
            Material material = materialMap.get(itemReq.getMaterialId());
            if (material == null) {
                throw new BizException("引用的素材不存在: " + itemReq.getMaterialId());
            }
            if (!isMaterialCompatible(playlistType, material.getType())) {
                throw new BizException(String.format("播表类型为 %s，不能添加 %s 类型素材", playlistType, material.getType()));
            }
            PlaylistItem item = new PlaylistItem();
            item.setPlaylistId(playlistId);
            item.setMaterialId(itemReq.getMaterialId());
            item.setSortOrder(itemReq.getSortOrder() != null ? itemReq.getSortOrder() : order);
            item.setDuration(itemReq.getDuration());
            items.add(item);
            order++;
        }
        playlistItemRepository.saveAll(items);
    }

    private void validateExistingCompatibility(String playlistType, List<PlaylistItem> existing) {
        if (existing.isEmpty()) {
            return;
        }
        Set<Long> materialIds = existing.stream()
                .map(PlaylistItem::getMaterialId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (materialIds.isEmpty()) {
            return;
        }
        for (Material m : materialRepository.findAllById(materialIds)) {
            if (!isMaterialCompatible(playlistType, m.getType())) {
                throw new BizException(String.format("播表内仍包含不兼容的 %s 素材，请先调整播表项", m.getType()));
            }
        }
    }

    private boolean isMaterialCompatible(String playlistType, String materialType) {
        return switch (playlistType) {
            case "video" -> "video".equals(materialType) || "image".equals(materialType);
            case "image" -> "image".equals(materialType);
            case "text" -> "text".equals(materialType);
            default -> false;
        };
    }
}
