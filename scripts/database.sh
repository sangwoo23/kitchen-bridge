#!/usr/bin/env bash
# Run with PostgreSQL client binaries at least as recent as the server.
# Use PGHOST, PGUSER and PGDATABASE with a private PGPASSFILE. Never pass a URL.
set -euo pipefail
umask 077
: "${PGHOST:?Set PGHOST explicitly}" "${PGUSER:?Set PGUSER explicitly}"
action=${1:-}
file=${2:-}
if [[ "$file" != /*.dump ]]; then
  echo "Expected an absolute .dump path outside the checkout" >&2
  exit 2
fi
root=$(cd "$(dirname "$0")/.." && pwd -P)
dir=$(cd "$(dirname "$file")" && pwd -P)
if [[ "$dir/" == "$root/"* ]]; then echo "Use a private directory outside this checkout" >&2;exit 2;fi
case "$action" in
  backup)
    : "${PGDATABASE:?Set PGDATABASE explicitly}"
    [[ ! -e "$file" && ! -L "$file" && ! -e "$file.sha256" && ! -L "$file.sha256" ]]
    tmp=$(mktemp "$dir/.backup.XXXXXXXX")
    trap 'rm -f "$tmp"' EXIT
    pg_dump --no-owner --no-acl --format=custom --file="$tmp"
    pg_restore --list "$tmp" >/dev/null
    ln "$tmp" "$file"
    (cd "$dir"; set -C; sha256sum "$(basename "$file")" >"$(basename "$file").sha256")
    echo "Backup complete. Keep the dump and checksum together in encrypted storage."
    ;;
  verify)
    # Only restore trusted dumps, on an isolated PostgreSQL instance.
    [[ "$PGHOST" == 127.0.0.1 && -z "${PGSERVICE:-}" && -z "${PGHOSTADDR:-}" ]]
    [[ "$(sha256sum "$file" | cut -d' ' -f1)" == "$(cut -d' ' -f1 < "$file.sha256")" ]]
    db=kb_verify_${RANDOM}_$$
    createdb --maintenance-db=postgres "$db"
    trap 'dropdb --maintenance-db=postgres "$db"' EXIT
    pg_restore --single-transaction --no-owner --no-acl --dbname="$db" "$file"
    psql -X -d "$db" -v ON_ERROR_STOP=1 -c 'select
       (select count(*) from user_accounts) accounts,
       (select count(*) from recipes) recipes,
       (select count(*) from recipe_versions) versions,
       (select count(*) from ingredients) ingredients,
       (select count(*) from recipe_steps) steps,
       (select count(*) from pantry_items) pantry'
    [[ $(psql -XAt -d "$db" -v ON_ERROR_STOP=1 -c 'select count(*) from recipes r where not exists
       (select 1 from recipe_versions v where v.recipe_id=r.id and v.version_no=r.current_version_no)') == 0 ]]
    echo "Restore verified. Disposable check database will be removed."
    ;;
  *) echo "Usage: bash scripts/database.sh backup|verify /private/path/file.dump" >&2;exit 2;;
esac
