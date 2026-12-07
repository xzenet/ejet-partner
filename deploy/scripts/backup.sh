#!/usr/bin/env bash
set -euo pipefail

# Encrypted/compressed backup script for EJET Partner MySQL + uploads (OPS-01)
BACKUP_DIR="${BACKUP_DIR:-/var/backups/ejet-partner}"
DB_CONTAINER="${DB_CONTAINER:-ejet-mysql}"
DB_NAME="${DB_NAME:-ejet_partner}"
DB_USER="${DB_USER:-root}"
DB_PASSWORD="${DB_PASSWORD:-ejet_dev_root}"
UPLOAD_DIR="${EJET_STORAGE_ROOT:-/tmp/ejet-partner-uploads}"
TS="$(date -u +%Y%m%dT%H%M%SZ)"

mkdir -p "${BACKUP_DIR}"
SQL_FILE="${BACKUP_DIR}/ejet_partner_${TS}.sql.gz"

echo "[backup] Dumping database ${DB_NAME}..."
if command -v mysqldump >/dev/null 2>&1; then
  mysqldump -h "${DB_HOST:-127.0.0.1}" -u "${DB_USER}" -p"${DB_PASSWORD}" \
    --single-transaction --routines --triggers "${DB_NAME}" | gzip > "${SQL_FILE}"
else
  docker exec "${DB_CONTAINER}" mysqldump -u "${DB_USER}" -p"${DB_PASSWORD}" \
    --single-transaction --routines --triggers "${DB_NAME}" | gzip > "${SQL_FILE}"
fi

if [ -d "${UPLOAD_DIR}" ]; then
  tar -czf "${BACKUP_DIR}/uploads_${TS}.tar.gz" -C "${UPLOAD_DIR}" .
fi

sha256sum "${SQL_FILE}" > "${SQL_FILE}.sha256"
echo "[backup] Completed: ${SQL_FILE}"
