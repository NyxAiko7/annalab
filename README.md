<p align="center">
  <img src="playstore_icon.png" width="96" height="96" alt="Annalab">
</p>

<h1 align="center">Annalab</h1>

<p align="center">
  Пульт для домашнего сервера на Android.<br>
  Java, без AndroidX и без внешних зависимостей.
</p>

<p align="center">
  <a href="https://github.com/NyxAiko7/annalab/releases/latest"><img alt="Release" src="https://img.shields.io/github/v/release/NyxAiko7/annalab?label=release&color=29518A"></a>
  <img alt="Android 8.0+" src="https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white">
  <img alt="Java 17" src="https://img.shields.io/badge/Java-17-orange">
  <img alt="Min SDK 26" src="https://img.shields.io/badge/minSdk-26-29518A">
</p>

<p align="center">
  <img src="screenshot.jpg" width="300" alt="Скриншот Annalab">
</p>

Annalab показывает состояние сервера, контейнеры, файлы и консоль. Через
агента можно запускать и останавливать службы, выполнять команды, скачивать и
загружать файлы, смотреть фотографии, перезагружать и выключать сервер.
Поддерживается несколько серверов, быстрое переключение между ними,
уведомления о событиях и деморежим без агента.

## Скачать

1. Откройте [последний релиз](https://github.com/NyxAiko7/annalab/releases/latest).
2. Скачайте `Annalab-debug.apk`.
3. Установите APK на телефон.

Сборка отладочная (debug-подпись). Для магазина нужна отдельная release-подпись.

## Возможности

| Вкладка | Что делает |
|---|---|
| **Обзор** | приветствие, кольцо ЦП, аптайм, нагрузка, память, диск, сеть, события, питание и перезапуск SSH |
| **Службы** | список контейнеров, фильтр «Все / Работают / Остановлены», запуск, остановка, перезапуск |
| **Файлы** | папки, текстовые файлы, скачивание и загрузка через системный выбор файлов, просмотр фото с масштабированием |
| **Консоль** | команды через агент, быстрые команды `uptime`, `df -h`, `free -m`, `docker ps` |
| **Настройки** | серверы, адрес, токен, деморежим, проверка связи, тема, уведомления |

На первом запуске приложение просит адрес агента и токен. Можно сразу открыть
демо без сервера.

Сервер переключается нажатием на его имя в шапке. Уведомления проверяют все
серверы каждые 15 минут и сообщают о недоступности, остановленных службах,
заполнении диска и памяти. На Android 13+ приложение запросит разрешение на
уведомления. Файлы сохраняются и выбираются через SAF, поэтому разрешения на
хранилище не нужны.

## Агент

`server/agent.py` — HTTP-мост на стандартной библиотеке Python. Токен
обязателен. Команды и питание выключены по умолчанию.

### Установка на сервер

```bash
git clone https://github.com/NyxAiko7/annalab.git
cd annalab
sudo ./install.sh
```

Установщик сам запросит sudo, сгенерирует токен, настроит автозапуск и покажет
адрес для приложения. Поддерживаются systemd, OpenRC, runit и SysV init.

На Alpine сначала установите bash:

```sh
apk add bash
```

Управление:

```bash
sudo ./install.sh status
sudo ./install.sh update
sudo ./install.sh uninstall          # оставить настройки
sudo ./install.sh uninstall --purge  # удалить всё
```

Полезные переменные окружения:

| Переменная | Назначение | По умолчанию |
|---|---|---|
| `ANNALAB_TOKEN` | токен доступа | генерируется |
| `ANNALAB_PORT` | порт HTTP | `8787` |
| `ANNALAB_BIND` | адрес прослушивания | `0.0.0.0` |
| `ANNALAB_ROOT` | корень для вкладки «Файлы» | домашняя папка |
| `ANNALAB_ALLOW_SHELL` | разрешить консоль | `0` |
| `ANNALAB_ALLOW_POWER` | разрешить питание/перезапуск SSH | `1` |
| `ANNALAB_ALLOW_UPLOAD` | разрешить загрузку файлов | `1` |
| `ANNALAB_MAX_UPLOAD_MB` | максимальный размер загружаемого файла, МиБ | `2048` |
| `ANNALAB_INIT` | принудительный init | авто |

Все опции: `./install.sh --help`.

### Ручной запуск

```bash
cd server
export ANNALAB_TOKEN="$(openssl rand -hex 24)"
export ANNALAB_ROOT="$HOME"
export ANNALAB_ALLOW_SHELL=1
export ANNALAB_ALLOW_POWER=1
python3 agent.py
```

В приложении укажите `http://<IP-сервера>:8787` и этот токен. Не открывайте
порт в интернет без reverse proxy и HTTPS.

### Ручная установка (OpenRC)

```sh
sudo cp server/annalab-agent.initd /etc/init.d/annalab-agent
sudo cp server/annalab-agent.confd /etc/conf.d/annalab-agent
sudo sh -c 'sed -i "s|^export ANNALAB_TOKEN=.*|export ANNALAB_TOKEN=\"<токен>\"|" /etc/conf.d/annalab-agent'
sudo mkdir -p /var/lib/annalab /var/log
sudo touch /var/log/annalab-agent.log && sudo chmod 0640 /var/log/annalab-agent.log
sudo rc-update add annalab-agent default
sudo rc-service annalab-agent start
```

Проверка:

```sh
sudo rc-service annalab-agent status
sudo tail -n 50 /var/log/annalab-agent.log
```

## API

Все ответы — JSON. Авторизация: `Authorization: Bearer <токен>`.

| Метод | Путь | Назначение |
|---|---|---|
| `GET` | `/api/v1/status` | состояние сервера |
| `GET` | `/api/v1/services` | список служб |
| `POST` | `/api/v1/services/{id}/action` | `start` / `stop` / `restart` |
| `GET` | `/api/v1/files?path=/` | список файлов |
| `GET` | `/api/v1/files/content?path=/README.md` | содержимое файла |
| `GET` | `/api/v1/files/raw?path=/photo.jpg` | скачивание файла |
| `POST` | `/api/v1/files/upload?path=/tmp&name=photo.jpg` | загрузка файла |
| `POST` | `/api/v1/command` | команда |
| `POST` | `/api/v1/power` | `reboot` / `shutdown` / `restart-ssh` |

Подробный контракт с примерами ответов: [docs/API.md](docs/API.md).

## Сборка

Нужны Android SDK и JDK 17+.

```bash
tools/build.sh
adb install -r Annalab-debug.apk
```

`tools/build.sh` использует `aapt2`, `javac`, `d8`, `zipalign` и `apksigner`.
SDK ищется в `ANDROID_HOME`, `ANDROID_SDK_ROOT`, `local.properties` или
`~/Android/Sdk`.

Проект также открывается в Android Studio (AGP 8.7.3, Gradle wrapper 8.10.2,
`compileSdk 36`, `minSdk 26`, `targetSdk 36`).

## Дизайн

- две темы, роли цветов без случайных hex в экранах;
- карточки 24 dp, обводка 1 px, без теней; тень только у навигации, диалога и тоста;
- скругления `100 / 24 / 16`, цели 44 dp;
- типографика 28 / 20 / 16 / 14 / 13 / 12 / 11, веса 400 и 500;
- анимации 420 ms / 320 ms, `decelerate`, с учётом системного отключения анимаций.

Палитра:

| Роль | Цвет |
|---|---|
| фон рисунка → `accentIcon` | `#75B2CA` |
| силуэт → `primary` | `#29518A` |
| глубокая ночь → `surface` (тёмная тема) | `#081722` |

## Структура

```text
app/src/main/java/ru/annalab/server/
├── MainActivity.java          оболочка, статус-бар, навигация
├── data/                      Prefs, Server, ApiClient, Repository, DemoData, модели
├── screens/                   экраны и первый запуск
├── ui/                        Palette, Ui, AvatarView, RingView, StatBar, Dialogs
└── util/Format.java           байты, проценты, даты, склонения

server/agent.py                агент для Linux
install.sh                     установщик агента (systemd/OpenRC/runit/SysV)
tools/build.sh                 сборка без Gradle
docs/API.md                    контракт API
.github/workflows/release.yml  сборка APK и релиз по тегу v*
```

## Ограничения

- Загрузка ограничена `ANNALAB_MAX_UPLOAD_MB` и требует `Content-Length`.
- Периодические проверки уведомлений система может отложить в режиме экономии
  энергии; гарантированной доставки в момент события нет.
- После выключения сервер нужно включить вручную; Wake-on-LAN не поддерживается.
- Токены хранятся в приватных `SharedPreferences` без Keystore-шифрования.
- HTTP на LAN разрешён намеренно (`usesCleartextTraffic`); для внешнего доступа нужен HTTPS.
- Команды работают только при `ANNALAB_ALLOW_SHELL=1`.
- Питание работает только при `ANNALAB_ALLOW_POWER=1`.
- Загрузка файлов работает только при `ANNALAB_ALLOW_UPLOAD=1`.
