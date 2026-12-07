# My Bank App (Sprint 9)

Учебный многомодульный банковский проект на Spring Boot / Spring Cloud.

## Что реализовано

Микросервисное приложение «Банк» с веб-интерфейсом для клиента:

- редактирование данных своего аккаунта (фамилия, имя, дата рождения);
- пополнение и снятие виртуальных денег;
- перевод виртуальных денег на счёт другого клиента.

## Архитектура

Приложение состоит из 5 частей: фронт (Front UI) и 4 микросервиса, которые общаются через Gateway API.

- **Front UI** — веб-интерфейс с клиентской HTML-страницей, доступной после аутентификации через Keycloak (Authorization Code Flow).
- **Accounts** — микросервис аккаунтов: хранение профилей, балансов, внутреннее API для пополнения/снятия/перевода.
- **Cash** — пополнение и снятие средств, вызовы в Accounts и Notifications.
- **Transfer** — переводы между счетами, вызовы в Accounts и Notifications.
- **Notifications** — приём и хранение уведомлений о действиях с деньгами.

Все сервисы регистрируются в Eureka (Service Discovery), получают конфигурацию из Config Server, проходят аутентификацию через Keycloak (OAuth 2.0). Фронт и микросервисы взаимодействуют через Spring Cloud Gateway с пробросом пользовательского JWT-токена (Token Relay).

## Сервисы и порты

| Сервис | Порт | Назначение |
|--------|------|------------|
| discovery-server | 8761 | Eureka Service Discovery |
| config-server | 8888 | Spring Cloud Config Server |
| gateway-service | 8090 | API Gateway, маршрутизация, JWT Resource Server, Token Relay |
| front-ui | 8080 | Веб-интерфейс, OAuth2 Authorization Code login |
| accounts-service | 8081 | Профили, счета, балансы, internal API, Transactional Outbox |
| cash-service | 8082 | Пополнение/снятие, вызовы Accounts + Notifications |
| transfer-service | 8083 | Переводы между счетами, вызовы Accounts + Notifications |
| notifications-service | 8084 | Приём и хранение уведомлений |
| postgres | 5434 | PostgreSQL 16, схемы `accounts` и `notifications` |
| keycloak | 8180 | Сервер авторизации OAuth 2.0, realm `bank-realm` |

## Реализованные паттерны

- Service Discovery (Eureka)
- Externalized Configuration (Spring Cloud Config Server)
- API Gateway + JWT Token Relay
- OAuth2: Authorization Code (фронт) и Client Credentials (межсервисное взаимодействие)
- JWT Resource Server во всех микросервисах
- Database per Service (схемы `accounts` и `notifications` в одной PostgreSQL)
- Circuit Breaker (Resilience4j) для межсервисных вызовов
- Transactional Outbox (Accounts → Notifications)
- Spring Cloud Contract (контрактные тесты)
- Docker + Docker Compose (один сервис на контейнер)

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

### Проверка статуса сервисов

```powershell
docker compose ps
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
6. Выйти из системы и проверить, что SSO-сессия Keycloak завершается.

## Тесты

Проект покрыт модульными, интеграционными и контрактными тестами (JUnit 5, Spring Boot Test, Spring Cloud Contract).

Запуск всех проверок:

```powershell
.\mvnw.cmd verify
```
