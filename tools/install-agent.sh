#!/bin/sh
# Совместимость: установка агента теперь в install.sh в корне репозитория.
# Этот файл оставлен, чтобы старые команды `tools/install-agent.sh` продолжали
# работать. Все параметры и действия — как у install.sh (--help).
set -eu

ROOT=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)
exec bash "$ROOT/install.sh" "$@"
