# bank-umbrella

Зонтичный Helm-чарт приложения «Банк» (Спринт 12) — PostgreSQL, 6 микросервисов и доступ к внешней инфраструктуре.

## Состав сабчартов (13)

| Сабчарт | Назначение | Ресурсы |
|---------|------------|---------|
| `postgresql` | База данных приложения | StatefulSet, headless Service, Secret, ConfigMap (init.sql), PVC |
| `accounts-service` | Микросервис аккаунтов | Deployment, Service (NodePort 30081), ConfigMap, Secret |
| `cash-service` | Микросервис пополнения/снятия | Deployment, Service (NodePort 30082), ConfigMap, Secret |
| `transfer-service` | Микросервис переводов | Deployment, Service (NodePort 30083), ConfigMap, Secret |
| `notifications-service` | Микросервис уведомлений | Deployment, Service (NodePort 30084), ConfigMap, Secret |
| `front-ui` | Веб-интерфейс | Deployment, Service (NodePort 30080), ConfigMap, Secret |
| `gateway-service` | API Gateway | Deployment, Service (NodePort 30090), ConfigMap, Secret |
| `zipkin` | Доступ к Zipkin (Docker Compose) | Service + Endpoints на `externalHostIp:9411` |
| `prometheus` | Доступ к Prometheus (Docker Compose) | Service + Endpoints на `externalHostIp:9090` |
| `grafana` | Доступ к Grafana (Docker Compose) | Service + Endpoints на `externalHostIp:3000` |
| `elk` | Доступ к ELK (Docker Compose) | Service + Endpoints: logstash:5000, elasticsearch:9200, kibana:5601 |
| `keycloak` | Доступ к Keycloak (Docker Compose) | Service + Endpoints на `externalHostIp:8180` |
| `kafka` | Доступ к Kafka (Docker Compose) | Service + Endpoints на `externalHostIp:9094` |

Микросервисы разворачиваются в Kubernetes через Helm с пробами `/actuator/health` (startup/liveness/readiness). Внешняя инфраструктура (Kafka, Keycloak, Zipkin, Prometheus, Grafana, ELK) остаётся в Docker Compose — доступ из подов K8s через мини-сабчарты `Service + Endpoints` на `host.docker.internal`.

## Требования

- Docker Desktop с включённым Kubernetes (контекст `docker-desktop`)
- Helm 3
- Запущенная внешняя инфраструктура (`docker compose up -d` из корня проекта)
- JDK 21 (для сборки образов)
- **RAM Docker Desktop ≥ 8–10 ГБ**

## externalHostIp

IP хоста, с которого поды K8s видят порты Docker Compose (Kafka 9094, Keycloak 8180, Zipkin 9411, Logstash 5000, Prometheus 9090, Grafana 3000, Elasticsearch 9200, Kibana 5601).

Для Docker Desktop обычно `192.168.65.254` (host-gateway). Проверка из пода:

```powershell
kubectl run netcheck --rm -it --restart=Never -n bank-dev --image=busybox:1.36 -- sh -c 'wget -qO- http://192.168.65.254:9411/health'
```

Альтернатива: IP WSL (`wsl hostname -I`) — меняется после перезапуска, требуется обновление `values.yaml`.

## Профили окружения

- `values.yaml` — базовые значения (`externalHostIp: "192.168.65.254"`, `imagePullPolicy: IfNotPresent`).
- `values-dev.yaml` — профиль `dev` (1 реплика каждого сервиса).
- `values-prod.yaml` — профиль `prod` (2 реплики accounts/cash/transfer).

## Команда установки

```powershell
helm dependency update helm/bank-umbrella
helm lint helm/bank-umbrella
helm install bank helm/bank-umbrella -n bank-dev --create-namespace -f helm/bank-umbrella/values-dev.yaml
kubectl -n bank-dev get pods,svc
helm test bank -n bank-dev
```

## Удаление

```powershell
helm uninstall bank -n bank-dev
kubectl -n bank-dev delete pvc data-postgresql-0   # для полной очистки данных БД
```

## Порты

| Сервис | Порт в кластере | NodePort |
|---|---|---|
| front-ui | 8080 | 30080 |
| accounts-service | 8081 | 30081 |
| cash-service | 8082 | 30082 |
| transfer-service | 8083 | 30083 |
| notifications-service | 8084 | 30084 |
| gateway-service | 8090 | 30090 |
| postgresql | 5432 | — (headless) |
