# ============================================================================
# 云枢智学 后端运行镜像（06.部署方案 §3.2，方案 A：本机构建 jar，此处仅运行时）
# 构建上下文为 deploy/，前置条件：build/yunshu-zhixue.jar 已由 scripts/package.sh 产出
# ============================================================================
FROM eclipse-temurin:17-jre

WORKDIR /app
COPY build/yunshu-zhixue.jar app.jar

ENV JAVA_OPTS=""

EXPOSE 8080

# 生产 springdoc 关闭，/v3/api-docs 不可用；compose 层用 TCP 探活覆盖此处默认
HEALTHCHECK --interval=15s --timeout=5s --retries=12 --start-period=60s \
  CMD sh -c "exec 3<>/dev/tcp/127.0.0.1/8080" || exit 1

# 优雅停机由 server.shutdown=graceful 配合 stop_grace_period 承接
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]
