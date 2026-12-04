# ==================== 构建阶段 ====================
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build

# 先拷贝 pom 并预拉依赖，利用 Docker 层缓存加速后续构建
COPY pom.xml .
RUN mvn -B -DskipTests dependency:go-offline

# 拷贝源码并打包（产物 finalName=mall-admin）
COPY src ./src
RUN mvn -B -DskipTests clean package

# ==================== 运行阶段 ====================
FROM eclipse-temurin:21-jre
WORKDIR /app

COPY --from=build /build/target/mall-admin.jar /app/mall-admin.jar

# 本地图片存储目录（Railway Volume 挂载点，storage.type=local 时使用）
RUN mkdir -p /data/uploads

# 端口由 Railway 注入的 PORT 决定（application.yml: server.port=${PORT:8080}）
EXPOSE 8080

# JVM 内存等参数通过 Railway 的 JAVA_TOOL_OPTIONS 注入，不在此写死
ENTRYPOINT ["java", "-jar", "/app/mall-admin.jar"]
