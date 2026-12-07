package com.openpis.material.service;

import com.openpis.common.config.FileStorageConfig;
import com.openpis.common.event.ResourceDeleteCheckEvent;
import com.openpis.common.exception.BizException;
import com.openpis.common.util.PageUtils;
import com.openpis.material.dto.MaterialUpdateRequest;
import com.openpis.material.entity.Material;
import com.openpis.material.repository.MaterialRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.coobird.thumbnailator.Thumbnails;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class MaterialService {

    private final MaterialRepository materialRepository;
    private final FileStorageConfig fileStorageConfig;
    private final ApplicationEventPublisher eventPublisher;

    private static final long MAX_IMAGE_SIZE = 10L * 1024 * 1024;   // 10MB
    private static final long MAX_VIDEO_SIZE = 200L * 1024 * 1024;  // 200MB
    private static final long MAX_TEXT_SIZE = 1L * 1024 * 1024;     // 1MB
    private static final long MAX_THUMB_SIZE = 2L * 1024 * 1024;    // 2MB
    private static final Set<String> THUMB_EXTENSIONS = Set.of("jpg", "jpeg", "png", "webp");

    public Material upload(MultipartFile file, String description, Integer duration) {
        return upload(file, description, duration, null);
    }

    @Transactional
    public Material upload(MultipartFile file, String description, Integer duration, MultipartFile thumbnailFile) {
        if (file == null || file.isEmpty()) {
            throw new BizException("文件不能为空");
        }
        String sanitizedName = sanitizeFilename(file.getOriginalFilename());
        if (!StringUtils.hasText(sanitizedName)) {
            throw new BizException("文件名不能为空");
        }

        String type = determineType(sanitizedName);
        validateSize(file, type);

        String extension = getExtension(sanitizedName).toLowerCase();
        String baseUuid = UUID.randomUUID().toString().replace("-", "");
        String newFileName = baseUuid + "." + extension;
        String relativeDir = "materials/" + type + "/";

        List<Path> writtenFiles = new ArrayList<>();
        try {
            Path dirPath = Paths.get(fileStorageConfig.getUpload().getPath(), relativeDir).toAbsolutePath().normalize();
            Files.createDirectories(dirPath);

            Path filePath = dirPath.resolve(newFileName);
            file.transferTo(filePath.toFile());
            writtenFiles.add(filePath);

            Material material = new Material();
            material.setTitle(truncateTitle(sanitizedName));
            material.setType(type);
            material.setFilePath(relativeDir + newFileName);
            material.setDescription(description);
            material.setStatus(1);

            if ("image".equals(type)) {
                String thumbnailName = "thumb_" + newFileName;
                Path thumbnailPath = dirPath.resolve(thumbnailName);
                try {
                    Thumbnails.of(filePath.toFile())
                            .size(300, 300)
                            .keepAspectRatio(true)
                            .toFile(thumbnailPath.toFile());
                    writtenFiles.add(thumbnailPath);
                    material.setThumbnail(relativeDir + thumbnailName);
                } catch (Exception e) {
                    // 标准 JDK ImageIO 默认不支持 WebP 等格式，降级为使用原图路径作为缩略图
                    log.warn("生成图片缩略图失败（已降级使用原图）: file={}, err={}", sanitizedName, e.getMessage());
                    deleteFilesQuietly(List.of(thumbnailPath));
                    material.setThumbnail(relativeDir + newFileName);
                }
                material.setDuration(0);
            } else if ("video".equals(type)) {
                material.setDuration(duration != null && duration > 0 ? duration : 0);
                if (thumbnailFile != null && !thumbnailFile.isEmpty()) {
                    String thumbRelative = saveVideoThumbnail(thumbnailFile, dirPath, relativeDir, baseUuid, writtenFiles);
                    material.setThumbnail(thumbRelative);
                }
            } else {
                material.setDuration(0);
            }

            return materialRepository.save(material);
        } catch (BizException e) {
            deleteFilesQuietly(writtenFiles);
            throw e;
        } catch (IOException e) {
            deleteFilesQuietly(writtenFiles);
            throw new BizException("文件保存失败: " + e.getMessage());
        } catch (RuntimeException e) {
            deleteFilesQuietly(writtenFiles);
            throw e;
        }
    }

    public Page<Material> list(int page, int size, String type, String keyword) {
        Pageable pageable = PageUtils.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));

        if (StringUtils.hasText(type) && StringUtils.hasText(keyword)) {
            return materialRepository.findByTypeAndTitleContainingIgnoreCase(type, keyword, pageable);
        } else if (StringUtils.hasText(type)) {
            return materialRepository.findByType(type, pageable);
        } else if (StringUtils.hasText(keyword)) {
            return materialRepository.findByTitleContainingIgnoreCase(keyword, pageable);
        }
        return materialRepository.findAll(pageable);
    }

    public Optional<Material> findById(Long id) {
        return materialRepository.findById(id);
    }

    @Transactional
    public Material update(Long id, MaterialUpdateRequest request) {
        Material material = materialRepository.findById(id)
                .orElseThrow(() -> new BizException("媒体不存在"));

        if (StringUtils.hasText(request.getTitle())) {
            material.setTitle(truncateTitle(request.getTitle().trim()));
        }
        if (request.getDescription() != null) {
            material.setDescription(request.getDescription());
        }
        if (request.getDuration() != null && request.getDuration() >= 0) {
            material.setDuration(request.getDuration());
        }
        return materialRepository.save(material);
    }

    @Transactional
    public void delete(Long id) {
        Material material = materialRepository.findById(id)
                .orElseThrow(() -> new BizException("媒体不存在"));

        // 先检查下游播表引用，若被引用会直接抛出 BizException 阻止删除
        eventPublisher.publishEvent(new ResourceDeleteCheckEvent("material", id));

        List<Path> filesToDelete = new ArrayList<>();
        Path uploadRoot = Paths.get(fileStorageConfig.getUpload().getPath()).toAbsolutePath().normalize();
        if (StringUtils.hasText(material.getFilePath())) {
            filesToDelete.add(uploadRoot.resolve(material.getFilePath()).normalize());
        }
        if (StringUtils.hasText(material.getThumbnail())) {
            filesToDelete.add(uploadRoot.resolve(material.getThumbnail()).normalize());
        }

        materialRepository.delete(material);

        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    deleteFilesQuietly(filesToDelete);
                }
            });
        } else {
            deleteFilesQuietly(filesToDelete);
        }
    }

    private String saveVideoThumbnail(MultipartFile thumbnailFile, Path dirPath, String relativeDir,
                                      String baseUuid, List<Path> writtenFiles) throws IOException {
        if (thumbnailFile.getSize() > MAX_THUMB_SIZE) {
            throw new BizException("视频封面大小不能超过 2MB");
        }
        String thumbName = sanitizeFilename(thumbnailFile.getOriginalFilename());
        String thumbExt = getExtension(thumbName).toLowerCase();
        if (!THUMB_EXTENSIONS.contains(thumbExt)) {
            thumbExt = "jpg";
        }
        String storedThumbName = "thumb_" + baseUuid + "." + thumbExt;
        Path thumbPath = dirPath.resolve(storedThumbName);
        thumbnailFile.transferTo(thumbPath.toFile());
        writtenFiles.add(thumbPath);
        return relativeDir + storedThumbName;
    }

    private void deleteFilesQuietly(List<Path> paths) {
        for (Path p : paths) {
            try {
                Files.deleteIfExists(p);
            } catch (IOException e) {
                log.warn("清理磁盘文件失败: path={}, err={}", p, e.getMessage());
            }
        }
    }

    private String sanitizeFilename(String filename) {
        if (filename == null) {
            return "";
        }
        String normalized = filename.replace('\\', '/');
        int idx = normalized.lastIndexOf('/');
        return (idx >= 0 ? normalized.substring(idx + 1) : normalized).trim();
    }

    private String truncateTitle(String title) {
        return title.length() > 255 ? title.substring(0, 255) : title;
    }

    private String determineType(String filename) {
        String ext = getExtension(filename).toLowerCase();
        return switch (ext) {
            case "jpg", "jpeg", "png", "gif", "bmp", "webp" -> "image";
            case "mp4", "avi", "mov", "mkv", "flv" -> "video";
            case "txt" -> "text";
            default -> throw new BizException("不支持的文件类型: " + ext);
        };
    }

    private void validateSize(MultipartFile file, String type) {
        long size = file.getSize();
        switch (type) {
            case "image" -> {
                if (size > MAX_IMAGE_SIZE) throw new BizException("图片大小不能超过 10MB");
            }
            case "video" -> {
                if (size > MAX_VIDEO_SIZE) throw new BizException("视频大小不能超过 200MB");
            }
            case "text" -> {
                if (size > MAX_TEXT_SIZE) throw new BizException("文本大小不能超过 1MB");
            }
        }
    }

    private String getExtension(String filename) {
        int dotIndex = filename.lastIndexOf('.');
        return dotIndex == -1 ? "" : filename.substring(dotIndex + 1);
    }
}
