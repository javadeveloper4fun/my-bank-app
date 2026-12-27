# Подпроект ELK — сбор, хранение и поиск логов

Назначение: логи микросервисов и Front UI поступают в Logstash (TCP 5000, JSON),
обрабатываются и индексируются в Elasticsearch, визуализируются в Kibana (Sprint 12).

## Состав

- `logstash/config/logstash.yml` — настройки узла Logstash (API :9600, без X-Pack monitoring).
- `logstash/pipeline/logstash.conf` — pipeline: input tcp/5000 (json_lines) → маскирование
  секретов и Bearer-токенов → output в Elasticsearch (`bank-logs-%{+YYYY.MM.dd}`).
- `kibana/config/kibana.yml` — подключение Kibana к Elasticsearch.
- Elasticsearch конфигурируется переменными окружения в корневом `docker-compose.yml`
  (single-node, `xpack.security.enabled=false`, heap 512m).

## Порты и доступ

| Сервис | Порт контейнера | Порт хоста | Назначение |
|--------|-----------------|------------|------------|
| Elasticsearch | 9200 | 9200 | REST API, хранение индексов `bank-logs-*` |
| Logstash | 5000 | 5000 | Ввод JSON-логов от приложений (TCP) |
| Logstash API | 9600 | - | Healthcheck/мониторинг внутри docker-сети |
| Kibana | 5601 | 5601 | Discover / Data Views, поиск логов по traceId |

## Как применяется

Сервисы поднимаются корневым `docker-compose.yml` с монтированием
`./elk/logstash/config/logstash.yml`, `./elk/logstash/pipeline/logstash.conf` и
`./elk/kibana/config/kibana.yml` (read-only). Приложения отправляют логи через
`LogstashTcpSocketAppender`, адрес задаётся `LOGSTASH_HOST`.

Микросервисы в Kubernetes отправляют логи на `logstash:5000` — имя резолвится через Service + Endpoints на IP хоста (`host.docker.internal:5000`), настроенный в зонтичном чарте `bank-umbrella`.

## Просмотр логов в Kibana

1. Stack Management → Data Views → Create data view: `Name: bank-logs`,
   `Index pattern: bank-logs-*`, `Timestamp field: @timestamp`.
2. Discover → фильтр `traceId: "<traceId из Zipkin>"` — логи всех сервисов одной цепочки
   содержат поля `service`, `traceId`, `spanId`.

## Проверка конфигурации Logstash

Из корня репозитория:
```powershell
docker run --rm -v "${PWD}/elk/logstash/pipeline:/usr/share/logstash/pipeline:ro" docker.elastic.co/logstash/logstash:8.17.3 logstash -t -f /usr/share/logstash/pipeline/logstash.conf
```

Ожидаемый результат: `Configuration OK`.