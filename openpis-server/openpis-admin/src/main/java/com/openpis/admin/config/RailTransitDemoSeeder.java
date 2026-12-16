package com.openpis.admin.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.openpis.common.config.FileStorageConfig;
import com.openpis.layout.dto.LayoutDTO;
import com.openpis.layout.entity.Layout;
import com.openpis.layout.repository.LayoutRepository;
import com.openpis.material.entity.Material;
import com.openpis.material.repository.MaterialRepository;
import com.openpis.plan.dto.PlanDTO;
import com.openpis.plan.entity.Plan;
import com.openpis.plan.repository.PlanRepository;
import com.openpis.player.entity.Device;
import com.openpis.player.entity.PlayLog;
import com.openpis.player.repository.DeviceRepository;
import com.openpis.player.repository.PlayLogRepository;
import com.openpis.playlist.entity.Playlist;
import com.openpis.playlist.entity.PlaylistItem;
import com.openpis.playlist.repository.PlaylistItemRepository;
import com.openpis.playlist.repository.PlaylistRepository;
import com.openpis.program.dto.ProgramDTO;
import com.openpis.program.entity.Program;
import com.openpis.program.repository.ProgramRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.geom.AffineTransform;
import java.awt.geom.Arc2D;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

/**
 * 轨道交通演示数据初始化器（幂等）：
 * 当业务表为空且 openpis.demo-seed.enabled=true 时，自动生成一组轨交站台/车载演示资产、排期计划、终端与近 7 日播放日志，
 * 做到开箱即演示 OCC 驾驶舱、多区播放器与报表可视化。
 */
@Slf4j
@Component
@Order(100)
@ConditionalOnProperty(prefix = "openpis.demo-seed", name = "enabled", havingValue = "true")
@RequiredArgsConstructor
public class RailTransitDemoSeeder implements ApplicationRunner {

    private final MaterialRepository materialRepository;
    private final PlaylistRepository playlistRepository;
    private final PlaylistItemRepository playlistItemRepository;
    private final LayoutRepository layoutRepository;
    private final ProgramRepository programRepository;
    private final PlanRepository planRepository;
    private final DeviceRepository deviceRepository;
    private final PlayLogRepository playLogRepository;
    private final FileStorageConfig fileStorageConfig;
    private final ObjectMapper objectMapper;

    private static final byte[] FALLBACK_PNG = Base64.getDecoder().decode(
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNk+M9QDwADhgGAWjR9awAAAABJRU5ErkJggg==");

    @Override
    @Transactional
    public void run(ApplicationArguments args) throws Exception {
        if (materialRepository.count() > 0 || layoutRepository.count() > 0 || planRepository.count() > 0) {
            return;
        }

        log.info("检测到空白业务库，开始初始化轨道交通演示数据...");

        Path uploadRoot = Paths.get(fileStorageConfig.getUpload().getPath()).toAbsolutePath().normalize();
        Path imgDir = uploadRoot.resolve("materials/image");
        Path txtDir = uploadRoot.resolve("materials/text");
        Files.createDirectories(imgDir);
        Files.createDirectories(txtDir);

        // 1. 生成演示图片与字幕文本文件
        writeSlideImage(imgDir.resolve("demo_line1_welcome.png"), imgDir.resolve("thumb_demo_line1_welcome.png"),
                "METRO LINE 1 · OCC PIS", "1号线 · 人民广场站 乘客信息导乘系统",
                new Color(15, 23, 42), new Color(37, 99, 235));
        writeSlideImage(imgDir.resolve("demo_transfer_guide.png"), imgDir.resolve("thumb_demo_transfer_guide.png"),
                "TRANSFER & SAFETY NOTICE", "换乘引导：换乘 2号线 / 8号线 请经由站厅中部通道",
                new Color(17, 24, 39), new Color(16, 185, 129));

        String notice1 = "欢迎乘坐地铁 1 号线！开往富锦路方向列车即将进站，请站在安全黄线内侧排队候车，先下后上。";
        String notice2 = "【文明乘车提示】车厢内请勿饮食，请主动为老弱病残孕乘客让座；如需帮助请联系车站工作人员。";
        Files.writeString(txtDir.resolve("demo_station_notice.txt"), notice1, StandardCharsets.UTF_8);
        Files.writeString(txtDir.resolve("demo_safety_tip.txt"), notice2, StandardCharsets.UTF_8);

        // 2. 创建素材记录
        Material img1 = saveMaterial("1号线站台导乘主视觉.png", "image",
                "materials/image/demo_line1_welcome.png", "materials/image/thumb_demo_line1_welcome.png",
                0, "1号线站台屏主视觉宣传图");
        Material img2 = saveMaterial("站厅换乘指引海报.png", "image",
                "materials/image/demo_transfer_guide.png", "materials/image/thumb_demo_transfer_guide.png",
                0, "站内多线换乘方向指引");
        Material txt1 = saveMaterial("列车进站引导字幕.txt", "text",
                "materials/text/demo_station_notice.txt", null, 0, notice1);
        Material txt2 = saveMaterial("文明乘车安全提示.txt", "text",
                "materials/text/demo_safety_tip.txt", null, 0, notice2);

        // 3. 创建播表与明细
        Playlist imagePlaylist = new Playlist();
        imagePlaylist.setName("1号线站台主视觉轮播表");
        imagePlaylist.setType("image");
        imagePlaylist = playlistRepository.save(imagePlaylist);
        savePlaylistItem(imagePlaylist.getId(), img1.getId(), 0, 12);
        savePlaylistItem(imagePlaylist.getId(), img2.getId(), 1, 12);

        Playlist textPlaylist = new Playlist();
        textPlaylist.setName("1号线站台滚动字幕播表");
        textPlaylist.setType("text");
        textPlaylist = playlistRepository.save(textPlaylist);
        savePlaylistItem(textPlaylist.getId(), txt1.getId(), 0, 20);
        savePlaylistItem(textPlaylist.getId(), txt2.getId(), 1, 20);

        // 4. 创建布局（站台三区标准版面 & 车载条形屏）
        List<LayoutDTO.ModuleConfig> threeZone = List.of(
                module("m1", "主视觉导乘区", "image", 0, 0, 1360, 920, 1),
                module("m2", "右侧换乘海报区", "image", 1360, 0, 560, 920, 2),
                module("m3", "底部滚动字幕区", "text", 0, 920, 1920, 160, 3)
        );
        Layout stationLayout = new Layout();
        stationLayout.setName("站台标准三区版面");
        stationLayout.setResolution("1920x1080");
        stationLayout.setWidth(1920);
        stationLayout.setHeight(1080);
        stationLayout.setModules(objectMapper.writeValueAsString(threeZone));
        stationLayout = layoutRepository.save(stationLayout);

        List<LayoutDTO.ModuleConfig> barModules = List.of(
                module("m1", "线路图导乘区", "image", 0, 0, 1440, 360, 1),
                module("m2", "到站提示字幕区", "text", 1440, 0, 480, 360, 2)
        );
        Layout barLayout = new Layout();
        barLayout.setName("车载导乘条形屏");
        barLayout.setResolution("1920x360");
        barLayout.setWidth(1920);
        barLayout.setHeight(360);
        barLayout.setModules(objectMapper.writeValueAsString(barModules));
        barLayout = layoutRepository.save(barLayout);

        // 5. 创建栏目（日常垫播 + 高峰插播）
        List<ProgramDTO.BindingRequest> bindings = List.of(
                binding("m1", imagePlaylist.getId()),
                binding("m2", imagePlaylist.getId()),
                binding("m3", textPlaylist.getId())
        );
        Program dailyProgram = new Program();
        dailyProgram.setName("1号线日常常态垫播栏目");
        dailyProgram.setLayoutId(stationLayout.getId());
        dailyProgram.setPlayType("loop");
        dailyProgram.setModulePlaylists(objectMapper.writeValueAsString(bindings));
        dailyProgram = programRepository.save(dailyProgram);

        Program peakProgram = new Program();
        peakProgram.setName("高峰换乘专项插播栏目");
        peakProgram.setLayoutId(stationLayout.getId());
        peakProgram.setPlayType("insert");
        peakProgram.setModulePlaylists(objectMapper.writeValueAsString(bindings));
        peakProgram = programRepository.save(peakProgram);

        // 6. 创建并发布计划
        LocalDate today = LocalDate.now();
        Plan allDayPlan = new Plan();
        allDayPlan.setName("全线日常全天候垫播计划");
        allDayPlan.setPlanType("daily");
        allDayPlan.setTargetScope("ALL");
        allDayPlan.setStartDate(today.minusDays(1));
        allDayPlan.setEndDate(today.plusDays(30));
        allDayPlan.setStatus(1);
        allDayPlan.setSchedule(objectMapper.writeValueAsString(singleSlot(dailyProgram.getId(), "00:00", "23:59")));
        planRepository.save(allDayPlan);

        Plan peakPlan = new Plan();
        peakPlan.setName("1号线晚高峰加强引导计划");
        peakPlan.setPlanType("daily");
        peakPlan.setTargetScope("LINE");
        peakPlan.setTargetValue("1号线");
        peakPlan.setStartDate(today.minusDays(1));
        peakPlan.setEndDate(today.plusDays(30));
        peakPlan.setStatus(1);
        peakPlan.setSchedule(objectMapper.writeValueAsString(singleSlot(peakProgram.getId(), "17:00", "20:00")));
        planRepository.save(peakPlan);

        // 7. 预登记 4 台典型轨交终端
        Device dev1 = saveDevice("LINE1-P01", "1号线人民广场站上行站台屏", "1号线", "人民广场站", "站台屏");
        Device dev2 = saveDevice("LINE1-P02", "1号线徐家汇站下行站台屏", "1号线", "徐家汇站", "站台屏");
        Device dev3 = saveDevice("LINE1-H01", "1号线人民广场站东厅导向屏", "1号线", "人民广场站", "站厅屏");
        Device dev4 = saveDevice("LINE2-T01", "2号线02A05次列车车载屏", "2号线", "静安寺站", "车载屏");

        // 8. 生成近 7 日仿真播放日志，使报表和态势图开箱可见
        List<PlayLog> logs = new ArrayList<>();
        List<Device> devices = List.of(dev1, dev2, dev3, dev4);
        List<Material> materials = List.of(img1, img2, txt1, txt2);
        for (int dayOffset = 6; dayOffset >= 0; dayOffset--) {
            LocalDate d = today.minusDays(dayOffset);
            int countForDay = 4 + (6 - dayOffset);
            for (int k = 0; k < countForDay; k++) {
                PlayLog pl = new PlayLog();
                pl.setDeviceId(devices.get(k % devices.size()).getId());
                pl.setProgramId((k % 5 == 0) ? peakProgram.getId() : dailyProgram.getId());
                pl.setMaterialId(materials.get(k % materials.size()).getId());
                LocalDateTime start = d.atTime(8 + (k % 10), (k * 7) % 60);
                pl.setStartedAt(start);
                pl.setEndedAt(start.plusSeconds(15));
                logs.add(pl);
            }
        }
        playLogRepository.saveAll(logs);

        log.info("轨道交通演示数据初始化完成（4 素材、2 播表、2 布局、2 栏目、2 计划、4 终端、{} 条日志）", logs.size());
    }

    private Material saveMaterial(String title, String type, String filePath, String thumb,
                                  int duration, String desc) {
        Material m = new Material();
        m.setTitle(title);
        m.setType(type);
        m.setFilePath(filePath);
        m.setThumbnail(thumb);
        m.setDuration(duration);
        m.setDescription(desc);
        m.setStatus(1);
        return materialRepository.save(m);
    }

    private void savePlaylistItem(Long playlistId, Long materialId, int order, int duration) {
        PlaylistItem item = new PlaylistItem();
        item.setPlaylistId(playlistId);
        item.setMaterialId(materialId);
        item.setSortOrder(order);
        item.setDuration(duration);
        playlistItemRepository.save(item);
    }

    private LayoutDTO.ModuleConfig module(String id, String name, String type,
                                          double x, double y, double w, double h, int z) {
        LayoutDTO.ModuleConfig mod = new LayoutDTO.ModuleConfig();
        mod.setId(id);
        mod.setName(name);
        mod.setType(type);
        mod.setX(x);
        mod.setY(y);
        mod.setW(w);
        mod.setH(h);
        mod.setZIndex(z);
        return mod;
    }

    private ProgramDTO.BindingRequest binding(String moduleId, Long playlistId) {
        ProgramDTO.BindingRequest b = new ProgramDTO.BindingRequest();
        b.setModuleId(moduleId);
        b.setPlaylistId(playlistId);
        return b;
    }

    private PlanDTO.Schedule singleSlot(Long programId, String start, String end) {
        PlanDTO.ScheduleItem item = new PlanDTO.ScheduleItem();
        item.setProgramId(programId);
        item.setStartTime(start);
        item.setEndTime(end);
        item.setCrossMidnight(false);
        PlanDTO.Schedule schedule = new PlanDTO.Schedule();
        schedule.setItems(List.of(item));
        return schedule;
    }

    private Device saveDevice(String code, String name, String lineName, String stationName, String groupTag) {
        Device d = new Device();
        d.setCode(code);
        d.setName(name);
        d.setLineName(lineName);
        d.setStationName(stationName);
        d.setGroupTag(groupTag);
        d.setStatus("offline");
        return deviceRepository.save(d);
    }

    private void writeSlideImage(Path fullPath, Path thumbPath, String header, String subtitle,
                                 Color bgColor, Color accentColor) throws IOException {
        try {
            System.setProperty("java.awt.headless", "true");
            BufferedImage image = new BufferedImage(1280, 720, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = image.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            GradientPaint gp = new GradientPaint(0, 0, bgColor, 1280, 720, accentColor.darker().darker());
            g.setPaint(gp);
            g.fillRect(0, 0, 1280, 720);

            g.setColor(accentColor);
            g.fillRect(72, 160, 12, 140);

            g.setColor(new Color(226, 232, 240));
            g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 28));
            g.drawString(header, 108, 200);

            g.setColor(Color.WHITE);
            g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 44));
            g.drawString(subtitle, 108, 272);

            g.setColor(new Color(148, 163, 184));
            g.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 22));
            g.drawString("OPENPIS OCC REAL-TIME DISPATCH · SAFE & PUNCTUAL", 108, 630);

            // 右上角嵌入「云轨牡丹 · 盾构旋花徽」官方深色徽章
            g.setColor(new Color(11, 18, 32, 220));
            g.fill(new RoundRectangle2D.Double(1040, 56, 168, 168, 28, 28));
            g.setColor(new Color(148, 163, 184, 72));
            g.setStroke(new BasicStroke(2f));
            g.draw(new RoundRectangle2D.Double(1040, 56, 168, 168, 28, 28));
            drawBrandMark(g, 1060, 76, 128);

            g.dispose();

            ImageIO.write(image, "png", fullPath.toFile());

            BufferedImage thumb = new BufferedImage(320, 180, BufferedImage.TYPE_INT_RGB);
            Graphics2D tg = thumb.createGraphics();
            tg.drawImage(image, 0, 0, 320, 180, null);
            tg.dispose();
            ImageIO.write(thumb, "png", thumbPath.toFile());
        } catch (Throwable t) {
            log.warn("使用 Graphics2D 生成演示图失败，降级写入占位 PNG: {}", t.getMessage());
            Files.write(fullPath, FALLBACK_PNG);
            Files.write(thumbPath, FALLBACK_PNG);
        }
    }

    /**
     * 在演示海报上绘制高精「云轨牡丹 · 盾构旋花徽」矢量图形（浅色反白盾构拱门 + 玫红旋转牡丹）
     */
    private void drawBrandMark(Graphics2D g, double x, double y, double size) {
        AffineTransform oldTransform = g.getTransform();
        Stroke oldStroke = g.getStroke();
        Color oldColor = g.getColor();

        try {
            double scale = size / 188.0;
            g.translate(x, y);
            g.scale(scale, scale);
            g.translate(-26.0, -22.0);

            // 1. 构造平底盾构拱门外部轮廓
            Area archArea = new Area(new Ellipse2D.Double(42, 36, 156, 156));
            archArea.add(new Area(new Rectangle2D.Double(42, 114, 156, 72)));
            archArea.add(new Area(new RoundRectangle2D.Double(42, 166, 156, 32, 24, 24)));

            // 2. 镂空同心衬砌隙、水平速度切口、门洞留白与三道透视轨道
            Path2D.Double liningGap = new Path2D.Double();
            liningGap.moveTo(65, 170);
            liningGap.lineTo(65, 114);
            liningGap.append(new Arc2D.Double(65, 59, 110, 110, 180, -180, Arc2D.OPEN), true);
            liningGap.lineTo(175, 170);
            archArea.subtract(new Area(new BasicStroke(8f).createStrokedShape(liningGap)));

            archArea.subtract(new Area(new Rectangle2D.Double(38, 114, 28, 6.5)));
            archArea.subtract(new Area(new Rectangle2D.Double(174, 114, 28, 6.5)));

            Area portalVoid = new Area(new Arc2D.Double(88, 82, 64, 64, 0, 180, Arc2D.CHORD));
            portalVoid.add(new Area(new Rectangle2D.Double(88, 114, 64, 23)));
            archArea.subtract(portalVoid);

            archArea.subtract(new Area(polygon(new double[][]{{89, 134}, {93, 139}, {40, 175}, {40, 165}})));
            archArea.subtract(new Area(polygon(new double[][]{{151, 134}, {147, 139}, {200, 175}, {200, 165}})));
            archArea.subtract(new Area(polygon(new double[][]{{107, 135}, {111.5, 135}, {86, 202}, {78, 202}})));
            archArea.subtract(new Area(polygon(new double[][]{{128.5, 135}, {133, 135}, {162, 202}, {154, 202}})));

            g.setColor(new Color(248, 250, 252));
            g.fill(archArea);

            // 3. 五瓣旋转中空线描牡丹
            Path2D.Double petal = new Path2D.Double();
            petal.moveTo(114.6, 97.5);
            petal.curveTo(110.5, 91.5, 114.0, 84.5, 120.8, 89.2);
            petal.curveTo(127.5, 84.2, 134.8, 89.5, 131.5, 96.1);
            petal.curveTo(129.8, 99.4, 125.5, 102.0, 120.7, 102.8);

            g.setColor(new Color(225, 59, 117));
            g.setStroke(new BasicStroke(3.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            for (int i = 0; i < 5; i++) {
                Shape rotated = AffineTransform.getRotateInstance(Math.toRadians(i * 72.0), 120.0, 108.0)
                        .createTransformedShape(petal);
                g.draw(rotated);
            }
        } finally {
            g.setTransform(oldTransform);
            g.setStroke(oldStroke);
            g.setColor(oldColor);
        }
    }

    private Path2D.Double polygon(double[][] pts) {
        Path2D.Double p = new Path2D.Double();
        p.moveTo(pts[0][0], pts[0][1]);
        for (int i = 1; i < pts.length; i++) {
            p.lineTo(pts[i][0], pts[i][1]);
        }
        p.closePath();
        return p;
    }
}
