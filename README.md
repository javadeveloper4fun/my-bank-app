# My Bank App (Sprint 11)

Учебный многомодульный банковский проект на Spring Boot / Spring Cloud с интеграцией Apache Kafka и стеком наблюдаемости (Zipkin, Prometheus, Grafana, ELK: Elasticsearch + Logstash + Kibana).

## Что реализовано

Банковское микросервисное приложение «Банк» с веб-интерфейсом для работы:

- Регистрация аккаунта своего банка (фамилия, имя, дата рождения);
- Внесение и снятие виртуальных денег;
- Перевод виртуальных денег на свой или другой аккаунт;
- Отправка уведомлений через Apache Kafka вместо REST-вызовов.

## Архитектура

Приложение состоит из 5 частей: фронт (Front UI) и 4 микросервиса, доступ к которым идёт через Gateway API. Взаимодействие с сервисом Notifications происходит **через Kafka** (без REST).

- **Front UI** - веб-интерфейс с серверной HTML-отрисовкой, доступный после аутентификации через Keycloak (Authorization Code Flow).
- **Accounts** - микросервис аккаунтов: хранение профилей и балансов, внутренний API для пополнения/снятия/перевода. Реализован Transactional Outbox: события PROFILE_UPDATE, DEPOSIT, WITHDRAW и TRANSFER записываются в outbox в одной транзакции с изменением баланса/профиля и затем публикуются в Kafka.
- **Cash** - пополнение и снятие средств через внутренний API Accounts (без событий в Kafka).
- **Transfer** - переводы между счетами через внутренний API Accounts (без событий в Kafka).
- **Notifications** - чтение событий уведомлений из топика Kafka и идемпотентное сохранение в БД по eventId (at-least-once, подтверждение offset после сохранения, DLT для сбойных сообщений).

Все сервисы регистрируются в Eureka (Service Discovery), получают конфигурацию из Config Server, проходят аутентификацию через Keycloak (OAuth 2.0). Фронт и микросервисы взаимодействуют через Spring Cloud Gateway с пробросом пользовательского JWT-токена (Token Relay).

## Взаимодействие через Kafka

Микросервисы публикуют события в общий топик `bank.notifications`, сервис Notifications читает их оттуда.

| Продюсер | Событие | Топик | Семантика |
|----------|---------|-------|-----------|
| Accounts | PROFILE_UPDATE / DEPOSIT / WITHDRAW / TRANSFER | `bank.notifications` | at-least-once |

События DEPOSIT, WITHDRAW и TRANSFER создаются в accounts-service по результату внутренних операций, инициированных cash-service и transfer-service.

- Предсказуемо unordered delivery (порядок не гарантируется).
- На стороне Notifications чтение с отключенным автокоммитом offset (enable-auto-commit=false, подтверждение только после сохранения в БД).
- Повторная доставка события с тем же eventId не создаёт дубль уведомления (идемпотентное сохранение по уникальному event_id).
- При остановке/перезапуске Kafka сообщения топиков не удаляются (volume `kafka_data`).

## Сервисы и порты

| Сервис | Порт | Назначение |
|--------|------|------------|
| discovery-server | 8761 | Eureka Service Discovery |
| config-server | 8888 | Spring Cloud Config Server |
| gateway-service | 8090 | API Gateway, авторизация, JWT Resource Server, Token Relay |
| front-ui | 8080 | Веб-интерфейс, OAuth2 Authorization Code login |
| accounts-service | 8081 | Профиль, счёт, операции, Transactional Outbox -> Kafka |
| cash-service | 8082 | Пополнение/снятие через accounts-service |
| transfer-service | 8083 | Переводы между счетами через accounts-service |
| notifications-service | 8084 | Чтение событий, идемпотентное сохранение, DLT, сбор метрик /actuator/prometheus |
| kafka | 9092 | Apache Kafka broker (KRaft), топик `bank.notifications` |
| postgres | 5434 | PostgreSQL 16, схемы `accounts`, `notifications` |
| keycloak | 8180 | Сервер авторизации OAuth 2.0, realm `bank-realm` |
| zipkin | 9411 | Распределённый трейсинг (W3C traceparent, HTTP + DB + Kafka) |
| prometheus | 9090 | Сбор метрик /actuator/prometheus и вычисление правил алертов (`prometheus/alerts.rules.yml`) |
| grafana | 3000 | Преднастроенные дашборды HTTP/JVM и бизнес-метрик (`grafana/dashboards/`), вход `admin` / `admin` |
| elasticsearch | 9200 | Хранение индексов логов `bank-logs-YYYY.MM.dd` |
| logstash | 5000 | Приём JSON-логов по TCP (`logstash-logback-encoder`) и маскирование секретов/токенов |
| kibana | 5601 | Просмотр и фильтрация логов по `traceId` |

## Топики Kafka

| Топик | Назначение | Продюсер | Consumer |
|-------|------------|-----------|----------|
| `bank.notifications` | События уведомлений (3 партиции) | accounts-service | notifications-service |
| `bank.notifications.DLT` | Dead Letter Topic для сбойных сообщений (1 партиция) | notifications-service (DeadLetterPublishingRecoverer) | - (ручной разбор / мониторинг) |

## Подпроекты наблюдаемости

- `zipkin/` — описание развёртывания Zipkin и сценариев проверки распределённых трейсов.
- `prometheus/` — конфигурация scrape (`prometheus/prometheus.yml`) и правила алертов (`prometheus/alerts.rules.yml`).
- `grafana/` — provisioning datasource/дашбордов и JSON-дашборды (`grafana/dashboards/http-jvm-observability.json`, `grafana/dashboards/bank-business-metrics.json`).
- `elk/` — конфигурация Elasticsearch/Logstash/Kibana (`elk/logstash/pipeline/logstash.conf` маскирует секреты/токены).

Настроенные бизнес-метрики (Micrometer/Prometheus):
- `bank_cash_withdraw_failed_total` — неуспешные снятия (cash-service).
- `bank_transfer_failed_total` — неуспешные переводы (transfer-service).
- `bank_notification_failed_total` — сбои доставки/обработки уведомлений (accounts-service/notifications-service).

Правила алертов Prometheus (5):
- `HighHttp5xxErrorRate` — высокий процент HTTP 5xx.
- `HighHttpLatencyP95` — высокий p95 latency.
- `HighFailedWithdrawals` — рост неуспешных снятий.
- `HighFailedTransfers` — рост неуспешных переводов.
- `NotificationDeliveryFailure` — сбои доставки уведомлений.

## Архитектурные решения

- Service Discovery (Eureka)
- Externalized Configuration (Spring Cloud Config Server)
- API Gateway + JWT Token Relay
- OAuth2: Authorization Code (фронт) и Client Credentials (сервисное взаимодействие)
- JWT Resource Server на всех микросервисах (кроме Notifications - взаимодействие только через Kafka)
- Database per Service (схемы `accounts` и `notifications` в одной PostgreSQL)
- Circuit Breaker (Resilience4j) для сервисных вызовов
- Transactional Outbox (Accounts -> Kafka): события создаются в одной транзакции с изменением данных
- Spring Kafka (продюсер, консьюмер, at-least-once, ручное подтверждение offset, идемпотентность по eventId, DLT)
- Spring Cloud Contract (контрактные тесты)
- Docker + Docker Compose (один сервис на контейнер, отдельный сервис Kafka и volume)

## Тестовые пользователи

- `ivan` / `password`
- `petr` / `password`

Преднастроенные аккаунты и роли находятся в `keycloak/bank-realm.json`.

## Как собрать и запустить

### Сборка (из корня проекта)

```powershell
.\mvnw.cmd package -DskipTests
```

### Запуск через Docker Compose

```powershell
docker compose up -d --build
```

После запуска все сервисы доступны по адресам:

- Front UI: http://localhost:8080
- Eureka: http://localhost:8761
- Gateway: http://localhost:8090
- Keycloak: http://localhost:8180
- Kafka: localhost:9092
- Zipkin: http://localhost:9411
- Prometheus: http://localhost:9090
- Grafana: http://localhost:3000 (admin / admin)
- Kibana: http://localhost:5601

### Проверка статуса сервисов

```powershell
docker compose ps
```

### Проверка топиков Kafka

```powershell
# Список топиков
docker exec -it bank-kafka /opt/kafka/bin/kafka-topics.sh --list --bootstrap-server localhost:9092

# Потребление сообщений из топика bank.notifications
docker exec -it bank-kafka /opt/kafka/bin/kafka-console-consumer.sh --bootstrap-server localhost:9092 --topic bank.notifications --from-beginning --timeout-ms 10000
```

### Остановка

```powershell
docker compose stop
```

Полная очистка (удаление контейнеров и томов):

```powershell
docker compose down -v
```

## Проверка наблюдаемости после запуска `docker compose up -d --build`

### Zipkin (http://localhost:9411)
1. Выполните операцию перевода/снятия в UI (http://localhost:8080).
2. Нажмите **Run Query** в Zipkin, откройте трейс и проверьте цепочку спанов (`front-ui -> gateway-service -> transfer-service/cash-service -> accounts-service -> DB`, а также асинхронный трейс `accounts-service -> bank.notifications -> notifications-service -> DB`).
3. Скопируйте `traceId` для проверки в Kibana.

### Prometheus (http://localhost:9090)
1. Откройте `/targets` и убедитесь, что все 7 таргетов сервисов в статусе `UP`.
2. Откройте `/alerts` и убедитесь, что 5 правил загружены.
3. Выполните попытку снятия суммы больше баланса 3 раза, затем убедитесь, что `bank_cash_withdraw_failed_total{login="ivan"}` вырос и алерт `HighFailedWithdrawals` перешёл в `PENDING`/`FIRING`.

### Grafana (http://localhost:3000, admin / admin)
1. Откройте **Dashboards -> My Bank App**.
2. Проверьте дашборды **My Bank App — HTTP & JVM Metrics** и **My Bank App — Business Metrics**.

### Kibana (http://localhost:5601)
1. Откройте **Stack Management -> Data Views -> Create data view** (`Name: bank-logs`, `Index pattern: bank-logs-*`, `Timestamp field: @timestamp`).
2. В **Discover** выполните поиск `traceId: "<скопированный traceId>"` и убедитесь, что отображаются логи всех задействованных сервисов.

## Ручная проверка

1. Открыть `http://localhost:8080`, войти как `ivan` / `password`.
2. Отредактировать профиль (имя, дата рождения). Проверить ошибку при возрасте < 18 лет.
3. Пополнить счёт, выполнить снятие, затем попытаться снять сумму больше баланса (ожидаемая ошибка «Недостаточно средств на счёте»).
4. Выполнить перевод пользователю `petr`, войти как `petr` / `password` и проверить баланс.
5. Проверить уведомления в БД:
   ```powershell
   docker exec -it bank-postgres psql -U bank_user -d bank_db -c "SELECT * FROM notifications.notification ORDER BY id DESC LIMIT 20;"
   ```
6. Проверить сообщения в топике Kafka (см. раздел «Проверка топиков Kafka»).
7. Выйти из системы и проверить, что SSO-logout Keycloak срабатывает.

## Тесты

Проект покрыт юнитными, интеграционными и контрактными тестами (JUnit 5, Spring Boot Test, Spring Cloud Contract, Spring Kafka Test с `@EmbeddedKafka`).

Запуск всех проверок:

```powershell
.\mvnw.cmd verify
```

Запуск только тестов:

```powershell
.\mvnw.cmd test
```
