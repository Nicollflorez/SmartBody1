# Despliegue, operacion y monitoreo (Etapas 6, 7 y 8)

Continuacion de la [gestion de lanzamiento](GESTION_DE_LANZAMIENTO.md): cada microservicio se
convierte en una imagen Docker, se despliega en Kubernetes detras de Nginx y se monitorea con
Prometheus y Grafana. Todo se construye y se prueba en GitLab CI; el equipo no necesita Docker
ni un cluster en su PC para desarrollar.

```text
                    Internet / red local
                            |
                     +-------------+   :80 (NodePort 30080)
                     |    Nginx    |   gateway: enruta por prefijo, gzip, limites de peticiones
                     +------+------+
                            |  /api/*
      +----------+----------+----------+----------+
      |          |                     |          |
   auth      planes              progreso      admin      (4 Deployments, Spring Boot, JWT RS256)
      |          |                     |          |
      +----------+----------+----------+----------+
                            |  3306
                     +------+------+
                     |    MySQL    |  StatefulSet + disco persistente, base unica smartbody_db
                     +-------------+
      /actuator/prometheus de cada servicio ^
                           |
                +----------+----------+       +-------------+  :3000 (NodePort 30300)
                |     Prometheus      | <---- |   Grafana   |  panel "Smartbody - Servicios"
                +---------------------+       +-------------+
```

| Etapa | Herramienta | Donde esta |
|-------|-------------|------------|
| 6. Desplegar | **Docker**: una imagen por servicio, construida en el pipeline (Kaniko) y publicada en el Container Registry; `docker-compose.yml` para un servidor | `services/Dockerfile`, `docker-compose.yml`, job `docker:servicios` |
| 6. Desplegar | **Kubernetes**: manifiestos (Kustomize) con MySQL, los cuatro servicios, Nginx, Prometheus y Grafana; despliegue real en un cluster `kind` dentro del pipeline | `k8s/base/`, `k8s/desplegar.sh`, jobs `k8s:validate` y `k8s:kind:microservicios` |
| 7. Operar | **Nginx** como gateway y unico punto de entrada | `devops/nginx/gateway.conf`, job `nginx:validate` |
| 8. Monitorear | **Prometheus** (metricas y alertas) y **Grafana** (panel) | `devops/prometheus/`, `devops/grafana/`, `k8s/comun/monitoreo.yaml` |

---

## Etapa 6. Docker

### Imagen de cada servicio

`services/Dockerfile` construye una imagen por servicio (`auth`, `planes`, `progreso` y `admin`)
a partir del JAR **ya probado** por el pipeline (no recompila: principio de promocion de artefactos).
Cada imagen corre con un usuario sin privilegios y declara un `HEALTHCHECK` sobre `/actuator/health`.
Spring Boot Actuator expone en cada servicio:

- `/actuator/health/liveness` y `/actuator/health/readiness`: sondas de Docker y Kubernetes.
- `/actuator/prometheus`: metricas para la Etapa 8.

Nginx no reenvia `/actuator/*` hacia fuera (salvo `/actuator/health`), asi que estas rutas solo
son visibles dentro de la red del despliegue.

El job `docker:servicios` construye las cuatro imagenes con **Kaniko** (no necesita un demonio Docker
en el runner) y las publica como:

```text
registry.gitlab.com/nicollflorez/smartbody/auth:<version>        (y :latest en main)
registry.gitlab.com/nicollflorez/smartbody/planes:<version>
registry.gitlab.com/nicollflorez/smartbody/progreso:<version>
registry.gitlab.com/nicollflorez/smartbody/admin:<version>
```

### docker-compose (un servidor)

```bash
cp .env.example .env         # cambiar contrasenas
docker compose up -d
curl http://localhost/api/ping
```

Servicios: `mysql` (carga `database/01_schema.sql`, `02_datos_iniciales.sql` y `03_predicciones.sql` la
primera vez), los cuatro servicios (imagen del registro o `--build` local), `nginx` (:80), `prometheus`
(:9090) y `grafana` (:3000). Las claves RSA del JWT viven en el volumen `jwt_keys`; MySQL y Prometheus
tienen volumenes persistentes.

## Etapa 6. Kubernetes

`k8s/base/` (Kustomize) define el namespace `smartbody`, la infraestructura comun de `k8s/comun/` y:

| Recurso | Detalle |
|---------|---------|
| `StatefulSet mysql` + `PVC` | Scripts SQL en el ConfigMap `smartbody-sql`; sonda `mysqladmin ping` |
| `Deployment auth`, `planes`, `progreso`, `admin` | Una imagen y un Service por servicio; sondas startup/liveness/readiness |
| `Secret smartbody-jwt-keys` | Par de claves RSA compartido por todas las replicas (un JWT emitido por un servicio vale en los demas) |
| `Secret smartbody-interno` | Token que usan los servicios para hablar entre si (`SMARTBODY_INTERNAL_TOKEN`); lo genera `k8s/desplegar.sh` la primera vez |
| `Deployment nginx` + `Service NodePort 30080` | Gateway: unico punto de entrada |
| `Deployment prometheus` / `grafana` + `NodePort 30300` | Monitoreo (Etapa 8) |

`k8s/desplegar.sh` crea los ConfigMaps a partir de `/database`, `/devops/nginx`,
`/devops/prometheus` y `/devops/grafana`, genera las claves RSA y el token interno la primera vez,
aplica los manifiestos y espera a que todo este listo:

```bash
REGISTRO=registry.gitlab.com/nicollflorez/smartbody VERSION=1.0.5 k8s/desplegar.sh
```

Los valores de `k8s/comun/secrets.yaml` son de desarrollo; en produccion se reemplazan con
`kubectl create secret` o un gestor de secretos.

### Validacion y despliegue de prueba en el pipeline

- `k8s:validate`: renderiza los manifiestos (`kubectl kustomize k8s/base`) y los valida contra el esquema
  de Kubernetes 1.31 con **kubeconform**.
- `k8s:kind:microservicios`: crea un cluster **kind** efimero dentro del runner (Docker-in-Docker), ejecuta
  `k8s/desplegar.sh` con las imagenes recien publicadas y ejecuta la coleccion end-to-end a traves de
  Nginx. Antes comprueba que `/api/ping` responde y que `/internal/` esta bloqueado (404).

## Etapa 7. Nginx

`devops/nginx/gateway.conf` (la misma configuracion en compose y en Kubernetes):

- Enruta cada prefijo a su servicio: `/api/auth/` y `/api/users/` a `auth`; `/api/objectives`,
  `/api/routines`, `/api/exercises`, `/api/restrictions` y `/api/nutrition` a `planes`; `/api/progress`,
  `/api/chat` y `/api/predicciones` a `progreso`; `/api/admin/` a `admin`.
- Bloquea `/internal/`: las rutas de comunicacion entre servicios no se publican hacia fuera.
- `gzip` para las respuestas JSON.
- Limites de peticiones por IP: 5 req/s en `/api/auth/` (fuerza bruta) y 20 req/s en el resto.
- Cabeceras de seguridad, `server_tokens off`, `client_max_body_size 2m` (foto de perfil).
- `/actuator/*` bloqueado salvo `/actuator/health`.
- En produccion se termina TLS en Nginx (`listen 443 ssl` con el certificado) y la app Android
  pasa a usar `https://`.

El job `nginx:validate` comprueba la configuracion con `nginx -t` en cada pipeline.

## Etapa 8. Prometheus y Grafana

- **Prometheus** (`devops/prometheus/prometheus.yml`) raspa `/actuator/prometheus` de los cuatro servicios
  cada 15 s; cada metrica lleva la etiqueta `servicio` (auth, planes, progreso o admin).
  Reglas de alerta en `alertas.yml`: un servicio caido, mas del 5 % de errores 5xx, latencia p95
  mayor de 1 s y heap de la JVM por encima del 90 %.
- **Grafana** arranca con la fuente de datos y el panel **"Smartbody - Servicios"** ya provisionados
  (`devops/grafana/provisioning/`): estado de cada servicio, peticiones por segundo, errores, latencia
  p95, peticiones y latencia por endpoint, memoria JVM y pool de conexiones a MySQL.
  Usuario `admin`; contrasena en `.env` / Secret `smartbody-grafana`.

---

## Puesta en marcha rapida

| Escenario | Comando |
|-----------|---------|
| Servidor con Docker | `docker compose up -d` → API en `http://<host>/`, Grafana en `:3000` |
| Cluster Kubernetes | `k8s/desplegar.sh` → API en `http://<nodo>:30080/`, Grafana en `:30300` |
| Solo validar sin cluster | `kubectl kustomize k8s/base` + `kubeconform` (lo hace el pipeline) |
| Sin Docker, en el PC | Cuatro JAR en los puertos 8081 a 8084 y Nginx para Windows como gateway en el 8080 (ver el README) |

La app Android apunta al gateway: compilando con `-Psmartbody.apiBaseUrl=http://<host>:8080/` en
desarrollo, o `http://<host>/` cuando el gateway esta en el puerto 80.

## Pendientes conocidos

- TLS: el repositorio deja Nginx en HTTP; el certificado se agrega en el servidor real.
- El cluster `kind` del pipeline es de prueba: se crea y se destruye en cada ejecucion. Un
  despliegue permanente requiere un cluster propio (por ejemplo k3s en un VPS) y, de forma
  opcional, el Agente de Kubernetes de GitLab para desplegar desde el pipeline.
- Alertmanager (notificaciones por correo/Slack) no esta configurado; las alertas se ven en
  Prometheus y Grafana.

---

## Historial: ejecuciones de referencia del 13 de octubre de 2026

Corresponden a la arquitectura de monolito, antes de dividir el backend en microservicios. Se conservan
como evidencia de la etapa.

| Que demuestra | Enlace |
|---------------|--------|
| Pipeline del Merge Request !1 con todas las etapas en verde: imagen Docker, validacion de Nginx y Kubernetes y despliegue real en kind con prueba de humo | https://gitlab.com/Nicollflorez/smartbody/-/pipelines/2944359373 |
| Job `docker:backend` (Kaniko → Container Registry) | https://gitlab.com/Nicollflorez/smartbody/-/jobs/17153852764 |
| Job `k8s:kind` (cluster efimero, `kubectl get pods`, `/api/ping` y `/actuator/health` a traves de Nginx) | https://gitlab.com/Nicollflorez/smartbody/-/jobs/17153852767 |
| Pipeline del Merge Request !2: pruebas end-to-end de la API sobre el despliegue en kind, 36 aserciones | https://gitlab.com/Nicollflorez/smartbody/-/pipelines/2944399927/test_report |
