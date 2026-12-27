# Prometheus — сбор метрик и алерты

Подпроект зонтичного репозитория `my-bank-app-sprint-11` с конфигурацией Prometheus
(по ТЗ все конфигурационные файлы Prometheus хранятся в подпроекте `prometheus`).

## Состав

| Файл | Назначение |
|------|------------|
| `prometheus.yml` | Глобальные настройки и scrape-конфигурации: 6 приложений + self-scrape |
| `alerts.rules.yml` | 5 правил алертов по HTTP- и бизнес-метрикам |

## Запуск

Отдельно не запускается — сервис `prometheus` (образ `prom/prometheus:v3.2.1`) поднимается
корневым `docker-compose.yml`; файлы монтируются в `/etc/prometheus`:

```powershell
docker compose up -d prometheus
```

UI: http://localhost:9090 · Targets: http://localhost:9090/targets · Alerts: http://localhost:9090/alerts

## Scrape-таргеты

Интервал сбора — 15s, путь метрик у приложений — `/actuator/prometheus`.

| Job | Target |
|-----|--------|
| prometheus | localhost:9090 |
| gateway-service | host.docker.internal:30090 |
| front-ui | host.docker.internal:30080 |
| accounts-service | host.docker.internal:30081 |
| cash-service | host.docker.internal:30082 |
| transfer-service | host.docker.internal:30083 |
| notifications-service | host.docker.internal:30084 |

Метка `application` приходит из самих сервисов (`management.metrics.tags.application`);
статические labels в scrape-конфигурациях не задаются, чтобы избежать конфликта
`application` / `exported_application`.

## Алерты

Алерты реализованы в Prometheus (ТЗ допускает Prometheus или Grafana). Срабатывания
видны в UI `/alerts` (PENDING → FIRING). Alertmanager не используется — маршрутизация
уведомлений в ТЗ не требуется.

| Алерт | Условие | for | Severity |
|-------|---------|-----|----------|
| HighHttp5xxErrorRate | rate 5xx > 0.1 req/s (по application) | 1m | critical |
| HighHttpLatencyP95 | p95 HTTP > 1.5 s (по application) | 1m | warning |
| HighFailedWithdrawals | ≥ 3 неуспешных снятия за 5m (по login) | 30s | warning |
| HighFailedTransfers | ≥ 3 неуспешных перевода за 5m (по паре логинов) | 30s | warning |
| NotificationDeliveryFailure | ≥ 1 сбой уведомления за 5m (по login) | 30s | critical |

## Проверка конфигурации

Из корня репозитория:

```powershell
docker run --rm -v "${PWD}/prometheus:/etc/prometheus:ro" prom/prometheus:v3.2.1 promtool check config /etc/prometheus/prometheus.yml
```

Ожидаемый результат: `SUCCESS: 1 rule files found`, `SUCCESS: 5 rules found`.

## Примечания

- Таргеты становятся UP после того, как сервисы экспонируют `/actuator/prometheus`
  (зависимость `micrometer-registry-prometheus` + exposure в конфигурации);
  `notifications-service` дополнительно требует web-порт 8084.
- Персентили HTTP (`http_server_requests_seconds_bucket`) появляются после включения
  `management.metrics.distribution.percentiles-histogram.http.server.requests: true`.
- Бизнес-счётчики `bank_cash_withdraw_failed_total`, `bank_transfer_failed_total`,
  `bank_notification_failed_total` публикуются сервисами и до их появления алерты
  по ним неактивны (нет данных — нет срабатываний).
