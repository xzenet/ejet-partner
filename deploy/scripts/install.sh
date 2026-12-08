#!/usr/bin/env bash
# ==============================================================================
# EJET 易捷渠道销售管理平台 — 生产环境一键初始化与部署脚本
# License: GNU AGPL-3.0 | Support: QQ 26881858
# ==============================================================================
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
cd "$ROOT_DIR"

echo "============================================================"
echo "  EJET 易捷渠道销售管理平台 · 生产环境一键部署"
echo "============================================================"

# 1. 基础环境检测
for cmd in docker openssl; do
  if ! command -v "$cmd" >/dev/null 2>&1; then
    echo "[ERROR] 未检测到 $cmd，请先安装后再运行本脚本。"
    exit 1
  fi
done

if ! docker compose version >/dev/null 2>&1; then
  echo "[ERROR] 未检测到 Docker Compose V2 插件（docker compose）。"
  exit 1
fi

# 2. 自动生成强随机 .env 配置文件（若不存在）
if [ ! -f .env ]; then
  echo "[1/4] 生成高强度随机生产密钥文件 .env ..."
  cp .env.example .env
  RAND_ROOT="$(openssl rand -hex 16)"
  RAND_DB="$(openssl rand -hex 16)"
  RAND_AES="$(openssl rand -base64 32 | tr -d '\n')"
  RAND_JWT="$(openssl rand -hex 32)"

  sed -i "s|CHANGE_ME_ROOT|${RAND_ROOT}|g" .env
  sed -i "s|CHANGE_ME_PASS|${RAND_DB}|g" .env
  sed -i "s|CHANGE_ME_32BYTE_BASE64_AES_KEY|${RAND_AES}|g" .env
  sed -i "s|CHANGE_ME_JWT_SECRET|${RAND_JWT}|g" .env
  chmod 600 .env
  echo "      已生成 .env（权限 600，请妥善备份，切勿提交到代码库）"
else
  echo "[1/4] 检测到已有 .env，保留现有配置。"
fi

# 3. 编译前端静态产物（若本机已安装 Node.js）
if command -v npm >/dev/null 2>&1; then
  echo "[2/4] 编译管理端 (admin-web) 与伙伴端 (partner-web) 生产包 ..."
  (cd admin-web && npm ci --silent 2>/dev/null || npm install --silent && npm run build)
  (cd partner-web && npm ci --silent 2>/dev/null || npm install --silent && npm run build)
else
  echo "[2/4] 未检测到 npm，跳过前端本地编译（请确保已部署 dist 静态文件至 Nginx）。"
fi

# 4. 启动 MySQL / Redis / Spring Boot 全栈容器
echo "[3/4] 启动 Docker 容器（MySQL 8.0 + Redis 7 + Spring Boot 后端）..."
docker compose up -d --build

# 5. 等待后端健康就绪
echo "[4/4] 等待后端服务健康检查通过 ..."
for i in $(seq 1 30); do
  if curl -fsS http://127.0.0.1:8080/actuator/health >/dev/null 2>&1; then
    echo "      后端服务已就绪！"
    break
  fi
  sleep 2
done

echo ""
echo "============================================================"
echo "  部署完成！交付上线核对清单："
echo "  1. 后端 API 地址：http://127.0.0.1:8080"
echo "  2. 配置 Nginx（参考 deploy/nginx/ejet-partner.conf）并启用 HTTPS"
echo "  3. 首次登录后请立即在右上角【修改密码】更新管理员默认密码"
echo "  4. 配置 crontab 每日定时执行 deploy/scripts/backup.sh 备份数据库"
echo "  5. 技术支持与二次开发联系 QQ：26881858"
echo "============================================================"
