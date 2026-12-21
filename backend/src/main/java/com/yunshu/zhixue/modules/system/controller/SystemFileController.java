package com.yunshu.zhixue.modules.system.controller;

import com.yunshu.zhixue.common.response.ApiResponse;
import com.yunshu.zhixue.modules.system.service.MinioStorageService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

/**
 * 文件上传（A-F01，04 §5.13）：登录即可、无独立权限码
 * （系统设置页上传 Logo/默认头像；保存动作仍由 A-T02 的 system:setting 把关）。
 */
@RestController
@RequestMapping("/api/admin/v1/files")
@RequiredArgsConstructor
public class SystemFileController {

    private final MinioStorageService minioStorageService;

    /** A-F01 上传图片（JPG/PNG + ≤5MB + ≤1024×1024），返回 { url } 直链 */
    @PostMapping("/image")
    public ApiResponse<Map<String, String>> uploadImage(@RequestParam("file") MultipartFile file) {
        String url = minioStorageService.uploadImage(file);
        return ApiResponse.ok(Map.of("url", url));
    }
}
