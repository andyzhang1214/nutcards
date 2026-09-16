package com.nutcards.admin.controller;

import com.nutcards.admin.dto.ApiResult;
import com.nutcards.admin.entity.User;
import com.nutcards.admin.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Set;
import java.util.UUID;

/**
 * 通用文件上传（目前仅头像）：存储到 upload.dir（默认 ./uploads）下，返回相对 URL。
 * 鉴权：必须登录（写接口，走 AuthInterceptor 拦截）。
 */
@RestController
@RequestMapping("/api/upload")
public class UploadController {

    private final UserRepository userRepository;

    @Value("${upload.dir:./uploads}")
    private String uploadDir;

    /** 允许的图片扩展名 */
    private static final Set<String> ALLOWED_EXT = Set.of("png", "jpg", "jpeg", "gif", "webp");

    /** 头像上传最大 2MB */
    private static final long MAX_AVATAR_SIZE = 2L * 1024 * 1024;

    public UploadController(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @PostMapping("/avatar")
    public ApiResult<String> uploadAvatar(@RequestParam("file") MultipartFile file, HttpServletRequest request) throws IOException {
        if (file == null || file.isEmpty()) return ApiResult.fail("请选择文件");
        if (file.getSize() > MAX_AVATAR_SIZE) return ApiResult.fail("头像文件不能超过 2MB");

        String orig = file.getOriginalFilename();
        String ext = orig != null && orig.contains(".") ? orig.substring(orig.lastIndexOf('.') + 1).toLowerCase() : "png";
        if (!ALLOWED_EXT.contains(ext)) return ApiResult.fail("仅支持 png/jpg/jpeg/gif/webp 格式");

        String uid = (String) request.getAttribute("authUid");
        Long userId = (uid != null) ? Long.parseLong(uid) : 0L;

        String subDir = userId > 0 ? ("avatar/u" + userId) : "avatar/anonymous";
        Path dir = Paths.get(uploadDir, subDir).toAbsolutePath();
        Files.createDirectories(dir);

        String filename = UUID.randomUUID().toString().replace("-", "") + "." + ext;
        Path target = dir.resolve(filename);
        Files.copy(file.getInputStream(), target, StandardCopyOption.REPLACE_EXISTING);

        String url = "/uploads/" + subDir + "/" + filename;
        return ApiResult.ok(url);
    }
}