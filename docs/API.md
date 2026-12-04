# API агента Annalab

Все ответы — JSON. Авторизация: `Authorization: Bearer <токен>`.

## Состояние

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

## Службы

```http
GET /api/v1/services
POST /api/v1/services/{id}/action   {"action":"start|stop|restart"}
```

Пример службы:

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

## Файлы

```http
GET /api/v1/files?path=/
GET /api/v1/files/content?path=/README.md
```

Файл в списке:

```json
{ "name": "README.md", "path": "/README.md", "type": "file",
  "size": 2140, "modified": 1796326862000, "binary": false }
```

Файл целиком:

```json
{ "path": "/README.md", "binary": false, "size": 2140, "content": "# Annalab..." }
```

## Команда

```http
POST /api/v1/command   {"command":"uptime"}
```

```json
{ "output": " 19:41:02 up 37 days...", "exitCode": 0 }
```

## Питание

```http
POST /api/v1/power   {"action":"reboot|shutdown|restart-ssh"}
```

Питание выполняет агент на сервере. Для `reboot` и `shutdown` ответ приходит
сразу, а команда запускается через две секунды, чтобы приложение успело
получить подтверждение. `restart-ssh` перезапускает службу `sshd` (OpenRC,
systemd, runit или SysV) и возвращает результат сразу. Пароль SSH в приложении
не хранится: доступ к питанию защищён токеном агента, а `ANNALAB_ALLOW_POWER`
включает или выключает эту возможность.

## Коды ошибок

Приложение показывает:

| Код | Причина |
|---|---|
| `NET-01` | обрыв соединения |
| `NET-02` | таймаут |
| `NET-03` | адрес не найден |
| `NET-04` | ошибка TLS |
| `HTTP-401/403` | неверный или недостаточный токен |
| `HTTP-404` | путь не найден |
| `HTTP-5xx` | ошибка агента |
| `DATA-01` | ответ не по контракту |
| `CFG-01/02` | ошибка настроек |
