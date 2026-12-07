package com.openpis.admin.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.openpis.common.config.FileStorageConfig;
import com.openpis.layout.entity.Layout;
import com.openpis.layout.repository.LayoutRepository;
import com.openpis.material.entity.Material;
import com.openpis.material.repository.MaterialRepository;
import com.openpis.plan.entity.Plan;
import com.openpis.plan.repository.PlanRepository;
import com.openpis.player.entity.Device;
import com.openpis.player.repository.DeviceRepository;
import com.openpis.player.repository.PlayLogRepository;
import com.openpis.playlist.entity.Playlist;
import com.openpis.playlist.repository.PlaylistItemRepository;
import com.openpis.playlist.repository.PlaylistRepository;
import com.openpis.program.entity.Program;
import com.openpis.program.repository.ProgramRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.DefaultApplicationArguments;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RailTransitDemoSeederTest {

    @TempDir
    Path tempDir;

    @Mock
    private MaterialRepository materialRepository;
    @Mock
    private PlaylistRepository playlistRepository;
    @Mock
    private PlaylistItemRepository playlistItemRepository;
    @Mock
    private LayoutRepository layoutRepository;
    @Mock
    private ProgramRepository programRepository;
    @Mock
    private PlanRepository planRepository;
    @Mock
    private DeviceRepository deviceRepository;
    @Mock
    private PlayLogRepository playLogRepository;

    private RailTransitDemoSeeder seeder;

    @BeforeEach
    void setUp() {
        FileStorageConfig config = new FileStorageConfig();
        config.getUpload().setPath(tempDir.toString());
        seeder = new RailTransitDemoSeeder(
                materialRepository, playlistRepository, playlistItemRepository,
                layoutRepository, programRepository, planRepository,
                deviceRepository, playLogRepository, config, new ObjectMapper()
        );
    }

    @Test
    void shouldSkipWhenDataAlreadyExists() throws Exception {
        when(materialRepository.count()).thenReturn(2L);

        seeder.run(new DefaultApplicationArguments());

        verify(materialRepository, never()).save(any());
        verify(planRepository, never()).save(any());
    }

    @Test
    void shouldSeedFilesAndDomainEntitiesWhenEmpty() throws Exception {
        when(materialRepository.count()).thenReturn(0L);
        when(layoutRepository.count()).thenReturn(0L);
        when(planRepository.count()).thenReturn(0L);

        AtomicLong idGen = new AtomicLong(1);
        when(materialRepository.save(any(Material.class))).thenAnswer(inv -> {
            Material m = inv.getArgument(0);
            m.setId(idGen.getAndIncrement());
            return m;
        });
        when(playlistRepository.save(any(Playlist.class))).thenAnswer(inv -> {
            Playlist p = inv.getArgument(0);
            p.setId(idGen.getAndIncrement());
            return p;
        });
        when(layoutRepository.save(any(Layout.class))).thenAnswer(inv -> {
            Layout l = inv.getArgument(0);
            l.setId(idGen.getAndIncrement());
            return l;
        });
        when(programRepository.save(any(Program.class))).thenAnswer(inv -> {
            Program p = inv.getArgument(0);
            p.setId(idGen.getAndIncrement());
            return p;
        });
        when(deviceRepository.save(any(Device.class))).thenAnswer(inv -> {
            Device d = inv.getArgument(0);
            d.setId(idGen.getAndIncrement());
            return d;
        });

        seeder.run(new DefaultApplicationArguments());

        assertTrue(Files.exists(tempDir.resolve("materials/image/demo_line1_welcome.png")));
        assertTrue(Files.exists(tempDir.resolve("materials/text/demo_station_notice.txt")));

        verify(materialRepository, times(4)).save(any(Material.class));
        verify(playlistRepository, times(2)).save(any(Playlist.class));
        verify(playlistItemRepository, times(4)).save(any());
        verify(layoutRepository, times(2)).save(any(Layout.class));
        verify(programRepository, times(2)).save(any(Program.class));
        verify(planRepository, times(2)).save(any(Plan.class));
        verify(deviceRepository, times(4)).save(any(Device.class));
        verify(playLogRepository, times(1)).saveAll(anyList());
    }
}
