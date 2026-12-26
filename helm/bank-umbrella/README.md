# bank-umbrella

Зонтичный Helm-чарт приложения «Банк» (Спринт 12).

## Состав (добавляется в Коммитах 7–9)
- `charts/postgresql` — StatefulSet, схемы accounts/notifications (init.sql), Liquibase создаёт таблицы.
- `charts/accounts-service|cash-service|transfer-service|notifications-service|gateway-service|front-ui` — Deployment + Service + ConfigMap + Secret; front-ui NodePort 30080, NodePort 30081–30084/30090 для scrape Prometheus.
- `charts/zipkin|prometheus|grafana|elk|keycloak` — мини-сабчарты доступа (Service + Endpoints на `global.externalHostIp`) к инфраструктуре в Docker Compose.

## Требования
Docker Desktop Kubernetes (контекст `docker-desktop`), Helm 3, запущенная внешняя инфраструктура (`docker compose up -d` из корня).

## externalHostIp
Для Docker Desktop обычно `192.168.65.254`. Проверка из пода:
`kubectl run netcheck --rm -it --restart=Never --image=busybox:1.36 -- wget -qO- http://192.168.65.254:9411/health`
Альтернатива: IP WSL (`wsl hostname -I`) — меняется после перезапуска, требуется обновление values.

## Проверка каркаса
`helm lint helm/bank-umbrella` · `helm template bank helm/bank-umbrella`
