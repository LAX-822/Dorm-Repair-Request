package com.dormrepair.service;

import com.dormrepair.common.BusinessException;
import com.dormrepair.dto.RepairAttachmentInfo;
import com.dormrepair.entity.RepairAttachment;
import com.dormrepair.entity.RepairOrder;
import com.dormrepair.mapper.AttachmentMapper;
import com.dormrepair.security.UserPrincipal;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.ImageOutputStream;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * 【代码分类】后端核心业务与智能服务层
 * 【核心功能】工单双阶段（REPORT 故障图 / RESOLVE 完工图）图片附件安全管理服务。
 * 实现：角色与状态阶段权限校验、FOR UPDATE 行锁防并发超限（每阶段最多 5 张）、
 * ImageIO 真实像素解码与防解压炸弹、最长边 1920px 双线性插值重绘压缩及私有目录鉴权读写删。
 */
@Service
public class RepairAttachmentService {
    private static final Logger log = LoggerFactory.getLogger(RepairAttachmentService.class);
    private static final long MAX_UPLOAD_BYTES = 5L * 1024 * 1024;
    private static final long MAX_IMAGE_PIXELS = 25_000_000L;
    private static final int MAX_DIMENSION = 1920;
    private static final int MAX_ATTACHMENTS_PER_ORDER = 5;

    private final AttachmentMapper attachmentMapper;
    private final RepairService repairService;
    private final Path storageDirectory;

    public RepairAttachmentService(AttachmentMapper attachmentMapper,
                                   RepairService repairService,
                                   @Value("${app.upload.directory}") String storageDirectory) {
        this.attachmentMapper = attachmentMapper;
        this.repairService = repairService;
        this.storageDirectory = resolveStorageDirectory(storageDirectory);
    }

    private static Path resolveStorageDirectory(String configured) {
        if ("../.local/uploads".equals(configured) && Files.exists(Path.of("backend", "pom.xml"))) {
            return Path.of(".local", "uploads").toAbsolutePath().normalize();
        }
        return Path.of(configured).toAbsolutePath().normalize();
    }

    @Transactional
    public RepairAttachmentInfo upload(Long orderId, MultipartFile file, UserPrincipal principal) {
        return upload(orderId, file, "REPORT", principal);
    }

    /**
     * 双阶段图片上传主流程：
     * 1. 加行锁校验工单归属权、当前状态与单阶段 3 张数量上限；
     * 2. 通过 ImageIO 像素解码、等比缩放与重编码清除潜在恶意脚本并压缩体积；
     * 3. 写入私有目录并持久化元数据（落库失败时自动清理残留磁盘文件）。
     */
    @Transactional
    public RepairAttachmentInfo upload(Long orderId, MultipartFile file, String requestedStage, UserPrincipal principal) {
        String stage = (requestedStage == null || requestedStage.isBlank())
                ? "REPORT"
                : requestedStage.trim().toUpperCase(Locale.ROOT);
        if ("REPORT".equals(stage)) {
            if (!"STUDENT".equals(principal.getRole())) {
                throw new BusinessException(403, "只有学生可以上传报修图片");
            }
        } else if ("RESOLVE".equals(stage)) {
            if (!"WORKER".equals(principal.getRole())) {
                throw new BusinessException(403, "只有维修人员可以上传完工图片");
            }
        } else {
            throw new BusinessException(400, "图片附件类型无效");
        }

        RepairOrder order = repairService.detail(orderId, principal);
        if ("REPORT".equals(stage) && !"SUBMITTED".equals(order.getStatus())) {
            throw new BusinessException(400, "工单提交后、派单前才可以添加报修图片");
        }
        if ("RESOLVE".equals(stage) && !List.of("ASSIGNED", "PROCESSING", "COMPLETED").contains(order.getStatus())) {
            throw new BusinessException(400, "当前工单状态不允许上传完工图片");
        }
        if (file == null || file.isEmpty()) {
            throw new BusinessException(400, "请选择图片文件");
        }
        if (file.getSize() > MAX_UPLOAD_BYTES) {
            throw new BusinessException(400, "单张图片不能超过 5 MB");
        }
        repairService.lockOrder(orderId);
        if (attachmentMapper.countByOrderAndStage(orderId, stage) >= MAX_ATTACHMENTS_PER_ORDER) {
            throw new BusinessException(400, "REPORT".equals(stage) ? "每张工单最多上传 5 张报修图片" : "每张工单最多上传 5 张完工图片");
        }

        ProcessedImage image = process(file);
        String storageKey = UUID.randomUUID() + (image.png() ? ".png" : ".jpg");
        Path destination = storageDirectory.resolve(storageKey).normalize();
        if (!destination.getParent().equals(storageDirectory)) {
            throw new IllegalStateException("图片存储路径超出配置目录");
        }

        try {
            Files.createDirectories(storageDirectory);
            Files.write(destination, image.bytes());
        } catch (IOException ex) {
            log.error("工单图片保存失败", ex);
            throw new BusinessException(500, "图片保存失败，请稍后重试");
        }

        RepairAttachment attachment = new RepairAttachment();
        attachment.setOrderId(orderId);
        attachment.setUploaderId(principal.getId());
        attachment.setStage(stage);
        attachment.setStorageKey(storageKey);
        attachment.setOriginalName(safeOriginalName(file.getOriginalFilename(), image.png()));
        attachment.setMediaType(image.png() ? "image/png" : "image/jpeg");
        attachment.setFileSize((long) image.bytes().length);
        attachment.setWidth(image.width());
        attachment.setHeight(image.height());
        try {
            attachmentMapper.insert(attachment);
        } catch (DataAccessException ex) {
            try {
                Files.deleteIfExists(destination);
            } catch (IOException cleanupException) {
                log.error("数据库写入失败后清理工单图片失败", cleanupException);
            }
            throw ex;
        }
        return RepairAttachmentInfo.from(attachment);
    }

    public List<RepairAttachmentInfo> list(Long orderId, UserPrincipal principal) {
        repairService.detail(orderId, principal);
        return attachmentMapper.listByOrder(orderId).stream().map(RepairAttachmentInfo::from).toList();
    }

    /** 校验工单访问权限后从私有目录读取图片字节流，禁止直接暴露本地文件路径 */
    public StoredImage read(Long attachmentId, UserPrincipal principal) {
        RepairAttachment attachment = attachmentMapper.findById(attachmentId);
        if (attachment == null) throw new BusinessException(404, "图片附件不存在");
        repairService.detail(attachment.getOrderId(), principal);
        Path file = storageDirectory.resolve(attachment.getStorageKey()).normalize();
        if (!file.getParent().equals(storageDirectory)) {
            throw new IllegalStateException("图片存储路径超出配置目录");
        }
        try {
            return new StoredImage(Files.readAllBytes(file), attachment.getMediaType(), attachment.getOriginalName());
        } catch (IOException ex) {
            log.error("工单图片读取失败，附件ID={}", attachmentId, ex);
            throw new BusinessException(500, "图片暂时无法读取，请联系管理员");
        }
    }

    /** 删除附件：校验上传者/管理员权限与工单状态，先删数据库记录再同步删除磁盘文件 */
    @Transactional
    public void delete(Long attachmentId, UserPrincipal principal) {
        String role = principal.getRole();
        if (!List.of("STUDENT", "WORKER", "ADMIN").contains(role)) {
            throw new BusinessException(403, "没有权限删除工单图片");
        }
        RepairAttachment attachment = attachmentMapper.findById(attachmentId);
        if (attachment == null) {
            throw new BusinessException(404, "图片附件不存在");
        }
        String stage = attachment.getStage() == null ? "REPORT" : attachment.getStage();
        if ("STUDENT".equals(role) && !"REPORT".equals(stage)) {
            throw new BusinessException(403, "学生不能删除维修完工图片");
        }
        if ("WORKER".equals(role) && !"RESOLVE".equals(stage)) {
            throw new BusinessException(403, "维修人员不能删除学生报修图片");
        }
        RepairOrder order = repairService.detail(attachment.getOrderId(), principal);
        if ("REPORT".equals(stage) && !"SUBMITTED".equals(order.getStatus())) {
            throw new BusinessException(400, "工单派单后不能删除报修图片");
        }
        if ("RESOLVE".equals(stage) && !List.of("ASSIGNED", "PROCESSING").contains(order.getStatus()) && !"ADMIN".equals(role)) {
            throw new BusinessException(400, "工单完工后不能删除完工图片");
        }
        repairService.lockOrder(order.getId());
        attachmentMapper.deleteById(attachmentId);
        Path file = storageDirectory.resolve(attachment.getStorageKey()).normalize();
        if (file.getParent().equals(storageDirectory)) {
            try {
                Files.deleteIfExists(file);
            } catch (IOException ex) {
                log.warn("删除工单图片文件失败，附件ID={}", attachmentId, ex);
            }
        }
    }

    private ProcessedImage process(MultipartFile file) {
        try {
            byte[] input = file.getBytes();
            try (ImageInputStream imageInput = ImageIO.createImageInputStream(new ByteArrayInputStream(input))) {
                if (imageInput == null) throw invalidImage();
                Iterator<ImageReader> readers = ImageIO.getImageReaders(imageInput);
                if (!readers.hasNext()) throw invalidImage();
                ImageReader reader = readers.next();
                try {
                    reader.setInput(imageInput, true, true);
                    String format = reader.getFormatName().toLowerCase(Locale.ROOT);
                    boolean png = "png".equals(format);
                    if (!png && !"jpeg".equals(format) && !"jpg".equals(format)) {
                        throw new BusinessException(400, "仅支持真实 JPEG 或 PNG 图片");
                    }
                    int width = reader.getWidth(0);
                    int height = reader.getHeight(0);
                    if (width < 1 || height < 1 || (long) width * height > MAX_IMAGE_PIXELS) {
                        throw new BusinessException(400, "图片尺寸无效或过大");
                    }
                    BufferedImage decoded = reader.read(0);
                    if (decoded == null) throw invalidImage();
                    BufferedImage resized = resize(decoded, width, height, png);
                    byte[] output = encode(resized, png);
                    if (output.length > MAX_UPLOAD_BYTES) {
                        throw new BusinessException(400, "图片压缩后仍超过 5 MB，请缩小图片后重试");
                    }
                    return new ProcessedImage(output, png, resized.getWidth(), resized.getHeight());
                } finally {
                    reader.dispose();
                }
            }
        } catch (IOException ex) {
            throw new BusinessException(400, "图片文件损坏或无法解码");
        }
    }

    private BufferedImage resize(BufferedImage source, int width, int height, boolean png) {
        double scale = Math.min(1d, (double) MAX_DIMENSION / Math.max(width, height));
        int targetWidth = Math.max(1, (int) Math.round(width * scale));
        int targetHeight = Math.max(1, (int) Math.round(height * scale));

        boolean preserveAlpha = png && source.getColorModel().hasAlpha();
        int imageType = preserveAlpha ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB;
        BufferedImage target = new BufferedImage(targetWidth, targetHeight, imageType);
        Graphics2D graphics = target.createGraphics();
        try {
            if (!preserveAlpha) {
                graphics.setColor(Color.WHITE);
                graphics.fillRect(0, 0, targetWidth, targetHeight);
            }
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            graphics.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            graphics.drawImage(source, 0, 0, targetWidth, targetHeight, null);
        } finally {
            graphics.dispose();
        }
        return target;
    }

    private byte[] encode(BufferedImage image, boolean png) throws IOException {
        String format = png ? "png" : "jpeg";
        Iterator<ImageWriter> writers = ImageIO.getImageWritersByFormatName(format);
        if (!writers.hasNext()) throw new BusinessException(500, "服务器缺少图片编码器");
        ImageWriter writer = writers.next();
        try (ByteArrayOutputStream bytes = new ByteArrayOutputStream();
             ImageOutputStream output = ImageIO.createImageOutputStream(bytes)) {
            writer.setOutput(output);
            ImageWriteParam parameters = writer.getDefaultWriteParam();
            if (!png && parameters.canWriteCompressed()) {
                parameters.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
                parameters.setCompressionQuality(0.82f);
            }
            writer.write(null, new IIOImage(image, null, null), parameters);
            output.flush();
            return bytes.toByteArray();
        } finally {
            writer.dispose();
        }
    }

    private String safeOriginalName(String originalName, boolean png) {
        String name = originalName == null ? "" : originalName.replace('\\', '/');
        name = name.substring(name.lastIndexOf('/') + 1).replaceAll("[\\p{Cntrl}]", "").trim();
        if (name.isEmpty()) return png ? "repair-image.png" : "repair-image.jpg";
        return name.length() > 255 ? name.substring(name.length() - 255) : name;
    }

    private BusinessException invalidImage() {
        return new BusinessException(400, "文件不是有效的 JPEG 或 PNG 图片");
    }

    private record ProcessedImage(byte[] bytes, boolean png, int width, int height) { }

    public record StoredImage(byte[] bytes, String mediaType, String originalName) { }
}
