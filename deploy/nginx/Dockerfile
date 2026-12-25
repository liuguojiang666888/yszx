# ============================================================================
# 云枢智学 Nginx 统一入口镜像（06.部署方案 §3.3 / §4，D20 同域分区）
# 构建上下文为 deploy/，前置条件：build/portal 与 build/admin 已由 scripts/package.sh 产出
# ============================================================================
FROM nginx:1.25-alpine

# 站点配置（/ 学员端、/admin 管理端、/api 后端、/files 图片直链）
COPY nginx/site.conf /etc/nginx/conf.d/default.conf

# 两端静态产物
COPY build/portal/ /usr/share/nginx/portal/
COPY build/admin/  /usr/share/nginx/admin/

EXPOSE 80
