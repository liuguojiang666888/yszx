#!/usr/bin/env bash
# ============================================================================
# 云枢智学 本机构建打包（06.部署方案 §7.1 / §3.1，方案 A）
# 用法：在仓库任意位置执行  bash deploy/scripts/package.sh
# 产出：deploy/build/yszx-app-<时间戳>.tar.gz（jar + 两端 dist + compose/配置）
# ============================================================================
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
BUILD="$ROOT/deploy/build"
STAMP="$(date +%Y%m%d%H%M%S)"
PKG="yszx-app-$STAMP.tar.gz"

echo "==> [1/4] 后端构建（clean 规避 VS Code ECJ 覆写 target/classes 的坑）"
mvn -f "$ROOT/backend/pom.xml" clean package -DskipTests -q

echo "==> [2/4] 管理端构建（vue-tsc + vite build）"
pnpm -C "$ROOT/admin-web" build

echo "==> [3/4] 学员端构建"
pnpm -C "$ROOT/portal-web" build

echo "==> [4/4] 汇入 deploy/build 并打包"
rm -rf "$BUILD/admin" "$BUILD/portal"
mkdir -p "$BUILD"
cp "$ROOT"/backend/target/*.jar "$BUILD/yunshu-zhixue.jar"
cp -r "$ROOT/admin-web/dist" "$BUILD/admin"
cp -r "$ROOT/portal-web/dist" "$BUILD/portal"

# 打包内容：产物 + 部署编排（.env 含密钥不打包，服务器端保留既有并人工补齐）
# 产物带 build/ 前缀，与 Dockerfile 的 COPY build/... 上下文一致（06.部署方案 §3.2/§3.3）
tar czf "$BUILD/$PKG" \
    -C "$ROOT/deploy" build/yunshu-zhixue.jar build/admin build/portal \
    docker-compose.yml nginx backend scripts env/.env.example

echo
echo "完成：deploy/build/$PKG  ($(du -h "$BUILD/$PKG" | cut -f1))"
echo "下一步（见 06.部署方案 §7.1）："
echo "  scp deploy/build/$PKG rocky@192.168.126.130:~/yszx/deploy/"
