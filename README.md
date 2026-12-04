# My Bank App

Учебный проект «Банк» (Yandex Practicum, Sprint 9). Мультимодульное приложение на Java 21, Spring Boot 3.4.4, Spring Cloud 2024.0.1.

## Реализовано

- **Каркас мультимодуля Maven**: `discovery-server`, `config-server`, `gateway-service`, `front-ui`, `accounts-service`, `cash-service`, `transfer-service`, `notifications-service`; общий parent POM, BOM Spring Cloud, Checkstyle.
- **Service Discovery**: Eureka Server (`discovery-server`, `:8761`).
- **Config Server**: Spring Cloud Config Server с native-профилем и `config-repo` (`:8888`).
- **API Gateway**: Spring Cloud Gateway (`:8090`) с маршрутами к сервисам, JWT Resource Server, relay JWT в downstream-сервисы; actuator health/info.
- **Front UI**: Spring Boot WebMVC + Thymeleaf (`:8080`), OAuth2 Authorization Code Login через Keycloak; базовая страница аккаунта (каркас/stub).
- **Accounts/Notifications**: Spring Boot сервисы с JPA, Liquibase, PostgreSQL (схемы `accounts`, `notifications`), OAuth2 Resource Server, Eureka Client; базовые stub-контроллеры.
- **Cash/Transfer**: Spring Boot сервисы, OAuth2 Resource Server, Eureka Client, Resilience4j; базовые stub-контроллеры.
- **Инфраструктура**: `docker-compose.yml` — PostgreSQL 16 (`localhost:5434`, схемы через `postgres/init.sql`) и Keycloak 24 (`localhost:8180`, импорт `bank-realm`).
- **Проверки**: `mvnw.cmd clean test-compile checkstyle:check` и `mvnw.cmd test` проходят; smoke-проверки actuator/Eureka/Keycloak проходят при запущенных сервисах.

## Локальный запуск

```powershell
docker compose up -d
.\mvnw.cmd -DskipTests package
# запуск сервисов: discovery-server, config-server, gateway-service, front-ui,
# accounts-service, cash-service, transfer-service, notifications-service
```
