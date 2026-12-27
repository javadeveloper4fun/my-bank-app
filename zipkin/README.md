# Подпроект Zipkin — распределённое трассирование

Назначение: сбор и отображение трейсов запросов между микросервисами приложения «Банк» (Sprint 11).

## Состав

- `openzipkin/zipkin:3.5` — сервер Zipkin с встроенным в памяти хранилищем (InMemoryStorage).
- `.env.example` — пример переменных окружения для запуска.

## Порты

| Сервис | Порт контейнера | Порт хоста | Назначение |
|--------|-----------------|------------|------------|
| Zipkin UI | 9411 | 9411 | Веб-интерфейс просмотра трейсов |

## Запуск самостоятельно

```bash
# Из каталога zipkin/
cp .env.example .env
docker run --name zipkin --rm -p ${ZIPKIN_PORT}:9411 \
  -e JAVA_OPTS="${ZIPKIN_JAVA_OPTS}" \
  ${ZIPKIN_IMAGE}
```

## Интеграция с проектом «Банк»

Zipkin добавляется в общий `docker-compose.yml` как сервис в стандартной сети Docker `default` (без отдельного блока `networks:` — все контейнеры, включая zipkin, prometheus, grafana, elasticsearch, logstash, kibana, работают в одной сети по умолчанию).

Переменные для подключения микросервисов к Zipkin (устанавливаются в `config-server/src/main/resources/config-repo/application.yml` или в `application.yml` каждого сервиса):

```yaml
management:
  zipkin:
    tracing:
      endpoint: http://zipkin:9411/api/v2/spans
  tracing:
    propagation:
      type: w3c
    sampling:
      probability: 1.0
```

В `docker-compose.yml` всем 6 сервисам (accounts, cash, transfer, notifications, gateway, front-ui) добавляются переменные окружения:
- `MANAGEMENT_ZIPKIN_TRACING_ENDPOINT=http://zipkin:9411/api/v2/spans`
- `MANAGEMENT_TRACING_PROPAGATION_TYPE=w3c`

## Связь с другими подпроектами

- **Prometheus/Grafana** — метрики и алерты (подпроекты `prometheus/`, `grafana/`).
- **ELK** — сбор и визуализация логов (подпроект `elk/`).
- Все подпроекты объединяются в одной стандартной Docker-сети `default`.

## Трейсы из Kubernetes

Микросервисы разворачиваются в Kubernetes. Спаны отправляются на Zipkin через `http://zipkin:9411/api/v2/spans` — имя `zipkin` резолвится через Service + Endpoints на IP хоста (`host.docker.internal:9411`), настроенный в зонтичном чарте `bank-umbrella`.

## Источники

- Официальный образ: `openzipkin/zipkin:3.5`
