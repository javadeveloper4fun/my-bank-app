# My Bank App (Sprint 12) — развёртывание в Kubernetes через Helm

Учебный многомодульный банковский проект на Spring Boot с интеграцией Apache Kafka и стеком наблюдаемости (Zipkin, Prometheus, Grafana, ELK: Elasticsearch + Logstash + Kibana).
В Спринте 12 приложение разворачивается в **Kubernetes через зонтичный Helm-чарт** `helm/bank-umbrella` с 13 сабчартами. Spring Cloud Eureka и Config Server удалены — вместо них используются штатные Service DNS и ConfigMap/Secret. Внешняя инфраструктура (Kafka, Keycloak, Zipkin, Prometheus, Grafana, ELK) остаётся в **Docker Compose** с доступом из подов K8s через мини-сабчарты `Service + Endpoints`.

## Архитектура

Банковское микросервисное приложение «Банк» с веб-интерфейсом для работы:

- Регистрация аккаунта своего банка (фамилия, имя, дата рождения);
- Внесение и снятие виртуальных денег;
- Перевод виртуальных денег на свой или другой аккаунт;
- Отправка уведомлений через Apache Kafka вместо REST-вызовов.

Приложение состоит из 5 частей: фронт (Front UI) и 4 микросервиса, доступ к которым идёт через Gateway API. Взаимодействие с сервисом Notifications происходит **через Kafka** (без REST).

- **Front UI** - веб-интерфейс с серверной HTML-отрисовкой, доступный после аутентификации через Keycloak (Authorization Code Flow).
- **Accounts** - микросервис аккаунтов: хранение профилей и балансов, внутренний API для пополнения/снятия/перевода. Реализован Transactional Outbox: события PROFILE_UPDATE, DEPOSIT, WITHDRAW и TRANSFER записываются в outbox в одной транзакции с изменением баланса/профиля и затем публикуются в Kafka.
- **Cash** - пополнение и снятие средств через внутренний API Accounts (без событий в Kafka).
- **Transfer** - переводы между счетами через внутренний API Accounts (без событий в Kafka).
- **Notifications** - чтение событий уведомлений из топика Kafka и идемпотентное сохранение в БД по eventId (at-least-once, подтверждение offset после сохранения, DLT для сбойных сообщений).

Все сервисы разворачиваются в **Kubernetes через Helm** с пробами `/actuator/health` (startup/liveness/readiness). Взаимодействие между сервисами — через внутренний DNS кластера (`<service>.<namespace>.svc.cluster.local`). Взаимодействие с внешней инфраструктурой (Kafka, Keycloak, Zipkin, Logstash) — через мини-сабчарты `Service + Endpoints` на `host.docker.internal`.

Внешняя инфраструктура запускается отдельно через `docker compose up -d` и не входит в Helm-чарт.

## Состав сервисов и портов

| Сервис | Порт в кластере | NodePort |
|---|---|---|
| front-ui | 8080 | **30080** (вход из браузера) |
| accounts-service | 8081 | 30081 |
| cash-service | 8082 | 30082 |
| transfer-service | 8083 | 30083 |
| notifications-service | 8084 | 30084 |
| gateway-service | 8090 | 30090 |
| postgresql | 5432 | — (headless Service) |

Внешние сервисы (Docker Compose, доступ из подов K8s через мини-сабчарты Helm):

| Сервис | Порт в compose | Порт для K8s | Назначение |
|---|---|---|---|
| Kafka | 9092 | **9094** (K8S-listener) | Apache Kafka broker (KRaft), топики `bank.notifications`, `bank.notifications.DLT` |
| Keycloak | 8180 | 8180 | Сервер авторизации OAuth 2.0, realm `bank-realm` |
| Zipkin | 9411 | 9411 | Распределённый трейсинг (W3C traceparent) |
| Prometheus | 9090 | 9090 | Сбор метрик `/actuator/prometheus` и правила алертов |
| Grafana | 3000 | 3000 | Дашборды HTTP/JVM и бизнес-метрик |
| Elasticsearch | 9200 | 9200 | Хранение индексов логов `bank-logs-*` |
| Logstash | 5000 | 5000 | Приём JSON-логов по TCP и маскирование секретов |
| Kibana | 5601 | 5601 | Просмотр и фильтрация логов по `traceId` |

## Топики Kafka

| Топик | Назначение | Продюсер | Consumer |
|---|------------|-----------|----------|
| `bank.notifications` | События уведомлений (3 партиции) | accounts-service | notifications-service |
| `bank.notifications.DLT` | Dead Letter Topic для сбойных сообщений (1 партиция) | notifications-service (DeadLetterPublishingRecoverer) | - (ручной разбор / мониторинг) |

## Подпроекты наблюдаемости

- `zipkin/` — описание развёртывания Zipkin и сценариев проверки распределённых трейсов.
- `prometheus/` — конфигурация scrape (`prometheus/prometheus.yml`) и правила алертов (`prometheus/alerts.rules.yml`).
- `grafana/` — provisioning datasource/дашбордов и JSON-дашборды (`grafana/dashboards/http-jvm-observability.json`, `grafana/dashboards/bank-business-metrics.json`).
- `elk/` — конфигурация Elasticsearch/Logstash/Kibana (`elk/logstash/pipeline/logstash.conf` маскирует секреты/токены).

Реализованные бизнес-метрики (Micrometer/Prometheus, без меток login для низкой кардинальности):
- `bank_cash_withdraw_failed_total` - неуспешные снятия (cash-service).
- `bank_transfer_failed_total` - неуспешные переводы (transfer-service).
- `bank_notification_failed_total` - сбои публикации/обработки уведомлений (accounts-service/notifications-service).

Правила алертов Prometheus (5):
- `HighHttp5xxErrorRate` - высокая частота HTTP 5xx.
- `HighHttpLatencyP95` - высокая p95 latency.
- `HighFailedWithdrawals` - 3+ неуспешных снятия за 5 минут.
- `HighFailedTransfers` - 3+ неуспешных перевода за 5 минут.
- `NotificationDeliveryFailure` - 1+ сбой публикации/обработки уведомлений за 5 минут.

## Архитектурные решения

- **Service Discovery**: штатные Kubernetes Service и DNS кластера (вместо Eureka).
- **Externalized Config**: ConfigMap и Secret в каждом сабчарте (вместо Config Server).
- **API Gateway**: `gateway-service` сохранён с прямыми `http://` маршрутами (Ingress не требуется по ТЗ).
- **OAuth2**: Authorization Code (фронт) и Client Credentials (сервисное взаимодействие).
- **JWT Resource Server** на всех микросервисах (кроме Notifications - взаимодействие только через Kafka).
- **Database per Service** (схемы `accounts` и `notifications` в одном PostgreSQL StatefulSet).
- **Circuit Breaker** (Resilience4j) для сервисных вызовов.
- **Transactional Outbox** (Accounts -> Kafka): события создаются в одной транзакции с изменением данных.
- **Spring Kafka** (продюсер, консьюмер, at-least-once, ручное подтверждение offset, идемпотентность по eventId, DLT).
- **Spring Cloud Contract** (контрактные тесты).
- **Liquibase** (миграции схем БД).
- **Docker + Docker Compose** (внешняя инфраструктура: Kafka, Keycloak, Zipkin, Prometheus, Grafana, ELK).
- **Kubernetes + Helm** (зонийчный чарт `bank-umbrella` с 13 сабчартами): 6 микросервисов, PostgreSQL StatefulSet, 6 мини-сабчартов доступа к внешней инфраструктуре.

## Тестовые пользователи

- `ivan` / `password`
- `petr` / `password`

Преднастроенные аккаунты и роли находятся в `keycloak/bank-realm.json`.

## Быстрый старт: развёртывание в Kubernetes через Helm

### 1. Подготовка

```powershell
# Включить Kubernetes в Docker Desktop (Settings → Kubernetes → Enable Kubernetes → Apply & Restart)
kubectl config use-context docker-desktop
kubectl get nodes   # должен показать docker-desktop Ready

# Запустить внешнюю инфраструктуру (Kafka, Keycloak, Zipkin, Prometheus, Grafana, ELK)
docker compose up -d
docker compose ps   # все 8 сервисы healthy

# Убедиться, что хост.Docker內部 доступен из подов (IP хоста)
docker run --rm --network my-bank-app-sprint-12_default alpine:3.20 getent hosts host.docker.internal
# Ожидается: 192.168.65.254 host.docker.internal
```

### 2. Сборка образов

```powershell
.\mvnw.cmd -DskipTests package

foreach ($m in "accounts-service","cash-service","transfer-service","notifications-service","front-ui","gateway-service") {
    docker build -t "bank/${m}:1.0" ".\$m"
}
docker images | findstr /R /C:"^bank/"
```

### 3. Установка через Helm

```powershell
helm dependency update helm/bank-umbrella
helm lint helm/bank-umbrella
helm install bank helm/bank-umbrella -n bank-dev --create-namespace -f helm/bank-umbrella/values-dev.yaml
kubectl -n bank-dev get pods -w   # дождаться 7/7 Ready
```

### 4. Проверка

```powershell
helm test bank -n bank-dev   # все 7 тестовых подов Succeeded
kubectl -n bank-dev get svc   # front-ui NodePort 30080 и т.д.
```

### 5. Доступ

- **Front UI**: `http://localhost:30080` (войти как `ivan` / `password`)
- **Zipkin**: `http://localhost:9411`
- **Prometheus**: `http://localhost:9090` (targets → все 7 сервисов UP)
- **Grafana**: `http://localhost:3000` (admin / admin)
- **Kibana**: `http://localhost:5601`
- **Keycloak**: `http://localhost:8180`

## Архитектурные решения (обоснования)

| Решение | Обоснование |
|---------|-------------|
| **Один PostgreSQL StatefulSet** | Схема-на-сервис (`accounts`, `notifications`); таблицы создаёт Liquibase; `init.sql` монтируется из ConfigMap. |
| **TCP-логи вместо Filebeat** | Filebeat в Docker Compose не видит логи подов K8s; logback пишет JSON через TCP-аппендер прямо в Logstash. |
| **Алерты в Prometheus** | ТЗ требует алерты; реализация в Prometheus допустима. |
| **gateway-service оставлен** | Ingress по ТЗ опционален; проще оставить Gateway с прямыми `http://` маршрутами. |
| **Внешняя инфраструктура в Compose + сабчарты доступа** | Прямое требование ТЗ: Service без селектора + Endpoints на `externalHostIp`. |
| **Kafka listener 9094** | Advertised `kafka:9094` для подов K8s; иначе поды получают `localhost:9092` в метаданных. |
| **Keycloak split-horizon** | `issuer-uri=localhost:8180` (совпадение с `iss`), `jwk/token/user-info=keycloak:8180`. |
| **Jenkinsfile не добавлен** | Финальная постановка и чек-лист ревьюера его не содержат. |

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

## Чек-лист приёмки (E2E)

1. Открыть `http://localhost:30080`, войти как `ivan` / `password`.
2. Выполнить пополнение счёта, снятие, перевод пользователю `petr`.
3. Проверить уведомления в БД:
   ```powershell
   kubectl -n bank-dev exec postgresql-0 -- psql -U bank_user -d bank_db -c "SELECT * FROM notifications.notification ORDER BY id DESC LIMIT 20;"
   ```
4. Проверить трейсы в Zipkin: `http://localhost:9411` (сквозной трейс front-ui → gateway → accounts/transfer/cash → DB → notifications → DB).
5. Проверить логи в Kibana: `http://localhost:5601` (Data View `bank-logs-*`, поиск по `traceId`).
6. Проверить метрики в Prometheus: `http://localhost:9090/targets` (все 7 таргетов UP).
7. Проверить дашборды в Grafana: `http://localhost:3000`.

## Остановка и очистка

```powershell
helm uninstall bank -n bank-dev
kubectl -n bank-dev delete pvc data-postgresql-0   # для полной очистки данных БД
docker compose down   (без -v, чтобы сохранить kafka_data / es_data)
```
