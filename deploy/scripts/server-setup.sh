#!/usr/bin/env bash
# ============================================================================
# 云枢智学 服务器端部署（06.部署方案 §7.1 / §7.2，幂等可重复执行）
# 前置：已将 yszx-app-*.tar.gz 上传到本目录（~/yszx/deploy/）
# 用法：bash server-setup.sh [tar包文件名]   # 省略则取本目录最新的 yszx-app-*.tar.gz
# ============================================================================
set -euo pipefail

cd "$(dirname "$0")/.."                      # ~/yszx/deploy

PKG="${1:-$(ls -t yszx-app-*.tar.gz 2>/dev/null | head -1)}"
[ -n "$PKG" ] && [ -f "$PKG" ] || { echo "未找到 yszx-app-*.tar.gz，请先上传"; exit 1; }

echo "==> [1/4] 备份现有编排（防覆盖服务器端手工改动）"
cp docker-compose.yml "docker-compose.yml.bak-$(date +%Y%m%d%H%M%S)"

echo "==> [2/4] 解包 $PKG（覆盖 jar/dist/编排/配置，保留 env/.env）"
tar xzf "$PKG"

# 产物就位自检（Dockerfile COPY build/... 依赖此结构）
[ -f build/yunshu-zhixue.jar ] && [ -d build/admin ] && [ -d build/portal ] || {
  echo "错误：build/ 下缺少产物（jar/admin/portal），包可能不是 scripts/package.sh 打出的"; exit 1; }

echo "==> [3/4] 构建应用镜像"
docker compose build backend nginx

echo "==> [4/4] 启动/更新应用容器（三件套无变更则不动）"
docker compose up -d backend nginx

echo
docker compose ps
echo
echo "完成。验收清单见 docs/design/06.部署方案.md §8"
