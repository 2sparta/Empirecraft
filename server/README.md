# Сервер Empirecraft (NeoForge 1.21.1)

Скопируйте содержимое этой папки на сервер и запустите `start.sh` (Linux) или `start.bat` (Windows).

- Ядро NeoForge 21.1.268 уже внутри: `libraries/`, `unix_args.txt`.
- Моды: `mods/` (177 jar), конфиги: `config/`, `defaultconfigs/`, скрипты: `kubejs/`, состав: `resolve.json`.
- Нужна Java 21.
- Память правится в `user_jvm_args.txt` (по умолчанию 4–8 ГБ).
- Первый запуск создаёт `world/`; для существующего мира перенесите папку `world` отдельно.
- Discord-бот: `mods/` уже содержит feudal; токен задаётся переменной окружения `EMPIRECRAFT_DISCORD_BOT_TOKEN` при запуске.

Локальний запуск: `../start-local.sh` (або `../start-local.bat` на Windows) — ставить `online-mode=false`, бо лаунчер заходить офлайн-акаунтом, і викликає `start.sh`.
