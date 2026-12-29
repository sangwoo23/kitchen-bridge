#!/bin/sh
set -eu
# Use only the private host, port and database path for JDBC.
# Supply the username and password separately, outside the process arguments.
if [ -n "${RENDER_PG_URL:-}" ]; then
    case "$RENDER_PG_URL" in
        postgresql://*@*/*|postgres://*@*/*) ;;
        *) echo "Invalid private database URL" >&2; exit 1 ;;
    esac
    export DB_URL="jdbc:postgresql://${RENDER_PG_URL##*@}"
    unset RENDER_PG_URL
fi
: "${DB_URL:?Set the PostgreSQL URL}"
: "${DB_USER:?Set the PostgreSQL user}"
: "${DB_PASSWORD:?Set the PostgreSQL password}"
: "${JWT_SECRET:?Set a random JWT signing key}"
exec java -jar app.jar
