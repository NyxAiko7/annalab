#!/usr/bin/env bash
# install.sh — установка Annalab-агента на Linux-сервер.
#
#   git clone https://github.com/NyxAiko7/annalab.git
#   cd annalab && sudo ./install.sh
#
#   sudo ./install.sh update|status|uninstall [--purge] [--yes]
#
# Поддерживаются systemd, OpenRC, runit и SysV init.
# Агент — обычный Python-скрипт без зависимостей; служба запускает его от root,
# потому что вкладкам «Консоль» и «Питание» нужны root-права.
set -euo pipefail

VERSION="1.0"
REPO="${ANNALAB_REPO:-NyxAiko7/annalab}"
BRANCH="${ANNALAB_BRANCH:-main}"
RAW_BASE="${ANNALAB_RAW_BASE:-https://raw.githubusercontent.com/${REPO}/${BRANCH}}"
SELF_URL="${ANNALAB_SELF_URL:-${RAW_BASE}/install.sh}"
AGENT_URL="${ANNALAB_AGENT_URL:-${RAW_BASE}/server/agent.py}"

SERVICE="annalab-agent"
AGENT_DIR="/usr/local/bin/annalab-agent"
AGENT_BIN="${AGENT_DIR}/agent.py"
CONF_DIR="/etc/annalab"
CONF_FILE="${CONF_DIR}/agent.env"
OPENRC_CONF="/etc/conf.d/annalab-agent"
LOG_FILE="/var/log/annalab-agent.log"
DATA_DIR="/var/lib/annalab"

# ── Вывод ────────────────────────────────────────────────────────────────────
if [[ -t 1 && -z "${NO_COLOR:-}" ]]; then
    ACC=$'\033[38;5;110m'; BLD=$'\033[1m'; DIM=$'\033[2m'
    GRN=$'\033[0;32m'; YLW=$'\033[1;33m'; RED=$'\033[0;31m'; NC=$'\033[0m'
else
    ACC=""; BLD=""; DIM=""; GRN=""; YLW=""; RED=""; NC=""
fi

ok()   { echo -e "  ${GRN}✓${NC}  $*"; }
warn() { echo -e "  ${YLW}⚠${NC}  $*"; }
info() { echo -e "  ${DIM}·${NC}  $*"; }
step() { echo -e "\n  ${ACC}▸${NC}  ${BLD}$*${NC}"; }
log() {
    [[ -n "${INSTALL_LOG:-}" ]] || return 0
    printf '[%s] %s\n' "$(date +%H:%M:%S)" "$*" >> "$INSTALL_LOG"
}
fail() {
    trap - ERR
    echo -e "\n  ${RED}✗${NC}  $*" >&2
    log "FAIL: $*"
    exit 1
}

# ── Вопросы ──────────────────────────────────────────────────────────────────
ask() {
    local var="$1" prompt="$2" def="${3:-}" ans=""
    if [[ ! -t 0 ]]; then
        printf -v "$var" '%s' "$def"
        return 0
    fi
    read -rp "  ${ACC}›${NC} ${prompt}" ans || true
    [[ -n "$ans" ]] || ans="$def"
    printf -v "$var" '%s' "$ans"
}

ask_yn() {
    local var="$1" prompt="$2" def="$3" ans=""
    if [[ ! -t 0 ]]; then
        if [[ "$def" =~ ^[Yy1] ]]; then printf -v "$var" '1'; else printf -v "$var" '0'; fi
        return 0
    fi
    read -rp "  ${ACC}›${NC} ${prompt}" ans || true
    [[ -n "$ans" ]] || ans="$def"
    case "$ans" in
        y|Y|yes|YES|1) printf -v "$var" '1' ;;
        *)             printf -v "$var" '0' ;;
    esac
}

# ── Аргументы ────────────────────────────────────────────────────────────────
ACTION="${ANNALAB_ACTION:-install}"
PURGE=0
YES="${ANNALAB_YES:-0}"
ORIG_ARGS=("$@")
while (($#)); do
    case "$1" in
        install|update|status|uninstall) ACTION="$1" ;;
        --purge)  PURGE=1 ;;
        --yes|-y) YES=1 ;;
        --help|-h) ACTION="help" ;;
        *) fail "Неизвестный аргумент: $1 (см. --help)" ;;
    esac
    shift
done

usage() {
    cat <<EOF
Annalab agent installer ${VERSION}

Установка:
  sudo ./install.sh
  sudo bash install.sh

Действия:
  install      установить или переустановить (по умолчанию)
  update       заменить agent.py и перезапустить службу
  status       показать состояние службы и проверку API
  uninstall    остановить и удалить службу и файлы агента

Опции:
  --purge      при удалении стереть также настройки, лог и данные
  --yes, -y    не спрашивать подтверждение
  --help, -h   эта справка

Параметры (окружение):
  ANNALAB_TOKEN=...          токен; иначе сгенерируется
  ANNALAB_PORT=8787          порт HTTP
  ANNALAB_ROOT=/home/user    корень для вкладки «Файлы»
  ANNALAB_BIND=0.0.0.0       адрес прослушивания
  ANNALAB_ALLOW_SHELL=1      разрешить консоль (root-команды)
  ANNALAB_ALLOW_POWER=0      запретить выключение/перезагрузку
  ANNALAB_ALLOW_UPLOAD=0     запретить загрузку файлов
  ANNALAB_MAX_UPLOAD_MB=4096 предел размера загрузки
  ANNALAB_INIT=systemd       systemd | openrc | runit | sysv
  ANNALAB_REPO=owner/repo    репозиторий для загрузки agent.py
  ANNALAB_BRANCH=main        ветка
  ANNALAB_AGENT_URL=...      прямой URL agent.py
  ANNALAB_YES=1              не спрашивать подтверждение

Служба: ${SERVICE}; конфиг: ${CONF_FILE}; лог: ${LOG_FILE}
EOF
}

# ── Root и загрузка ──────────────────────────────────────────────────────────
fetch_url() {
    local url="$1" dest="$2"
    if command -v curl >/dev/null 2>&1; then
        curl -fsSL --retry 3 --connect-timeout 10 "$url" -o "$dest"
    elif command -v wget >/dev/null 2>&1; then
        wget -q -O "$dest" "$url"
    else
        return 1
    fi
}

elevate() {
    command -v sudo >/dev/null 2>&1 || fail "Нужны права root. Запусти от root или установи sudo."
    [[ -t 0 ]] || fail "Нужен терминал для ввода пароля sudo. Запусти скрипт из терминала:
    sudo ./install.sh"

    local self="${BASH_SOURCE[0]:-}"
    if [[ -n "$self" && -f "$self" && "$self" != /dev/fd/* && "$self" != /dev/stdin ]]; then
        self="$(cd "$(dirname "$self")" && pwd)/$(basename "$self")"
        exec sudo -E bash "$self" "$@"
    fi

    local tmp
    tmp=$(mktemp /tmp/annalab-install.XXXXXX.sh)
    if ! fetch_url "$SELF_URL" "$tmp"; then
        rm -f "$tmp"
        fail "Не удалось скачать установщик: ${SELF_URL}"
    fi
    chmod 0700 "$tmp"
    export ANNALAB_SELF_TEMP="$tmp"
    exec sudo -E bash "$tmp" "$@"
}

need_root() { [[ $EUID -eq 0 ]] || fail "Нужны права root."; }

# ── Определение системы ──────────────────────────────────────────────────────
detect_init() {
    INIT="${ANNALAB_INIT:-}"
    if [[ -z "$INIT" ]]; then
        if command -v systemctl >/dev/null 2>&1 && [[ -d /run/systemd/system ]]; then
            INIT="systemd"
        elif command -v rc-service >/dev/null 2>&1; then
            INIT="openrc"
        elif command -v sv >/dev/null 2>&1 && { [[ -d /etc/sv ]] || [[ -d /etc/service ]] || [[ -d /var/service ]]; }; then
            INIT="runit"
        elif command -v service >/dev/null 2>&1 && [[ -d /etc/init.d ]]; then
            INIT="sysv"
        fi
    fi
    case "$INIT" in
        systemd|openrc|runit|sysv) ;;
        *) fail "Не удалось определить систему инициализации. Укажи ANNALAB_INIT=systemd|openrc|runit|sysv." ;;
    esac
}

python_hint() {
    local id=""
    [[ -r /etc/os-release ]] && id=$(sed -n 's/^ID=//p' /etc/os-release | tr -d '"' | head -n 1)
    case "$id" in
        debian|ubuntu)                 printf 'apt-get update && apt-get install -y python3' ;;
        alpine)                        printf 'apk add python3' ;;
        void)                          printf 'xbps-install -y python3' ;;
        fedora|rhel|centos|rocky|almalinux) printf 'dnf install -y python3' ;;
        arch|manjaro)                  printf 'pacman -S --noconfirm python' ;;
        *)                             printf 'установи python3 средствами своей системы' ;;
    esac
}

detect_python() {
    PYTHON="${ANNALAB_PYTHON:-$(command -v python3 || true)}"
    [[ -n "$PYTHON" ]] || fail "Не найден python3. Установи: $(python_hint)"
    "$PYTHON" -c 'import sys; raise SystemExit(0 if sys.version_info >= (3, 7) else 1)' \
        || fail "Нужен Python 3.7+ (найден $("$PYTHON" -V 2>&1))"
}

# ── Конфигурация ─────────────────────────────────────────────────────────────
conf_get() {
    local key="$1" file line
    for file in "$CONF_FILE" "$OPENRC_CONF"; do
        [[ -r "$file" ]] || continue
        line=$(grep -E "^[[:space:]]*(export[[:space:]]+)?${key}=" "$file" | tail -n 1 || true)
        [[ -n "$line" ]] || continue
        line=${line#*=}
        line=${line%$'\r'}
        if [[ "$line" == \"*\" ]]; then line=${line#\"}; line=${line%\"}; fi
        if [[ "$line" == \'*\' ]]; then line=${line#\'}; line=${line%\'}; fi
        printf '%s\n' "$line"
        return 0
    done
    return 1
}

default_root() {
    local u="${SUDO_USER:-}" h=""
    if [[ -n "$u" && "$u" != "root" ]]; then
        h=$(awk -F: -v u="$u" '$1==u {print $6; exit}' /etc/passwd)
        [[ -n "$h" ]] && { printf '%s\n' "$h"; return 0; }
    fi
    h=$(awk -F: '$3>=1000 && $3<65534 && $6 ~ /^\/home\// {print $6; exit}' /etc/passwd)
    [[ -n "$h" ]] && printf '%s\n' "$h" || printf '/root\n'
}

load_conf() {
    TOKEN="${ANNALAB_TOKEN:-$(conf_get ANNALAB_TOKEN || true)}"
    ROOT="${ANNALAB_ROOT:-$(conf_get ANNALAB_ROOT || true)}"
    BIND="${ANNALAB_BIND:-$(conf_get ANNALAB_BIND || true)}"
    PORT="${ANNALAB_PORT:-$(conf_get ANNALAB_PORT || true)}"
    ALLOW_SHELL="${ANNALAB_ALLOW_SHELL:-$(conf_get ANNALAB_ALLOW_SHELL || true)}"
    ALLOW_POWER="${ANNALAB_ALLOW_POWER:-$(conf_get ANNALAB_ALLOW_POWER || true)}"
    ALLOW_UPLOAD="${ANNALAB_ALLOW_UPLOAD:-$(conf_get ANNALAB_ALLOW_UPLOAD || true)}"
    MAX_UPLOAD_MB="${ANNALAB_MAX_UPLOAD_MB:-$(conf_get ANNALAB_MAX_UPLOAD_MB || true)}"

    PORT="${PORT:-8787}"
    BIND="${BIND:-0.0.0.0}"
    ROOT="${ROOT:-$(default_root)}"
    [[ "$ALLOW_SHELL" == "1" ]] || ALLOW_SHELL=0
    [[ "$ALLOW_POWER" == "0" ]] || ALLOW_POWER=1
    [[ "$ALLOW_UPLOAD" == "0" ]] || ALLOW_UPLOAD=1
    MAX_UPLOAD_MB="${MAX_UPLOAD_MB:-2048}"
    [[ "$MAX_UPLOAD_MB" =~ ^[0-9]+$ ]] && (( MAX_UPLOAD_MB > 0 )) \
        || MAX_UPLOAD_MB=2048
}

gen_token() {
    local s=""
    if command -v openssl >/dev/null 2>&1; then
        openssl rand -hex 24
        return 0
    fi
    s=$(head -c 1024 /dev/urandom | LC_ALL=C tr -dc 'a-f0-9' || true)
    printf '%s\n' "${s:0:48}"
}

detect_local_agent() {
    LOCAL_AGENT=""
    local self="${BASH_SOURCE[0]:-}" dir
    if [[ -n "$self" && -f "$self" && "$self" != /dev/fd/* ]]; then
        dir=$(cd "$(dirname "$self")" && pwd)
        if [[ -f "$dir/server/agent.py" ]]; then
            LOCAL_AGENT="$dir/server/agent.py"
        elif [[ -f "$dir/../server/agent.py" ]]; then
            LOCAL_AGENT="$(cd "$dir/.." && pwd)/server/agent.py"
        fi
    fi
}

port_busy() {
    local p="$1"
    if command -v ss >/dev/null 2>&1; then
        ss -ltn 2>/dev/null | awk '{print $4}' | grep -qE "[:.]${p}$"
    elif command -v netstat >/dev/null 2>&1; then
        netstat -ltn 2>/dev/null | awk '{print $4}' | grep -qE "[:.]${p}$"
    else
        return 1
    fi
}

# ── Настройки ────────────────────────────────────────────────────────────────
collect_settings() {
    local def

    def="$PORT"
    while true; do
        ask PORT "Порт агента [${def}]: " "$def"
        [[ "$PORT" =~ ^[0-9]+$ ]] && (( PORT >= 1 && PORT <= 65535 )) && break
        warn "Порт — число от 1 до 65535"
    done
    if port_busy "$PORT"; then
        if command -v pgrep >/dev/null 2>&1 && pgrep -f "$AGENT_BIN" >/dev/null 2>&1; then
            info "порт $PORT занят текущим агентом — он будет перезапущен"
        else
            warn "Порт $PORT уже кем-то слушается — проверь, что это не другой сервис."
        fi
    fi

    def="$ROOT"
    ask ROOT "Корень для вкладки «Файлы» [${def}]: " "$def"
    [[ "$ROOT" == /* ]] || fail "Путь должен быть абсолютным: $ROOT"
    [[ ! -e "$ROOT" || -d "$ROOT" ]] || fail "Это не каталог: $ROOT"
    if [[ ! -d "$ROOT" ]]; then
        if [[ -t 0 ]]; then
            ask_yn MKROOT "Каталога нет. Создать? [Y/n]: " y
            [[ "$MKROOT" == "1" ]] || fail "Укажи существующий каталог."
        fi
        mkdir -p "$ROOT"
        if [[ -n "${SUDO_USER:-}" && "$SUDO_USER" != "root" ]]; then
            chown "$SUDO_USER:$SUDO_USER" "$ROOT" 2>/dev/null || true
        fi
    fi

    if [[ "$BIND" == "127.0.0.1" ]]; then def="n"; else def="y"; fi
    ask_yn LAN "Доступ из локальной сети (0.0.0.0)? [Y/n]: " "$def"
    if [[ "$LAN" == "1" ]]; then BIND="0.0.0.0"; else BIND="127.0.0.1"; fi

    if [[ "$ALLOW_SHELL" == "1" ]]; then def="y"; else def="n"; fi
    ask_yn ALLOW_SHELL "Разрешить консоль (root-команды)? [y/N]: " "$def"

    if [[ "$ALLOW_POWER" == "1" ]]; then def="y"; else def="n"; fi
    ask_yn ALLOW_POWER "Разрешить выключение/перезагрузку? [Y/n]: " "$def"

    if [[ -z "$TOKEN" ]]; then
        TOKEN=$(gen_token)
        info "токен сгенерирован"
    else
        info "токен сохранён прежний"
    fi
    [[ ${#TOKEN} -ge 12 ]] || fail "Токен должен быть не короче 12 символов."
}

print_summary() {
    local os_name="Linux" pyver="?"
    [[ -r /etc/os-release ]] && os_name=$(sed -n 's/^PRETTY_NAME=//p' /etc/os-release | tr -d '"' | head -n 1)
    [[ -n "$os_name" ]] || os_name="Linux"
    [[ -n "${PYTHON:-}" ]] && pyver=$("$PYTHON" -V 2>&1 | awk '{print $2}')

    echo
    echo -e "  ${ACC}┃${NC} ${BLD}Будет установлено${NC}"
    echo -e "  ${ACC}┃${NC} ${DIM}Система   ${NC} ${os_name} · ${INIT}"
    echo -e "  ${ACC}┃${NC} ${DIM}Python    ${NC} ${PYTHON} (${pyver})"
    echo -e "  ${ACC}┃${NC} ${DIM}Агент     ${NC} ${AGENT_BIN}"
    echo -e "  ${ACC}┃${NC} ${DIM}Адрес     ${NC} ${BIND}:${PORT}"
    echo -e "  ${ACC}┃${NC} ${DIM}Корень    ${NC} ${ROOT}"
    echo -e "  ${ACC}┃${NC} ${DIM}Консоль   ${NC} $([[ "$ALLOW_SHELL" == "1" ]] && echo "включена" || echo "выключена")"
    echo -e "  ${ACC}┃${NC} ${DIM}Питание   ${NC} $([[ "$ALLOW_POWER" == "1" ]] && echo "включено" || echo "выключено")"
    echo -e "  ${ACC}┃${NC} ${DIM}Загрузка  ${NC} $([[ "$ALLOW_UPLOAD" == "1" ]] && echo "до ${MAX_UPLOAD_MB} МиБ" || echo "выключена")"
    echo -e "  ${ACC}┃${NC} ${DIM}Служба    ${NC} ${SERVICE} (${INIT})"
    echo
    if [[ "$ALLOW_SHELL" == "1" ]]; then
        warn "Консоль даёт root-доступ к серверу. Токен — как пароль root."
    fi
}

confirm_install() {
    [[ "$YES" == "1" || ! -t 0 ]] && return 0
    local yn
    ask_yn yn "Установить? [Y/n]: " y
    [[ "$yn" == "1" ]] || { echo "  Отменено."; exit 0; }
}

# ── Файлы ────────────────────────────────────────────────────────────────────
install_agent_file() {
    local tmp="${AGENT_DIR}/.agent.py.new"
    if [[ -n "${LOCAL_AGENT:-}" ]]; then
        info "источник: $LOCAL_AGENT"
        install -m 0755 "$LOCAL_AGENT" "$tmp" || fail "Не удалось скопировать $LOCAL_AGENT"
    else
        info "скачивание: $AGENT_URL"
        fetch_url "$AGENT_URL" "$tmp" || fail "Не удалось скачать agent.py: $AGENT_URL"
        chmod 0755 "$tmp"
    fi
    grep -q 'Annalab agent' "$tmp" || fail "Скачанный файл не похож на agent.py (проверь URL)."
    "$PYTHON" -m py_compile "$tmp" || fail "agent.py не компилируется."
    rm -rf "${AGENT_DIR}/__pycache__"
    if [[ -f "$AGENT_BIN" ]]; then
        cp -a "$AGENT_BIN" "${AGENT_BIN}.prev" 2>/dev/null || true
    fi
    mv -f "$tmp" "$AGENT_BIN"
    chmod 0755 "$AGENT_BIN"
    ok "agent.py установлен"
}

write_config() {
    local tmp
    if [[ -f "$CONF_FILE" ]]; then
        cp -a "$CONF_FILE" "${CONF_FILE}.bak" 2>/dev/null || true
    fi
    tmp=$(mktemp)
    {
        echo "# Annalab agent — конфигурация."
        echo "# Канонический файл. После изменения перезапусти службу ${SERVICE}."
        echo "ANNALAB_TOKEN=\"${TOKEN}\""
        echo "ANNALAB_ROOT=\"${ROOT}\""
        echo "ANNALAB_BIND=\"${BIND}\""
        echo "ANNALAB_PORT=\"${PORT}\""
        echo "ANNALAB_ALLOW_SHELL=\"${ALLOW_SHELL}\""
        echo "ANNALAB_ALLOW_POWER=\"${ALLOW_POWER}\""
        echo "ANNALAB_ALLOW_UPLOAD=\"${ALLOW_UPLOAD}\""
        echo "ANNALAB_MAX_UPLOAD_MB=\"${MAX_UPLOAD_MB}\""
    } > "$tmp"
    install -m 0600 "$tmp" "$CONF_FILE"
    rm -f "$tmp"

    if [[ "$INIT" == "openrc" ]]; then
        tmp=$(mktemp)
        {
            echo "# Сгенерировано install.sh. Канонический файл: ${CONF_FILE}"
            echo "export ANNALAB_TOKEN=\"${TOKEN}\""
            echo "export ANNALAB_ROOT=\"${ROOT}\""
            echo "export ANNALAB_BIND=\"${BIND}\""
            echo "export ANNALAB_PORT=\"${PORT}\""
            echo "export ANNALAB_ALLOW_SHELL=\"${ALLOW_SHELL}\""
            echo "export ANNALAB_ALLOW_POWER=\"${ALLOW_POWER}\""
            echo "export ANNALAB_ALLOW_UPLOAD=\"${ALLOW_UPLOAD}\""
            echo "export ANNALAB_MAX_UPLOAD_MB=\"${MAX_UPLOAD_MB}\""
        } > "$tmp"
        install -m 0600 "$tmp" "$OPENRC_CONF"
        rm -f "$tmp"
    fi
}

render() {
    local dest="$1"
    sed -e "s|@PYTHON@|${PYTHON}|g" \
        -e "s|@AGENT@|${AGENT_BIN}|g" \
        -e "s|@CONF@|${CONF_FILE}|g" \
        -e "s|@LOG@|${LOG_FILE}|g" \
        -e "s|@DATA@|${DATA_DIR}|g" \
        -e "s|@SERVICE@|${SERVICE}|g" > "$dest"
}

# ── Службы ───────────────────────────────────────────────────────────────────
install_service() {
    case "$INIT" in
        systemd) install_systemd ;;
        openrc)  install_openrc ;;
        runit)   install_runit ;;
        sysv)    install_sysv ;;
    esac
}

install_systemd() {
    local unit="/etc/systemd/system/${SERVICE}.service" v=""
    render "$unit" <<'EOF'
[Unit]
Description=Annalab agent — HTTP bridge for the Android panel
After=network-online.target
Wants=network-online.target

[Service]
Type=simple
User=root
EnvironmentFile=@CONF@
ExecStart=@PYTHON@ @AGENT@
Restart=always
RestartSec=2
StandardOutput=append:@LOG@
StandardError=append:@LOG@

[Install]
WantedBy=multi-user.target
EOF
    chmod 0644 "$unit"

    v=$(systemctl --version 2>/dev/null | awk 'NR==1 {print $2}')
    if [[ "$v" =~ ^[0-9]+$ ]] && (( v < 240 )); then
        sed -i '/^StandardOutput=/d; /^StandardError=/d' "$unit"
        warn "systemd $v не умеет append: — лог будет в journalctl"
    fi

    systemctl daemon-reload
    ok "unit: $unit"
}

install_openrc() {
    local initd="/etc/init.d/${SERVICE}"
    render "$initd" <<'EOF'
#!/sbin/openrc-run
# Annalab agent — OpenRC service (сгенерировано install.sh).

name="@SERVICE@"
description="Annalab agent — HTTP bridge for the Android panel"

if [ -r "@CONF@" ]; then . "@CONF@"; fi
export ANNALAB_TOKEN ANNALAB_ROOT ANNALAB_BIND ANNALAB_PORT ANNALAB_ALLOW_SHELL ANNALAB_ALLOW_POWER ANNALAB_ALLOW_UPLOAD ANNALAB_MAX_UPLOAD_MB

command="@PYTHON@"
command_args="@AGENT@"
command_background="yes"
pidfile="/run/@SERVICE@.pid"

output_log="@LOG@"
error_log="@LOG@"

depend() {
    need net
    after firewall
    use dns logger
}

start_pre() {
    checkpath --directory --mode 0755 --owner root:root "@DATA@"
    checkpath --file --mode 0640 --owner root:root "@LOG@"
}
EOF
    chmod 0755 "$initd"
    ok "init: $initd"
}

install_runit() {
    local svdir="/etc/sv/${SERVICE}" link=""
    mkdir -p "$svdir"
    render "${svdir}/run" <<'EOF'
#!/bin/sh
exec 2>&1
set -a
. "@CONF@"
set +a
exec "@PYTHON@" "@AGENT@" >> "@LOG@" 2>&1
EOF
    chmod 0755 "${svdir}/run"

    if [[ -d /var/service ]]; then
        link="/var/service/${SERVICE}"
    elif [[ -d /etc/service ]]; then
        link="/etc/service/${SERVICE}"
    else
        mkdir -p /etc/service
        link="/etc/service/${SERVICE}"
    fi
    ln -sfn "$svdir" "$link"
    ok "service: $svdir → $link"
}

install_sysv() {
    local initd="/etc/init.d/${SERVICE}"
    render "$initd" <<'EOF'
#!/bin/sh
### BEGIN INIT INFO
# Provides:          @SERVICE@
# Required-Start:    $network $remote_fs $syslog
# Required-Stop:     $network $remote_fs $syslog
# Default-Start:     2 3 4 5
# Default-Stop:      0 1 6
# Short-Description: Annalab agent
### END INIT INFO

NAME="@SERVICE@"
DAEMON="@PYTHON@"
DAEMON_ARGS="@AGENT@"
PIDFILE="/run/@SERVICE@.pid"
LOGFILE="@LOG@"

if [ -r "@CONF@" ]; then . "@CONF@"; fi
export ANNALAB_TOKEN ANNALAB_ROOT ANNALAB_BIND ANNALAB_PORT ANNALAB_ALLOW_SHELL ANNALAB_ALLOW_POWER ANNALAB_ALLOW_UPLOAD ANNALAB_MAX_UPLOAD_MB

start() {
    if [ -f "$PIDFILE" ] && kill -0 "$(cat "$PIDFILE")" 2>/dev/null; then
        echo "$NAME уже запущен"
        return 0
    fi
    "$DAEMON" "$DAEMON_ARGS" >> "$LOGFILE" 2>&1 &
    echo $! > "$PIDFILE"
}

stop() {
    if [ -f "$PIDFILE" ]; then
        kill "$(cat "$PIDFILE")" 2>/dev/null || true
        rm -f "$PIDFILE"
    fi
}

status() {
    if [ -f "$PIDFILE" ] && kill -0 "$(cat "$PIDFILE")" 2>/dev/null; then
        echo "$NAME работает (pid $(cat "$PIDFILE"))"
        return 0
    fi
    echo "$NAME остановлен"
    return 3
}

case "$1" in
    start) start ;;
    stop) stop ;;
    restart) stop; sleep 1; start ;;
    status) status ;;
    *) echo "Usage: $0 {start|stop|restart|status}"; exit 2 ;;
esac
EOF
    chmod 0755 "$initd"
    ok "init: $initd"
}

svc_enable() {
    case "$INIT" in
        systemd) systemctl enable "$SERVICE" >/dev/null 2>&1 ;;
        openrc)  rc-update add "$SERVICE" default >/dev/null 2>&1 ;;
        runit)   return 0 ;;
        sysv)
            if command -v update-rc.d >/dev/null 2>&1; then
                update-rc.d "$SERVICE" defaults >/dev/null 2>&1 || true
            elif command -v chkconfig >/dev/null 2>&1; then
                chkconfig --add "$SERVICE" >/dev/null 2>&1 || true
                chkconfig "$SERVICE" on >/dev/null 2>&1 || true
            elif command -v insserv >/dev/null 2>&1; then
                insserv "$SERVICE" >/dev/null 2>&1 || true
            fi
            ;;
    esac
}

svc_disable() {
    case "$INIT" in
        systemd) systemctl disable "$SERVICE" >/dev/null 2>&1 || true ;;
        openrc)  rc-update del "$SERVICE" default >/dev/null 2>&1 || true ;;
        runit)   rm -f "/var/service/${SERVICE}" "/etc/service/${SERVICE}" ;;
        sysv)
            if command -v update-rc.d >/dev/null 2>&1; then
                update-rc.d -f "$SERVICE" remove >/dev/null 2>&1 || true
            elif command -v chkconfig >/dev/null 2>&1; then
                chkconfig "$SERVICE" off >/dev/null 2>&1 || true
                chkconfig --del "$SERVICE" >/dev/null 2>&1 || true
            fi
            ;;
    esac
}

svc_restart() {
    case "$INIT" in
        systemd) systemctl restart "$SERVICE" ;;
        openrc)  rc-service "$SERVICE" restart >/dev/null 2>&1 || rc-service "$SERVICE" start ;;
        runit)   sv up "$SERVICE" 2>/dev/null || true; sv restart "$SERVICE" ;;
        sysv)    "/etc/init.d/${SERVICE}" restart ;;
    esac
}

svc_status() {
    case "$INIT" in
        systemd) systemctl status "$SERVICE" --no-pager --lines=0 ;;
        openrc)  rc-service "$SERVICE" status ;;
        runit)   sv status "$SERVICE" ;;
        sysv)    "/etc/init.d/${SERVICE}" status ;;
    esac
}

svc_is_active() {
    case "$INIT" in
        systemd) systemctl is-active --quiet "$SERVICE" ;;
        openrc)  rc-service "$SERVICE" status >/dev/null 2>&1 ;;
        runit)   sv status "$SERVICE" 2>/dev/null | grep -q '^run:' ;;
        sysv)    "/etc/init.d/${SERVICE}" status >/dev/null 2>&1 ;;
    esac
}

stop_any_service() {
    if command -v systemctl >/dev/null 2>&1 && [[ -f "/etc/systemd/system/${SERVICE}.service" ]]; then
        systemctl stop "$SERVICE" >/dev/null 2>&1 || true
    fi
    if command -v rc-service >/dev/null 2>&1 && [[ -f "/etc/init.d/${SERVICE}" ]]; then
        rc-service "$SERVICE" stop >/dev/null 2>&1 || true
    fi
    if command -v sv >/dev/null 2>&1 && [[ -d "/etc/sv/${SERVICE}" ]]; then
        sv down "$SERVICE" >/dev/null 2>&1 || true
    fi
    if [[ -x "/etc/init.d/${SERVICE}" ]]; then
        "/etc/init.d/${SERVICE}" stop >/dev/null 2>&1 || true
    fi
    if command -v pkill >/dev/null 2>&1; then
        pkill -f "$AGENT_BIN" >/dev/null 2>&1 || true
    fi
}

# При смене системы инициализации убираем автозапуск старой службы.
disable_other_services() {
    if [[ "$INIT" != "systemd" ]] && command -v systemctl >/dev/null 2>&1; then
        systemctl disable "$SERVICE" >/dev/null 2>&1 || true
        rm -f "/etc/systemd/system/${SERVICE}.service"
        systemctl daemon-reload >/dev/null 2>&1 || true
    fi
    if [[ "$INIT" != "openrc" ]] && command -v rc-update >/dev/null 2>&1; then
        rc-update del "$SERVICE" default >/dev/null 2>&1 || true
    fi
    if [[ "$INIT" != "runit" ]]; then
        rm -f "/var/service/${SERVICE}" "/etc/service/${SERVICE}"
    fi
    if [[ "$INIT" != "sysv" && "$INIT" != "openrc" ]]; then
        rm -f "/etc/init.d/${SERVICE}"
    fi
}

show_service_logs() {
    echo
    warn "Последние строки лога:"
    if [[ -f "$LOG_FILE" ]]; then
        tail -n 30 "$LOG_FILE" 2>/dev/null | sed 's/^/    /' || true
    fi
    case "$INIT" in
        systemd) journalctl -u "$SERVICE" -n 30 --no-pager 2>/dev/null | sed 's/^/    /' || true ;;
        openrc)  rc-service "$SERVICE" status 2>&1 | sed 's/^/    /' || true ;;
        runit)   sv status "$SERVICE" 2>&1 | sed 's/^/    /' || true ;;
        sysv)    "/etc/init.d/${SERVICE}" status 2>&1 | sed 's/^/    /' || true ;;
    esac
}

health() {
    [[ -n "${PYTHON:-}" ]] || return 1
    for _ in {1..20}; do
        if "$PYTHON" - "$PORT" "$TOKEN" 2>/dev/null <<'PY'
import sys, urllib.request
port, token = sys.argv[1], sys.argv[2]
req = urllib.request.Request(
    "http://127.0.0.1:%s/api/v1/status" % port,
    headers={"Authorization": "Bearer " + token},
)
try:
    with urllib.request.urlopen(req, timeout=2) as resp:
        raise SystemExit(0 if resp.status == 200 else 1)
except Exception:
    raise SystemExit(1)
PY
        then
            return 0
        fi
        sleep 0.5
    done
    return 1
}

print_result() {
    local ip="" url="" addrs="" a
    ip=$(ip -4 route get 1.1.1.1 2>/dev/null | awk '{for (i=1;i<=NF;i++) if ($i=="src") {print $(i+1); exit}}' || true)
    addrs=$(ip -4 addr show scope global 2>/dev/null | awk '/inet /{print $2}' | cut -d/ -f1 | grep -vE '^127\.' | head -n 3 || true)
    [[ -n "$ip" ]] || ip=$(hostname -I 2>/dev/null | awk '{print $1}' || true)
    [[ -n "$ip" ]] || ip=$(printf '%s\n' "$addrs" | head -n 1)
    [[ -n "$ip" ]] || ip="<IP-сервера>"

    if [[ "$BIND" == "127.0.0.1" ]]; then
        url="http://127.0.0.1:${PORT}"
    else
        url="http://${ip}:${PORT}"
    fi

    echo
    echo -e "  ${GRN}✓${NC}  ${BLD}Агент установлен и отвечает${NC}"
    echo -e "  ${ACC}┃${NC} ${DIM}Адрес   ${NC} ${BLD}${url}${NC}"
    if [[ "$BIND" != "127.0.0.1" ]]; then
        for a in $addrs; do
            [[ "$a" == "$ip" ]] && continue
            echo -e "  ${ACC}┃${NC}         ${BLD}http://${a}:${PORT}${NC}"
        done
    fi
    echo -e "  ${ACC}┃${NC} ${DIM}Токен   ${NC} ${BLD}${TOKEN}${NC}"
    echo -e "  ${ACC}┃${NC} ${DIM}Служба  ${NC} ${SERVICE} (${INIT})"
    echo -e "  ${ACC}┃${NC} ${DIM}Лог     ${NC} ${LOG_FILE}"
    echo -e "  ${ACC}┃${NC}"
    echo -e "  ${ACC}┃${NC} ${DIM}В приложении: Настройки → Добавить сервер${NC}"
    echo -e "  ${ACC}┃${NC} ${DIM}Проверка:${NC}"
    echo -e "  ${ACC}┃${NC}   curl -H \"Authorization: Bearer ${TOKEN}\" ${url}/api/v1/status"
    echo

    if [[ "$BIND" == "127.0.0.1" ]]; then
        warn "Агент слушает только 127.0.0.1 — телефон напрямую не подключится."
    else
        info "Если телефон не подключается, открой порт ${PORT}/tcp в фаерволе."
    fi
    if [[ "$ALLOW_SHELL" == "1" ]]; then
        warn "Консоль включена: токен даёт root-доступ к серверу."
    fi
}

# ── Действия ─────────────────────────────────────────────────────────────────
do_install() {
    need_root
    collect_settings
    print_summary
    confirm_install
    log "install: init=$INIT port=$PORT root=$ROOT shell=$ALLOW_SHELL power=$ALLOW_POWER upload=$ALLOW_UPLOAD max_upload=${MAX_UPLOAD_MB}MiB"

    step "Файлы агента"
    mkdir -p "$AGENT_DIR" "$CONF_DIR" "$DATA_DIR" "$(dirname "$LOG_FILE")"
    touch "$LOG_FILE"
    chmod 0640 "$LOG_FILE"
    install_agent_file

    step "Конфигурация"
    write_config
    ok "конфиг: $CONF_FILE"

    step "Служба (${INIT})"
    stop_any_service
    disable_other_services
    install_service
    if svc_enable; then
        ok "служба ${SERVICE} включена"
    else
        warn "не удалось включить автозапуск — проверь вручную"
    fi

    step "Запуск"
    svc_restart || { show_service_logs; fail "Служба не запустилась."; }
    ok "служба запущена"

    step "Проверка"
    if ! health; then
        show_service_logs
        fail "Агент не ответил за 10 секунд. Лог: $LOG_FILE"
    fi
    ok "агент отвечает"

    print_result
    info "лог установки: $INSTALL_LOG"
}

do_update() {
    need_root
    [[ -f "$AGENT_BIN" ]] || fail "Агент не установлен. Запусти install."
    detect_local_agent
    log "update: init=$INIT"

    step "Обновление agent.py"
    local tmp="${AGENT_DIR}/.agent.py.new"
    if [[ -n "${LOCAL_AGENT:-}" ]]; then
        install -m 0755 "$LOCAL_AGENT" "$tmp" || fail "Не удалось скопировать $LOCAL_AGENT"
    else
        info "скачивание: $AGENT_URL"
        fetch_url "$AGENT_URL" "$tmp" || fail "Не удалось скачать agent.py: $AGENT_URL"
        chmod 0755 "$tmp"
    fi
    grep -q 'Annalab agent' "$tmp" || fail "Скачанный файл не похож на agent.py."
    "$PYTHON" -m py_compile "$tmp" || fail "agent.py не компилируется."
    rm -rf "${AGENT_DIR}/__pycache__"

    if cmp -s "$tmp" "$AGENT_BIN"; then
        rm -f "$tmp"
        ok "уже установлена последняя версия"
        if ! svc_is_active; then
            step "Запуск"
            svc_restart || { show_service_logs; fail "Служба не запустилась."; }
            ok "служба запущена"
        fi
    else
        cp -a "$AGENT_BIN" "${AGENT_BIN}.prev" 2>/dev/null || true
        mv -f "$tmp" "$AGENT_BIN"
        chmod 0755 "$AGENT_BIN"
        ok "agent.py обновлён"

        step "Перезапуск"
        svc_restart || { show_service_logs; fail "Служба не перезапустилась."; }
        ok "служба перезапущена"

        step "Проверка"
        health || { show_service_logs; fail "Агент не отвечает после обновления."; }
        ok "агент отвечает"
    fi

    info "лог установки: $INSTALL_LOG"
}

do_status() {
    echo
    echo -e "  ${ACC}┃${NC} ${DIM}Система ${NC} ${INIT}"
    if [[ ! -f "$AGENT_BIN" ]]; then
        echo -e "  ${ACC}┃${NC} ${DIM}Агент   ${NC} не установлен"
        echo
        return 0
    fi
    echo -e "  ${ACC}┃${NC} ${DIM}Агент   ${NC} ${AGENT_BIN}"
    echo -e "  ${ACC}┃${NC} ${DIM}Адрес   ${NC} ${BIND}:${PORT}"
    echo -e "  ${ACC}┃${NC} ${DIM}Корень  ${NC} ${ROOT}"
    echo -e "  ${ACC}┃${NC} ${DIM}Токен   ${NC} ${TOKEN:-<нет>}"
    echo -e "  ${ACC}┃${NC} ${DIM}Служба  ${NC}"
    svc_status 2>&1 | sed 's/^/             /' || true
    if [[ -n "${PYTHON:-}" && -n "${TOKEN:-}" ]]; then
        if health; then ok "API отвечает"; else warn "API не отвечает"; fi
    fi
    echo
}

do_uninstall() {
    need_root
    if [[ ! -f "$AGENT_BIN" && ! -f "/etc/systemd/system/${SERVICE}.service" \
          && ! -f "/etc/init.d/${SERVICE}" && ! -d "/etc/sv/${SERVICE}" ]]; then
        echo "  Агент не установлен."
        return 0
    fi
    if [[ "$YES" != "1" ]]; then
        [[ -t 0 ]] || fail "Для удаления без терминала добавь --yes."
        local yn
        ask_yn yn "Удалить агента и службу? [y/N]: " n
        [[ "$yn" == "1" ]] || { echo "  Отменено."; exit 0; }
    fi
    log "uninstall: init=$INIT purge=$PURGE"

    step "Остановка службы"
    stop_any_service
    svc_disable
    disable_other_services
    ok "служба остановлена"

    step "Удаление файлов"
    rm -rf "$AGENT_DIR"
    rm -f "/etc/systemd/system/${SERVICE}.service"
    rm -f "/etc/init.d/${SERVICE}"
    rm -f "$OPENRC_CONF"
    rm -rf "/etc/sv/${SERVICE}"
    rm -f "/var/service/${SERVICE}" "/etc/service/${SERVICE}"
    if command -v systemctl >/dev/null 2>&1; then
        systemctl daemon-reload >/dev/null 2>&1 || true
    fi
    ok "служба и файлы агента удалены"

    if [[ "$PURGE" == "1" ]]; then
        rm -rf "$CONF_DIR" "$LOG_FILE" "$DATA_DIR"
        ok "настройки, лог и данные удалены"
    else
        info "настройки сохранены: $CONF_FILE"
        info "лог сохранён: $LOG_FILE"
        info "для полного удаления добавь --purge"
    fi
    info "лог установки: $INSTALL_LOG"
}

# ── Старт ────────────────────────────────────────────────────────────────────
main() {
    if [[ "$ACTION" == "help" ]]; then usage; exit 0; fi
    if [[ $EUID -ne 0 ]]; then
        elevate "${ORIG_ARGS[@]}"
    fi

    INSTALL_LOG="/var/log/annalab-install-$(date +%Y%m%d-%H%M%S).log"
    ( umask 077; : > "$INSTALL_LOG" )
    if [[ -n "${ANNALAB_SELF_TEMP:-}" ]]; then
        trap 'rm -f "$ANNALAB_SELF_TEMP"' EXIT
    fi
    rc=0
    trap 'rc=$?; [[ $rc -eq 0 ]] || { echo -e "\n  ${RED}✗${NC}  ошибка (строка $LINENO, код $rc)" >&2; echo "     лог: $INSTALL_LOG" >&2; }' ERR

    echo
    echo -e "  ${ACC}${BLD}ANNALAB${NC}  ${DIM}агент для домашнего сервера${NC}"
    echo -e "  ${DIM}установщик ${VERSION}${NC}"

    detect_init
    load_conf
    case "$ACTION" in
        install|update)
            detect_python
            detect_local_agent
            ;;
        status)
            PYTHON="${ANNALAB_PYTHON:-$(command -v python3 || true)}"
            ;;
        uninstall)
            ;;
    esac

    case "$ACTION" in
        install)   do_install ;;
        update)    do_update ;;
        status)    do_status ;;
        uninstall) do_uninstall ;;
        *)         fail "Неизвестное действие: $ACTION" ;;
    esac
}

# Позволяет тестировать функции, не запуская установку: source install.sh.
# shellcheck disable=SC2317
if [[ "${ANNALAB_LIB_ONLY:-}" == "1" ]]; then
    return 0 2>/dev/null || exit 0
fi

main "$@"
