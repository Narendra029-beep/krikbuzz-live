#!/bin/sh
# Run from the project root on the host; do not put backup archives in the repository.
set -eu
backup_dir=${1:?Usage: sh scripts/backup.sh /absolute/private/backup-directory}
case "$backup_dir" in /*) ;; *) echo 'Use an absolute backup directory' >&2; exit 2;; esac
umask 077
mkdir -p "$backup_dir"
stamp=$(date -u +%Y%m%dT%H%M%SZ)
destination="$backup_dir/krikbuzz-$stamp.dump"
docker compose exec -T postgres pg_dump -U krikbuzz -d krikbuzz -Fc > "$destination"
test -s "$destination"
printf 'Created %s\n' "$destination"
# Validate archive structure, without changing the database.
docker compose exec -T postgres pg_restore --list < "$destination" > /dev/null
