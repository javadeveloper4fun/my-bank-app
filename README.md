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
- **Accounts** — микросервис аккаунтов: хранение профилей, балансов, внутреннее API для пополнения/снятия/перевода. Публикует события в Kafka при изменении профиля (Transactional Outbox → Kafka).
- **Cash** — пополнение и снятие средств, публикация событий DEPOSIT/WITHDRAW в Kafka.
- **Transfer** — переводы между счетами, публикация двух событий TRANSFER (отправителю и получателю) в Kafka.
- **Notifications** — чтение событий уведомлений из топика Kafka и сохранение в БД (at-least-once, подтверждение оффсета после сохранения).

Все сервисы регистрируются в Eureka (Service Discovery), получают конфигурацию из Config Server, проходят аутентификацию через Keycloak (OAuth 2.0). Фронт и микросервисы взаимодействуют через Spring Cloud Gateway с пробросом пользовательского JWT-токена (Token Relay).

## Взаимодействие через Kafka

Микросервисы публикуют события в общий топик `bank.notifications`, сервис Notifications читает из него.

| Продюсер | Событие | Топик | Семантика |
|----------|---------|-------|-----------|
| Accounts | PROFILE_UPDATE | `bank.notifications` | at-least-once |
| Cash | DEPOSIT / WITHDRAW | `bank.notifications` | at-least-once |
| Transfer | TRANSFER (отправитель + получатель) | `bank.notifications` | at-least-once |

- Допускается unordered delivery (порядок не гарантируется).
- При рестарте Notifications читает с последнего прочитанного оффсета (enable-auto-commit=false, подтверждение вручную после сохранения в БД).
- При остановке/перезапуске Kafka содержимое топиков не удаляется (volume `kafka_data`).

## Сервисы и порты

| Сервис | Порт | Назначение |
|--------|------|------------|
| discovery-server | 8761 | Eureka Service Discovery |
| config-server | 8888 | Spring Cloud Config Server |
| gateway-service | 8090 | API Gateway, маршрутизация, JWT Resource Server, Token Relay |
| front-ui | 8080 | Веб-интерфейс, OAuth2 Authorization Code login |
| accounts-service | 8081 | Профили, счета, балансы, Transactional Outbox → Kafka |
| cash-service | 8082 | Пополнение/снятие, события DEPOSIT/WITHDRAW в Kafka |
| transfer-service | 8083 | Переводы между счетами, события TRANSFER в Kafka |
| notifications-service | — | Чтение событий из топика Kafka, сохранение в БД (non-web) |
| kafka | 9092 | Apache Kafka broker (KRaft), топик `bank.notifications` |
| postgres | 5434 | PostgreSQL 16, схемы `accounts` и `notifications` |
| keycloak | 8180 | Сервер авторизации OAuth 2.0, realm `bank-realm` |

## Топики Kafka

| Топик | Назначение | Продюсеры | Consumer |
|-------|------------|-----------|----------|
| bank.notifications | События уведомлений | accounts-service, cash-service, transfer-service | notifications-service |

## Реализованные паттерны

- Service Discovery (Eureka)
- Externalized Configuration (Spring Cloud Config Server)
- API Gateway + JWT Token Relay
- OAuth2: Authorization Code (фронт) и Client Credentials (межсервисное взаимодействие)
- JWT Resource Server во всех микросервисах (кроме Notifications — взаимодействие только через Kafka)
- Database per Service (схемы `accounts` и `notifications` в одной PostgreSQL)
- Circuit Breaker (Resilience4j) для межсервисных вызовов
- Transactional Outbox (Accounts → Kafka)
- Spring Kafka (продюсеры, консьюмер, at-least-once, ручное подтверждение оффсета)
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

## Ограничения

- Не реализовано: ELK-стек, мониторинг, распределённые трассировки, Kafka Streams, Schema Registry.

## Альтернативное развёртывание Apache Kafka через Helm (Kubernetes)

*Согласно материалам курса, платформа Apache Kafka может быть развёрнута в Kubernetes отдельным релизом.*

1. Добавьте репозиторий с Helm-чартом:
   ```bash
   helm repo add kafka-repo https://helm-charts.itboon.top/kafka
   helm repo update
   ```
2. Установите релиз Kafka (1 брокер для минимизации ресурсов):
   ```bash
   helm install kafka kafka-repo/kafka --set broker.replicaCount=1
   ```
3. Адрес брокера внутри кластера для подключения микросервисов:
   `kafka-broker-0.kafka-headless.default.svc.cluster.local:9092`

4. При развёртывании приложения в Kubernetes переопределите адрес брокера через переменную окружения:
   ```yaml
   SPRING_KAFKA_BOOTSTRAP_SERVERS: kafka-broker-0.kafka-headless.default.svc.cluster.local:9092
   ```
   (для Docker Compose используется `SPRING_KAFKA_BOOTSTRAP_SERVERS: kafka:9092`).
