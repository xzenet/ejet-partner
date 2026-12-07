package com.ejet.partner.system.controller;

import com.ejet.partner.common.R;
import com.ejet.partner.security.SecurityUtils;
import com.ejet.partner.system.entity.Attachment;
import com.ejet.partner.system.entity.SystemConfig;
import com.ejet.partner.system.mapper.SystemConfigMapper;
import com.ejet.partner.system.service.AuthService;
import com.ejet.partner.system.service.FileService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class AuthController {
    private final AuthService authService;
    private final FileService fileService;
    private final SystemConfigMapper configMapper;

    public record LoginReq(String username, String password) {}
    public record PasswordReq(String oldPassword, String newPassword) {}

    @PostMapping("/auth/login")
    public R<Map<String, Object>> login(@RequestBody LoginReq req) {
        return R.ok(authService.login(req.username(), req.password()));
    }

    @PostMapping("/auth/logout")
    public R<Void> logout() {
        authService.logout();
        return R.ok();
    }

    @GetMapping("/auth/me")
    public R<Map<String, Object>> me() {
        return R.ok(Map.of(
                "user", SecurityUtils.currentUser(),
                "brand", getBrandMap()
        ));
    }

    @PostMapping("/auth/password")
    public R<Void> changePassword(@RequestBody PasswordReq req) {
        authService.changePassword(req.oldPassword(), req.newPassword());
        return R.ok();
    }

    @GetMapping("/public/brand")
    public R<Map<String, String>> brand() {
        return R.ok(getBrandMap());
    }

    @PostMapping("/files/upload")
    public R<Attachment> upload(@RequestParam("file") MultipartFile file,
                                @RequestParam("ownerType") String ownerType,
                                @RequestParam("ownerId") Long ownerId,
                                @RequestParam(value = "accessScope", defaultValue = "INTERNAL") String accessScope) {
        return R.ok(fileService.upload(file, ownerType, ownerId, accessScope));
    }

    @GetMapping("/files/{id}/download")
    public ResponseEntity<byte[]> download(@PathVariable Long id) {
        Attachment att = fileService.getAuthorizedAttachment(id);
        byte[] bytes = fileService.readBytes(att);
        String encoded = URLEncoder.encode(att.getOriginalName(), StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(att.getMime()))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename*=UTF-8''" + encoded)
                .body(bytes);
    }

    private Map<String, String> getBrandMap() {
        List<SystemConfig> list = configMapper.selectList(null);
        Map<String, String> map = new LinkedHashMap<>();
        for (SystemConfig c : list) {
            if (c.getConfigKey().startsWith("brand.")) {
                map.put(c.getConfigKey().substring("brand.".length()), c.getConfigValue());
            }
        }
        return map;
    }
}
