#!/usr/bin/env bash
cd "$(dirname "$0")"

# NeoForge 21.1.268 targets Java 21. A newer JDK runs the pack but makes the server
# watchdog measure bogus tick times (a suspended container shows up as a 60 000 000 s
# tick) and mods that pin 21 behaviour break, so the JVM is chosen explicitly.
pick_java() {
    local candidate version
    for candidate in "${JAVA21_HOME:+$JAVA21_HOME/bin/java}" "${JAVA_HOME:+$JAVA_HOME/bin/java}" "$(command -v java 2>/dev/null)"; do
        [ -x "$candidate" ] || continue
        version=$("$candidate" -version 2>&1 | grep -m 1 version)
        case "$version" in
            *'"21.'*) echo "$candidate"; return 0 ;;
        esac
    done
    return 1
}

JAVA_BIN=$(pick_java) || {
    echo "Minecraft 1.21.1 / NeoForge 21.1.268 needs 64-bit Java 21." >&2
    echo "Found: $(java -version 2>&1 | head -n 1)" >&2
    echo "Install a JDK 21 and point JAVA21_HOME or JAVA_HOME at it." >&2
    exit 1
}

# server.properties level-type only applies when a world is first created, so a
# world made before the switch stays vanilla. Move such a world aside once.
if command -v python3 >/dev/null 2>&1; then
    python3 world-guard.py || true
fi

# Початковий стан Advanced Backups для level-name=world.
backup_seed="config/advancedbackups-initial-manifest.json"
backup_state="world-backups/world/manifest.json"
if [ -f "$backup_seed" ] && [ ! -e "$backup_state" ]; then
    if ! mkdir -p "${backup_state%/*}" || ! cp -n -- "$backup_seed" "$backup_state"; then
        echo "Не вдалося підготувати стан активності Advanced Backups." >&2
    fi
fi

exec "$JAVA_BIN" @user_jvm_args.txt @unix_args.txt nogui