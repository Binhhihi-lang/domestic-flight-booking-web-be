#!/usr/bin/env bash
set -euo pipefail

# =====================================================================
# Backup toàn bộ cấu trúc bảng + dữ liệu PostgreSQL (Docker Compose)
# Giữ tối đa MAX_BACKUPS bản mới nhất (mặc định 10 bản),
# dùng cho cron chạy mỗi 5 phút 1 lần (*/5 * * * *) trên VPS.
# =====================================================================

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PROJECT_DIR="${PROJECT_DIR:-$(cd "${SCRIPT_DIR}/.." && pwd)}"
COMPOSE_FILE="${COMPOSE_FILE:-${PROJECT_DIR}/docker-compose.yml}"
BACKUP_DIR="${BACKUP_DIR:-${PROJECT_DIR}/backups/postgres}"
MAX_BACKUPS="${MAX_BACKUPS:-10}"

DB_SERVICE="${DB_SERVICE:-postgres}"
DB_NAME="${DB_NAME:-flightbooking}"
DB_USER="${DB_USER:-flight}"

TIMESTAMP="$(date '+%Y%m%d_%H%M%S')"
TMP_FILE="${BACKUP_DIR}/${DB_NAME}_${TIMESTAMP}.sql.gz.tmp"
OUT_FILE="${BACKUP_DIR}/${DB_NAME}_${TIMESTAMP}.sql.gz"

mkdir -p "${BACKUP_DIR}"

LOCK_FILE="${BACKUP_DIR}/.backup.lock"
exec 9>"${LOCK_FILE}"
if command -v flock >/dev/null 2>&1 && ! flock -n 9; then
  echo "[$(date '+%Y-%m-%d %H:%M:%S')] Bỏ qua: tiến trình backup trước vẫn đang chạy."
  exit 0
fi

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

# Chỉ giữ lại tối đa MAX_BACKUPS bản mới nhất (mặc định 10 bản)
mapfile -t BACKUP_FILES < <(
  find "${BACKUP_DIR}" -maxdepth 1 -type f -name "${DB_NAME}_*.sql.gz" -printf '%f\n' | sort -r
)
if (( ${#BACKUP_FILES[@]} > MAX_BACKUPS )); then
  for OLD_FILE in "${BACKUP_FILES[@]:MAX_BACKUPS}"; do
    rm -f "${BACKUP_DIR}/${OLD_FILE}"
    echo "[$(date '+%Y-%m-%d %H:%M:%S')] Đã xóa bản backup cũ: ${BACKUP_DIR}/${OLD_FILE}"
  done
fi

TOTAL_BACKUPS="$(find "${BACKUP_DIR}" -maxdepth 1 -type f -name "${DB_NAME}_*.sql.gz" | wc -l)"
echo "[$(date '+%Y-%m-%d %H:%M:%S')] Hoàn tất. Số bản backup đang lưu: ${TOTAL_BACKUPS}"
