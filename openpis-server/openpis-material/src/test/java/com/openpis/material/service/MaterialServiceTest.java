package com.openpis.material.service;

import com.openpis.common.config.FileStorageConfig;
import com.openpis.common.event.ResourceDeleteCheckEvent;
import com.openpis.common.exception.BizException;
import com.openpis.material.entity.Material;
import com.openpis.material.repository.MaterialRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MaterialServiceTest {

    @TempDir
    Path tempDir;

    @Mock
    private MaterialRepository materialRepository;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    private MaterialService materialService;

    @BeforeEach
    void setUp() {
        FileStorageConfig config = new FileStorageConfig();
        config.getUpload().setPath(tempDir.toString());
        config.getAccess().setUrl("http://localhost:8080/uploads");
        materialService = new MaterialService(materialRepository, config, eventPublisher);
    }

    @Test
    void shouldRejectUnsupportedExtension() {
        MockMultipartFile badFile = new MockMultipartFile(
                "file", "malware.exe", "application/octet-stream", new byte[]{1, 2, 3});
        BizException ex = assertThrows(BizException.class,
                () -> materialService.upload(badFile, null, null));
        assertTrue(ex.getMessage().contains("不支持的文件类型"));
    }

    @Test
    void shouldFallbackWhenWebpThumbnailCannotBeGenerated() {
        MockMultipartFile webp = new MockMultipartFile(
                "file", "banner.webp", "image/webp", new byte[]{0x52, 0x49, 0x46, 0x46});
        when(materialRepository.save(any(Material.class))).thenAnswer(inv -> {
            Material m = inv.getArgument(0);
            m.setId(1L);
            return m;
        });

        Material saved = materialService.upload(webp, "WebP 横幅", null);

        assertEquals("image", saved.getType());
        assertEquals(saved.getFilePath(), saved.getThumbnail());
        assertTrue(Files.exists(tempDir.resolve(saved.getFilePath())));
    }

    @Test
    void shouldCleanupDiskFileIfDatabaseSaveFails() throws Exception {
        MockMultipartFile txt = new MockMultipartFile(
                "file", "notice.txt", "text/plain", "紧急通知".getBytes());
        when(materialRepository.save(any(Material.class))).thenThrow(new RuntimeException("DB write failed"));

        assertThrows(RuntimeException.class, () -> materialService.upload(txt, null, null));

        Path textDir = tempDir.resolve("materials/text");
        assertTrue(Files.exists(textDir));
        try (var stream = Files.list(textDir)) {
            assertEquals(0, stream.count());
        }
    }

    @Test
    void shouldPublishReferenceCheckEventBeforeDeleting() {
        Material m = new Material();
        m.setId(7L);
        m.setFilePath("materials/text/a.txt");
        when(materialRepository.findById(7L)).thenReturn(Optional.of(m));
        doThrow(new BizException(400, "该素材正被播表引用"))
                .when(eventPublisher).publishEvent(any(ResourceDeleteCheckEvent.class));

        assertThrows(BizException.class, () -> materialService.delete(7L));
        verify(materialRepository, never()).delete(any());

        ArgumentCaptor<ResourceDeleteCheckEvent> captor = ArgumentCaptor.forClass(ResourceDeleteCheckEvent.class);
        verify(eventPublisher).publishEvent(captor.capture());
        assertEquals("material", captor.getValue().resourceType());
        assertEquals(7L, captor.getValue().resourceId());
    }
}
