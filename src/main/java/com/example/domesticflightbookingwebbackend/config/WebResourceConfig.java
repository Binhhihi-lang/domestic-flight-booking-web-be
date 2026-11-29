package com.example.domesticflightbookingwebbackend.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Phục vụ ảnh quản trị lưu cục bộ tại {@code /uploads/**} (khi chưa cấu hình Cloudinary).
 *
 * <p>Trước đây endpoint upload trả URL {@code /uploads/<file>} nhưng không có handler nào
 * map ra thư mục đĩa, nên ảnh (logo hãng, ảnh tin tức...) trả 404 và không hiển thị ở trang chủ.
 */
@Configuration
public class WebResourceConfig implements WebMvcConfigurer {

    private final String uploadDir;

    public WebResourceConfig(@Value("${app.upload.dir:uploads}") String uploadDir) {
        this.uploadDir = uploadDir;
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        Path uploadRoot = Paths.get(uploadDir).toAbsolutePath().normalize();
        registry.addResourceHandler("/uploads/**")
                .addResourceLocations(uploadRoot.toUri().toString());
    }
}
