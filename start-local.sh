#!/usr/bin/env bash
# Local test server: the pack in server/, an offline account (what the launcher
# uses) and no whitelist. The real server keeps online-mode=true.
set -euo pipefail
cd "$(dirname "$0")/server"

props=server.properties
if grep -q '^online-mode=true' "$props"; then
    echo "start-local: online-mode=true -> false (локальний запуск)"
    sed -i 's/^online-mode=true/online-mode=false/' "$props"
fi
if grep -q '^white-list=true' "$props"; then
    echo "start-local: white-list=true -> false (локальний запуск)"
    sed -i 's/^white-list=true/white-list=false/' "$props"
fi

exec ./start.sh "$@"
