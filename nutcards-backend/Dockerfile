# ============================================================
# nutcards 后端 Dockerfile
# 多阶段构建：
#   1) build 阶段：JDK 21.0.8（规避 Lombok 1.18.42 与 JDK 21.0.10+ 的 TypeTag 冲突）
#   2) runtime 阶段：JRE 21.0.8 精简运行
# 适用于：
#   - 微信云托管（上传源码，平台执行 docker build）
#   - 腾讯云轻量应用服务器 / CVM（docker build 或 docker compose）
# 端口：读取环境变量 PORT（微信云托管注入，默认 80），否则 8080
# ============================================================

# ---------- 构建阶段 ----------
FROM eclipse-temurin:21.0.8_9-jdk-jammy AS build

# 安装 Maven（Ubuntu 22.04 jammy 自带 maven 3.6.3，满足 Spring Boot 3.3.5）
RUN apt-get update \
    && apt-get install -y --no-install-recommends maven \
    && rm -rf /var/lib/apt/lists/*

WORKDIR /app

# 先拷贝 pom，利用 Docker 层缓存下载依赖（仅 pom 变动时才重新下载）
COPY pom.xml .
RUN mvn -B -q dependency:go-offline || true

# 再拷贝源码并打包（跳过测试以加速镜像构建；如需测试请去掉 -DskipTests）
COPY src ./src
RUN mvn -B -q -DskipTests clean package

# ---------- 运行阶段 ----------
FROM eclipse-temurin:21.0.8_9-jre-jammy

# 运行时区，避免 Flyway / 日志时间错乱
ENV TZ=Asia/Shanghai \
    LANG=C.UTF-8 \
    JAVA_OPTS="-XX:MaxRAMPercentage=75.0 -Duser.timezone=Asia/Shanghai"

WORKDIR /app
COPY --from=build /app/target/nutcards-admin-*.jar app.jar

EXPOSE 80

# 明确指定端口为环境变量 PORT（云托管默认注入 80），并加上数据库超时，避免云托管连不上数据库时启动线程死循环
# 注意：必须用 ${PORT:-80}（POSIX 语法，sh/dash 兼容），不能用 ${PORT:80}（仅 bash 支持，sh 会报 Bad substitution）
ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar app.jar --server.port=${PORT:-80} --spring.datasource.hikari.connection-timeout=10000 --spring.datasource.hikari.initialization-fail-timeout=0"]
