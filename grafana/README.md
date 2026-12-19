# ����஥�� Grafana - ���㠫����� ���ਪ

�����祭��: ��⮬���᪮� ������祭�� ���筨�� ������ Prometheus � ����㧪� ��衮म� HTTP, JVM � ������-���ਪ �ਫ������ <����> (Sprint 11).

## ���⠢

- `provisioning/datasources/prometheus.yml` - ��⮬���᪠� ॣ������ Prometheus (`http://prometheus:9090`, `uid: prometheus`).
- `provisioning/dashboards/dashboards.yml` - �஢����� ��⮧���㧪� JSON-��衮म� �� `/var/lib/grafana/dashboards`.
- `dashboards/` - JSON-���ᠭ�� ��衮म� (`http-jvm-observability.json`, `bank-business-metrics.json`).

## ��� �ਬ������

�஢������� ������砥��� �� ���� ���⥩��� Grafana (docker-compose) ����஢�����
`./grafana/provisioning:/etc/grafana/provisioning:ro` � `./grafana/dashboards:/var/lib/grafana/dashboards:ro`.
��衮�� ��뫠���� �� ���筨� ������ �� `uid: prometheus`.

## ����� � �����

| ��ࢨ� | ���� ���⥩��� | ���� ��� | ����� / ��஫� �� 㬮�砭�� |
|--------|-----------------|------------|-----------------------------|
| Grafana UI | 3000 | 3000 | `admin` / `admin` |

��᫥ ����᪠ `docker-compose` ����䥩� ����㯥� �� ����� `http://localhost:3000`.
