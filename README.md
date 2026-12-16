# My Bank App (Sprint 10)

Учебный многомодульный банковский проект на Spring Boot / Spring Cloud с интеграцией Apache Kafka.

## Что реализовано

Микросервисное приложение «Банк» с веб-интерфейсом для клиента:

- редактирование данных своего аккаунта (фамилия, имя, дата рождения);
- пополнение и снятие виртуальных денег;
- перевод виртуальных денег на счёт другого клиента;
- отправка уведомлений через Apache Kafka вместо REST-вызовов.

## Архитектура

Приложение состоит из 5 частей: фронт (Front UI) и 4 микросервиса, которые общаются через Gateway API. Взаимодействие с сервисом Notifications происходит **через Kafka** (без REST).

- **Front UI** — веб-интерфейс с клиентской HTML-страницей, доступной после аутентификации через Keycloak (Authorization Code Flow).
- **Accounts** — микросервис аккаунтов: хранение профилей и балансов, внутреннее API для пополнения/снятия/перевода. Владелец Transactional Outbox: события PROFILE_UPDATE, DEPOSIT, WITHDRAW и TRANSFER пишутся в outbox в одной транзакции с изменением баланса/профиля и затем публикуются в Kafka.
- **Cash** — пополнение и снятие средств через внутреннее API Accounts (без собственной БД и Kafka).
- **Transfer** — переводы между счетами через внутреннее API Accounts (без собственной БД и Kafka).
- **Notifications** — чтение событий уведомлений из топика Kafka и идемпотентное сохранение в БД по eventId (at-least-once, подтверждение оффсета после сохранения, DLT для сбойных сообщений).

Все сервисы регистрируются в Eureka (Service Discovery), получают конфигурацию из Config Server, проходят аутентификацию через Keycloak (OAuth 2.0). Фронт и микросервисы взаимодействуют через Spring Cloud Gateway с пробросом пользовательского JWT-токена (Token Relay).

## Взаимодействие через Kafka

Микросервисы публикуют события в общий топик `bank.notifications`, сервис Notifications читает из него.

| Продюсер | Событие | Топик | Семантика |
|----------|---------|-------|-----------|
| Accounts | PROFILE_UPDATE / DEPOSIT / WITHDRAW / TRANSFER | `bank.notifications` | at-least-once |

События DEPOSIT, WITHDRAW и TRANSFER создаются в accounts-service при выполнении внутренних операций, инициированных cash-service и transfer-service.

- Допускается unordered delivery (порядок не гарантируется).
- При рестарте Notifications читает с последнего прочитанного оффсета (enable-auto-commit=false, подтверждение вручную после сохранения в БД).
- Повторная доставка события с тем же eventId не создает дубликат уведомления (идемпотентное сохранение по уникальному event_id).
- При остановке/перезапуске Kafka содержимое топиков не удаляется (volume `kafka_data`).

## Сервисы и порты

| Сервис | Порт | Назначение |
|--------|------|------------|
| discovery-server | 8761 | Eureka Service Discovery |
| config-server | 8888 | Spring Cloud Config Server |
| gateway-service | 8090 | API Gateway, маршрутизация, JWT Resource Server, Token Relay |
| front-ui | 8080 | Веб-интерфейс, OAuth2 Authorization Code login |
| accounts-service | 8081 | Профили, счета, балансы, Transactional Outbox → Kafka |
| cash-service | 8082 | Пополнение/снятие через accounts-service |
| transfer-service | 8083 | Переводы между счетами через accounts-service |
| notifications-service | — | Чтение событий, идемпотентное сохранение, DLT (non-web) |
| kafka | 9092 | Apache Kafka broker (KRaft), топик `bank.notifications` |
| postgres | 5434 | PostgreSQL 16, схемы `accounts`, `notifications` |
| keycloak | 8180 | Сервер авторизации OAuth 2.0, realm `bank-realm` |

## Топики Kafka

| Топик | Назначение | Продюсеры | Consumer |
|-------|------------|-----------|----------|
| `bank.notifications` | События уведомлений (3 партиции) | accounts-service | notifications-service |
| `bank.notifications.DLT` | Dead Letter Topic для сбойных сообщений (1 партиция) | notifications-service (DeadLetterPublishingRecoverer) | — (ручной разбор / мониторинг) |

## Реализованные паттерны

- Service Discovery (Eureka)
- Externalized Configuration (Spring Cloud Config Server)
- API Gateway + JWT Token Relay
- OAuth2: Authorization Code (фронт) и Client Credentials (межсервисное взаимодействие)
- JWT Resource Server во всех микросервисах (кроме Notifications — взаимодействие только через Kafka)
- Database per Service (схемы `accounts` и `notifications` в одной PostgreSQL)
- Circuit Breaker (Resilience4j) для межсервисных вызовов
- Transactional Outbox (Accounts → Kafka): события создаются в одной транзакции с изменением баланса
- Spring Kafka (продюсер, консьюмер, at-least-once, ручное подтверждение оффсета, идемпотентность по eventId, DLT)
- Spring Cloud Contract (контрактные тесты)
- Docker + Docker Compose (один сервис на контейнер, отдельный сервис Kafka с volume)

## Тестовые пользователи

- `ivan` / `password`
- `petr` / `password`

Преднастроенные клиенты и роли находятся в `keycloak/bank-realm.json`.

## Как собрать и запустить

### Сборка (все микросервисы одной командой)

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

### Проверка статуса сервисов

```powershell
docker compose ps
```

### Проверка топика Kafka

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

## Ручная проверка

1. Открыть `http://localhost:8080`, войти как `ivan` / `password`.
2. Отредактировать профиль (имя, дата рождения). Проверить ошибку при возрасте < 18 лет.
3. Пополнить счёт, выполнить снятие, затем попытаться снять сумму больше баланса (ожидается ошибка «Недостаточно средств на счете»).
4. Выполнить перевод пользователю `petr`, войти как `petr` / `password` и проверить баланс.
5. Проверить уведомления в БД:
   ```powershell
   docker exec -it bank-postgres psql -U bank_user -d bank_db -c "SELECT * FROM notifications.notification ORDER BY id DESC LIMIT 20;"
   ```
6. Проверить сообщения в топике Kafka (см. раздел «Проверка топика Kafka»).
7. Выйти из системы и проверить, что SSO-сессия Keycloak завершается.

## Тесты

Проект покрыт модульными, интеграционными и контрактными тестами (JUnit 5, Spring Boot Test, Spring Cloud Contract, Spring Kafka Test с `@EmbeddedKafka`).

Запуск всех проверок:

```powershell
.\mvnw.cmd verify
```

Запуск только тестов:

```powershell
.\mvnw.cmd test
```
