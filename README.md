# Annalab

Пульт для домашнего сервера на Android. Java, без AndroidX и без внешних
зависимостей: интерфейс собран из платформенных View, сеть — на
`HttpURLConnection`, JSON — на `org.json`.

Приложение показывает состояние сервера, контейнеры, файлы и консоль, умеет
запускать и останавливать службы, перезагружать и выключать питание. Можно
сохранить несколько серверов и переключаться между ними. Есть деморежим: всё
работает сразу, без агента и без сервера.

- **Скачать APK:** [последний релиз](https://github.com/NyxAiko7/annalab/releases/latest)
- **Исходный код:** [github.com/NyxAiko7/annalab](https://github.com/NyxAiko7/annalab)

## Возможности

| Вкладка | Что делает |
|---|---|
| **Обзор** | приветствие, кольцо ЦП, аптайм, нагрузка, память, диск, сеть, события, питание сервера и перезапуск SSH |
| **Службы** | список контейнеров, фильтр «Все / Работают / Остановлены», запуск, остановка, перезапуск |
| **Файлы** | папки и текстовые файлы с сервера, просмотр и копирование содержимого |
| **Консоль** | команды через агент, быстрые команды `uptime`, `df -h`, `free -m`, `docker ps` |
| **Настройки** | список серверов, добавление и удаление, выбор активного, адрес, токен, деморежим, проверка связи, тема |

Первый запуск — экран подключения: адрес агента, токен, кнопка
«Подключиться» или «Посмотреть демо». Дальше серверы добавляются в настройках:
новый сервер становится активным, а переключение — нажатием на строку в
списке. Имя активного сервера видно в шапке приложения.

## Установка приложения

1. Откройте [страницу релизов](https://github.com/NyxAiko7/annalab/releases).
2. Скачайте `Annalab-debug.apk` из последнего релиза.
3. Разрешите установку из неизвестных источников и установите APK.

Сборка отладочная и подписана debug-ключом — для домашнего использования этого
достаточно. Для публикации в магазине приложение нужно подписать своим
release-ключом.

## Сборка

Нужен Android SDK и JDK 17+.

```bash
tools/build.sh
adb install -r Annalab-debug.apk
```

`tools/build.sh` использует только `aapt2`, `javac`, `d8`, `zipalign` и
`apksigner` из SDK. SDK ищется в `ANDROID_HOME`, `ANDROID_SDK_ROOT`,
`local.properties` или `~/Android/Sdk`.

Проект также открывается в Android Studio (AGP 8.7.3, Gradle wrapper 8.10.2,
`compileSdk 36`, `minSdk 26`, `targetSdk 36`). Внешних зависимостей нет.

## Агент для сервера

`server/agent.py` — минимальный HTTP-мост на стандартной библиотеке Python.
Токен обязателен, команды и питание по умолчанию выключены.

### Установка

Склонируйте репозиторий и запустите установщик. Он поставит агент,
сгенерирует токен, настроит автозапуск и покажет адрес для приложения:

```bash
git clone https://github.com/NyxAiko7/annalab.git
cd annalab
sudo ./install.sh
```

Если клонировать репозиторий не хочется, скачайте установщик отдельным файлом:

```bash
curl -fLO https://raw.githubusercontent.com/NyxAiko7/annalab/main/install.sh
chmod +x install.sh
sudo ./install.sh
```

В обоих случаях установщик при необходимости сам запросит sudo. Поддерживаются
systemd, OpenRC, runit и SysV init. На Alpine сначала поставь bash:
`apk add bash`.

Обновление, статус и удаление:

```bash
sudo ./install.sh update
sudo ./install.sh status
sudo ./install.sh uninstall
```

`uninstall --purge` удаляет также настройки, лог и данные. Флаг `--yes`
отключает подтверждения.

Параметры задаются окружением: `ANNALAB_PORT`, `ANNALAB_ROOT`,
`ANNALAB_BIND`, `ANNALAB_ALLOW_SHELL=1`, `ANNALAB_ALLOW_POWER=1`,
`ANNALAB_TOKEN`, `ANNALAB_INIT`. Полный список — `./install.sh --help`.

### Ручной запуск

```bash
cd server
export ANNALAB_TOKEN="$(openssl rand -hex 24)"
export ANNALAB_ROOT="$HOME"
export ANNALAB_ALLOW_SHELL=1   # только если нужна консоль
export ANNALAB_ALLOW_POWER=1   # выключение, перезагрузка, перезапуск SSH
python3 agent.py
```

В приложении укажите `http://<IP-сервера>:8787` и этот токен. Агент слушает
`0.0.0.0:8787`; не открывайте порт в интернет без reverse proxy и HTTPS.
Токены в приложении хранятся в приватных `SharedPreferences` — для домашней
сети этого достаточно, для внешнего доступа используйте HTTPS и отдельный
токен.

### Ручная установка (OpenRC)

Обычно не нужна: используй `install.sh` выше. Но если ставишь вручную на
Alpine + OpenRC, зарегистрируй сервис так:

```sh
sudo cp server/annalab-agent.initd /etc/init.d/annalab-agent
sudo cp server/annalab-agent.confd /etc/conf.d/annalab-agent
sudo sh -c 'sed -i "s|^export ANNALAB_TOKEN=.*|export ANNALAB_TOKEN=\"<токен>\"|" /etc/conf.d/annalab-agent'
sudo mkdir -p /var/lib/annalab /var/log
sudo touch /var/log/annalab-agent.log && sudo chmod 0640 /var/log/annalab-agent.log
sudo rc-update add annalab-agent default
sudo rc-service annalab-agent start
```

После этого агент автоматически запустится при загрузке:

```sh
sudo rc-service annalab-agent status
sudo rc-service annalab-agent restart
```

Проверка из приложения: `http://<IP-сервера>:8787/api/v1/status` с заголовком
`Authorization: Bearer <токен>`.

Если панель после перезагрузки не поднимается, смотрите статус и лог агента:

```sh
sudo rc-service annalab-agent status
sudo tail -n 50 /var/log/annalab-agent.log
```

### Контракт API

Все ответы — JSON. Авторизация: `Authorization: Bearer <токен>`.

```http
GET /api/v1/status
```
```json
{
  "name": "home",
  "host": "home · 192.168.1.10",
  "os": "Debian 12 · ядро 6.6.12",
  "uptimeSeconds": 3212430,
  "cpu": { "usage": 18.4 },
  "load": [0.42, 0.51, 0.48],
  "memory": { "used": 6120000000, "total": 17179869184 },
  "disk": { "used": 442381631488, "total": 999653638144 },
  "network": { "rxRate": 1200000, "txRate": 90000, "rxTotal": 197568495616 },
  "services": { "running": 7, "total": 9 },
  "updatedAt": 1796326862000,
  "events": [
    { "title": "Резервная копия готова", "detail": "43 ГБ", "tone": "ok", "time": 1796319662000 }
  ]
}
```

```http
GET  /api/v1/services
POST /api/v1/services/{id}/action   {"action":"start|stop|restart"}
GET  /api/v1/files?path=/
GET  /api/v1/files/content?path=/README.md
POST /api/v1/command                 {"command":"uptime"}
POST /api/v1/power                   {"action":"reboot|shutdown|restart-ssh"}
```

Питание выполняет агент на сервере. Для `reboot` и `shutdown` ответ приходит
сразу, а команда запускается через две секунды, чтобы приложение успело
получить подтверждение. `restart-ssh` перезапускает службу `sshd` (OpenRC,
systemd, runit или SysV) и возвращает результат сразу. Пароль SSH в приложении
не хранится: доступ к питанию защищён токеном агента, а `ANNALAB_ALLOW_POWER`
включает или выключает эту возможность.

Служба:
```json
{
  "id": "immich",
  "name": "Immich",
  "image": "immich/server:release",
  "status": "running",
  "cpu": 1.4,
  "memory": 1488977920,
  "uptime": "12 д",
  "ports": "2283"
}
```

Файл:
```json
{ "name": "README.md", "path": "/README.md", "type": "file",
  "size": 2140, "modified": 1796326862000, "binary": false }
```

Файл целиком:
```json
{ "path": "/README.md", "binary": false, "size": 2140, "content": "# Annalab..." }
```

Команда:
```json
{ "output": " 19:41:02 up 37 days...", "exitCode": 0 }
```

Коды ошибок, которые показывает приложение: `NET-01` (обрыв), `NET-02`
(таймаут), `NET-03` (адрес не найден), `NET-04` (TLS), `HTTP-401/403`,
`HTTP-404`, `HTTP-5xx`, `DATA-01` (ответ не по контракту), `CFG-01/02`
(настройки).

## Дизайн

- роли цветов и две темы, без случайных hex в экранах;
- карточки 24 dp с тоном и 1 px обводкой, без теней; тень только у плавающей
  навигации, диалога и тоста;
- скругления `100 / 24 / 16`, цели 44 dp, навигация — капсула с 48 dp-стопами;
- типографика 28 / 20 / 16 / 14 / 13 / 12 / 11, только 400 и 500;
- движение: 420 ms на вход экрана, 320 ms на диалог, `decelerate`; уважается
  системное отключение анимаций;
- русский интерфейс: глаголы в императиве, коды ошибок — отдельной тихой
  плашкой, которую можно скопировать;
- ссылки и пути — моноширинным, числа — с `tnum`.

Палитра взята из приложенного рисунка:

| Роль | Цвет |
|---|---|
| фон рисунка → `accentIcon` | `#75B2CA` |
| силуэт → `primary` | `#29518A` |
| глубокая ночь → `surface` (тёмная тема) | `#081722` |

Из того же файла сделаны круглая аватарка в приложении и иконка запуска:
`RDT_20261202_2115053784759206881227555.jpg` → `res/drawable-nodpi/avatar.jpg`
и `res/mipmap-*/ic_launcher.png` + adaptive icon. Никаких сторонних
иллюстраций в проекте нет.

## Структура

```
app/src/main/java/ru/annalab/server/
├── MainActivity.java          оболочка, статус-бар, навигация, Host
├── data/                      Prefs, Server, ApiClient, Repository, DemoData, модели
├── screens/                   пять экранов и первый запуск
├── ui/                        Palette, Ui, AvatarView, RingView, StatBar, Dialogs
└── util/Format.java           байты, проценты, даты, склонения
install.sh                     установщик агента (systemd/OpenRC/runit/SysV)
server/agent.py                агент для Linux
server/annalab-agent.initd     OpenRC init-скрипт для ручной установки
server/annalab-agent.confd     конфиг для ручной установки (токен, порты)
tools/build.sh                 сборка без Gradle
tools/install-agent.sh         совместимость: вызывает install.sh
```

## Ограничения

- Загрузки и скачивания файлов нет: приложение показывает текст и копирует его.
- После выключения сервер нужно включить вручную; приложение не умеет Wake-on-LAN.
- Токены хранятся в обычных приватных настройках, без Keystore-шифрования;
  у каждого сохранённого сервера свой токен.
- HTTP на LAN разрешён намеренно (`usesCleartextTraffic`); для внешнего
  доступа ставьте HTTPS.
- Команды на агенте выключены, пока не выставлен `ANNALAB_ALLOW_SHELL=1`.
- Питание на агенте выключено, пока не выставлен `ANNALAB_ALLOW_POWER=1`.
