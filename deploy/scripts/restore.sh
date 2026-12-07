#!/usr/bin/env bash
set -euo pipefail

# Isolated database restore script for EJET Partner (OPS-01)
if [ $# -lt 1 ]; then
  echo "Usage: $0 <backup.sql.gz> [target_db_name]"
  exit 1
fi

SQL_FILE="$1"
TARGET_DB="${2:-ejet_partner_restore_test}"
DB_CONTAINER="${DB_CONTAINER:-ejet-mysql}"
DB_USER="${DB_USER:-root}"
DB_PASSWORD="${DB_PASSWORD:-ejet_dev_root}"

if [ -f "${SQL_FILE}.sha256" ]; then
  sha256sum -c "${SQL_FILE}.sha256"
fi

echo "[restore] Creating isolated target database: ${TARGET_DB}"
docker exec "${DB_CONTAINER}" mysql -u "${DB_USER}" -p"${DB_PASSWORD}" \
  -e "DROP DATABASE IF EXISTS \`${TARGET_DB}\`; CREATE DATABASE \`${TARGET_DB}\` CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;"

echo "[restore] Importing ${SQL_FILE} into ${TARGET_DB}..."
gunzip -c "${SQL_FILE}" | docker exec -i "${DB_CONTAINER}" mysql -u "${DB_USER}" -p"${DB_PASSWORD}" "${TARGET_DB}"

TABLE_COUNT=$(docker exec "${DB_CONTAINER}" mysql -N -s -u "${DB_USER}" -p"${DB_PASSWORD}" \
  -e "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema='${TARGET_DB}';")
echo "[restore] Verified ${TABLE_COUNT} tables restored in ${TARGET_DB}."
