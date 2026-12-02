#!/usr/bin/env bash
set -euo pipefail

# =====================================================================
# Backup toàn bộ cấu trúc bảng + dữ liệu PostgreSQL (Docker Compose)
# Lưu trữ tối đa 7 ngày gần nhất, dùng cho cron 08:00 sáng hàng ngày trên VPS.
# =====================================================================

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PROJECT_DIR="${PROJECT_DIR:-$(cd "${SCRIPT_DIR}/.." && pwd)}"
COMPOSE_FILE="${COMPOSE_FILE:-${PROJECT_DIR}/docker-compose.yml}"
BACKUP_DIR="${BACKUP_DIR:-${PROJECT_DIR}/backups/postgres}"
RETENTION_DAYS="${RETENTION_DAYS:-7}"

DB_SERVICE="${DB_SERVICE:-postgres}"
DB_NAME="${DB_NAME:-flightbooking}"
DB_USER="${DB_USER:-flight}"

TIMESTAMP="$(date '+%Y%m%d_%H%M%S')"
TMP_FILE="${BACKUP_DIR}/${DB_NAME}_${TIMESTAMP}.sql.gz.tmp"
OUT_FILE="${BACKUP_DIR}/${DB_NAME}_${TIMESTAMP}.sql.gz"

mkdir -p "${BACKUP_DIR}"

echo "[$(date '+%Y-%m-%d %H:%M:%S')] Bắt đầu backup database '${DB_NAME}'..."

if ! docker compose -f "${COMPOSE_FILE}" exec -T "${DB_SERVICE}" \
    pg_dump -U "${DB_USER}" -d "${DB_NAME}" \
      --clean --if-exists --no-owner --no-privileges --encoding=UTF8 \
    | gzip -9 > "${TMP_FILE}"; then
  rm -f "${TMP_FILE}"
  echo "[$(date '+%Y-%m-%d %H:%M:%S')] LỖI: Không thể dump dữ liệu PostgreSQL." >&2
  exit 1
fi

if [[ ! -s "${TMP_FILE}" ]] || ! gzip -t "${TMP_FILE}" 2>/dev/null; then
  rm -f "${TMP_FILE}"
  echo "[$(date '+%Y-%m-%d %H:%M:%S')] LỖI: File backup rỗng hoặc hỏng." >&2
  exit 1
fi

mv "${TMP_FILE}" "${OUT_FILE}"
FILE_SIZE="$(du -h "${OUT_FILE}" | cut -f1)"
echo "[$(date '+%Y-%m-%d %H:%M:%S')] Backup thành công: ${OUT_FILE} (${FILE_SIZE})"

# Xóa các bản backup cũ hơn RETENTION_DAYS (mặc định 7 ngày)
find "${BACKUP_DIR}" -maxdepth 1 -type f -name "${DB_NAME}_*.sql.gz" -mtime +"${RETENTION_DAYS}" -print -delete

TOTAL_BACKUPS="$(find "${BACKUP_DIR}" -maxdepth 1 -type f -name "${DB_NAME}_*.sql.gz" | wc -l)"
echo "[$(date '+%Y-%m-%d %H:%M:%S')] Hoàn tất. Số bản backup đang lưu: ${TOTAL_BACKUPS}"
