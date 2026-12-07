package com.ejet.partner.system.service;

import com.ejet.partner.common.BizException;
import com.ejet.partner.sales.entity.SalesOrder;
import com.ejet.partner.sales.mapper.SalesOrderMapper;
import com.ejet.partner.security.LoginUser;
import com.ejet.partner.security.SecurityUtils;
import com.ejet.partner.system.entity.Attachment;
import com.ejet.partner.system.mapper.AttachmentMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class FileService {
    private static final Set<String> ALLOWED_EXT = Set.of("pdf", "png", "jpg", "jpeg", "webp", "xlsx", "csv", "txt");
    private static final Set<String> ALLOWED_MIME = Set.of(
            "application/pdf", "image/png", "image/jpeg", "image/webp",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            "text/csv", "text/plain"
    );

    private final AttachmentMapper attachmentMapper;
    private final SalesOrderMapper salesOrderMapper;

    @Value("${ejet.storage.root}")
    private String storageRoot;

    @Value("${ejet.storage.max-upload-mb:20}")
    private long maxUploadMb;

    public Attachment upload(MultipartFile file, String ownerType, Long ownerId, String accessScope) {
        LoginUser user = SecurityUtils.currentUser();
        if (file == null || file.isEmpty()) {
            throw BizException.badRequest("上传文件不能为空");
        }
        if (file.getSize() > maxUploadMb * 1024 * 1024) {
            throw BizException.badRequest("文件大小超出限制");
        }
        String original = file.getOriginalFilename() == null ? "file" : file.getOriginalFilename();
        String ext = original.contains(".") ? original.substring(original.lastIndexOf('.') + 1).toLowerCase() : "";
        if (!ALLOWED_EXT.contains(ext)) {
            throw BizException.badRequest("不支持的文件扩展名: " + ext);
        }
        String mime = file.getContentType() == null ? "application/octet-stream" : file.getContentType().toLowerCase();
        if (!ALLOWED_MIME.contains(mime)) {
            throw BizException.badRequest("不支持的文件内容类型: " + mime);
        }

        try {
            byte[] bytes = file.getBytes();
            String checksum = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
            String objectKey = ownerType.toLowerCase() + "/" + UUID.randomUUID() + "." + ext;
            Path target = Path.of(storageRoot, objectKey).normalize();
            if (!target.startsWith(Path.of(storageRoot).normalize())) {
                throw BizException.badRequest("非法文件路径");
            }
            Files.createDirectories(target.getParent());
            Files.write(target, bytes);

            Attachment att = new Attachment();
            att.setObjectKey(objectKey);
            att.setOriginalName(original);
            att.setOwnerType(ownerType);
            att.setOwnerId(ownerId);
            att.setAccessScope(accessScope == null ? "INTERNAL" : accessScope);
            att.setMime(mime);
            att.setSize(file.getSize());
            att.setChecksum(checksum);
            att.setCreatedBy(user.getUserId());
            attachmentMapper.insert(att);
            return att;
        } catch (Exception e) {
            throw new IllegalStateException("文件保存失败", e);
        }
    }

    public Attachment getAuthorizedAttachment(Long id) {
        Attachment att = attachmentMapper.selectById(id);
        if (att == null) {
            throw BizException.notFound("资源不存在");
        }
        LoginUser user = SecurityUtils.currentUser();
        if (SecurityUtils.isPartner()) {
            Long myPartnerId = SecurityUtils.requirePartnerId();
            boolean allowed = false;
            if ("PARTNER_PUBLIC".equals(att.getAccessScope()) || "PRODUCT_ASSET".equals(att.getOwnerType())) {
                allowed = true;
            } else if ("PARTNER".equals(att.getOwnerType()) && myPartnerId.equals(att.getOwnerId())) {
                allowed = true;
            } else if ("ORDER".equals(att.getOwnerType())) {
                SalesOrder order = salesOrderMapper.selectById(att.getOwnerId());
                if (order != null && myPartnerId.equals(order.getPartnerIdSnapshot())) {
                    allowed = true;
                }
            }
            if (!allowed) {
                // Uniform 404 to avoid leaking existence of other partners' attachments
                throw BizException.notFound("资源不存在");
            }
        }
        return att;
    }

    public byte[] readBytes(Attachment att) {
        try {
            Path target = Path.of(storageRoot, att.getObjectKey()).normalize();
            if (!Files.exists(target)) {
                throw BizException.notFound("文件内容不存在");
            }
            return Files.readAllBytes(target);
        } catch (IOException e) {
            throw new IllegalStateException("文件读取失败", e);
        }
    }
}
