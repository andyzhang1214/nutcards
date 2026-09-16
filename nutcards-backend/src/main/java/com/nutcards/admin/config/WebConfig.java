package com.nutcards.admin.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.nio.file.Paths;

/**
 * 跨域 + JWT 拦截 + 分享图片静态映射。生产环境请把 allowedOriginPatterns 收紧为具体域名。
 */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final AuthInterceptor authInterceptor;

    @Value("${share.image-dir:./share-images}")
    private String imageDir;

    /** 用户上传的头像等文件目录；云托管部署可通过环境变量 upload.dir 指向持久化卷 */
    @Value("${upload.dir:./uploads}")
    private String uploadDir;

    /** CORS 白名单（逗号分隔）：生产通过环境变量 APP_CORS_ORIGINS 收紧为后台实际域名 */
    @Value("${app.cors-origins:http://localhost:8080,http://127.0.0.1:8080}")
    private String corsOrigins;

    public WebConfig(AuthInterceptor authInterceptor) {
        this.authInterceptor = authInterceptor;
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/**")
                .allowedOriginPatterns(corsOrigins.split(","))
                .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")
                .allowedHeaders("*")
                .allowCredentials(true);
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        // 分享图片静态访问：/share-images/xxx.jpg
        String shareLoc = "file:" + Paths.get(imageDir).toAbsolutePath() + "/";
        registry.addResourceHandler("/share-images/**").addResourceLocations(shareLoc);
        // 用户上传的头像等文件：/uploads/avatar/xxx.png
        String upLoc = "file:" + Paths.get(uploadDir).toAbsolutePath() + "/";
        registry.addResourceHandler("/uploads/**").addResourceLocations(upLoc);
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(authInterceptor)
                .addPathPatterns("/api/**")
                // 完全免鉴权的接口（含写操作）：登录、微信支付回调、banner 状态查询。
                // 其余公开只读接口在 AuthInterceptor 内按 GET 方法放行。
                .excludePathPatterns(
                        "/api/auth/**",
                        "/api/pay/notify",
                        "/api/cards/status/**",
                        "/error");
    }
}
