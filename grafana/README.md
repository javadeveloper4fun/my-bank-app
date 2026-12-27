# Подпроект Grafana — визуализация метрик

Назначение: автоматическое подключение источника данных Prometheus и загрузка дашбордов HTTP, JVM и бизнес-метрик приложения «Банк» (Sprint 12).

## Состав

- `provisioning/datasources/prometheus.yml` — автоматическая регистрация Prometheus (`http://prometheus:9090`, `uid: prometheus`).
- `provisioning/dashboards/dashboards.yml` — провайдер автозагрузки JSON-дашбордов из `/var/lib/grafana/dashboards`.
- `dashboards/` — JSON-описания дашбордов (`http-jvm-observability.json`, `bank-business-metrics.json`).

## Как применяется

Провижининг подключается при старте контейнера Grafana (docker-compose) монтированием
`./grafana/provisioning:/etc/grafana/provisioning:ro` и `./grafana/dashboards:/var/lib/grafana/dashboards:ro`.
Дашборды ссылаются на источник данных по `uid: prometheus`.

## Порты и доступ

| Сервис | Порт контейнера | Порт хоста | Логин / Пароль по умолчанию |
|--------|-----------------|------------|-----------------------------|
| Grafana UI | 3000 | 3000 | `admin` / `admin` |

После запуска `docker-compose` интерфейс доступен по адресу `http://localhost:3000`.

## Метрики из Kubernetes

Микросервисы разворачиваются в Kubernetes как Deployment с NodePort (30081–30084, 30090). Prometheus скрейпит метрики через `host.docker.internal:<nodePort>`. Дашборды Grafana ссылаются на источник данных Prometheus по `uid: prometheus` и отображают HTTP, JVM и бизнес-метрики приложений после начала трафика.
