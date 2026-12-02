# Gestion de lanzamiento (Etapa 5)

Smartbody se libera con una canalizacion automatizada que compila, prueba, empaqueta y
publica los cuatro microservicios (`auth`, `planes`, `progreso`, `admin`) como imagenes Docker y
la aplicacion Android (`apk`) sin pasos manuales propensos a error. Toda la infraestructura corre
en la nube (gitlab.com): el equipo de desarrollo trabaja en un portatil de 4 GB de RAM con el
celular conectado por USB, sin Docker, sin emuladores y sin servidores locales.

```text
 git push / Run pipeline
          |
          v
 +------------------+     +----------------------------------------------+     +----------------------+
 |  GitLab CI/CD    |---->| build -> test -> package -> docker -> deploy |---->|  Container Registry  |
 |  (.gitlab-ci.yml)|     |  servicios   |  android   | 4 imagenes | kind     |     |  Package Registry    |
 +------------------+     +----------------------------------------------+     |  apk versionado      |
          |                                                                   +----------------------+
          | PUBLICAR_RELEASE + aprobacion (Play)                                        |
          v                                                                             v
 +------------------+                                                    +----------------------+
 |  Tag vX.Y.Z      |----------------------------------------------------->|  Etapa 6: Docker /   |
 |  Release GitLab  |                                                    |  Kubernetes          |
 +------------------+                                                    +----------------------+
```

| Paso del plan | Herramienta elegida | Donde esta |
|---------------|---------------------|------------|
| 1. Gestion de artefactos | **GitLab Package Registry** (APK) y **GitLab Container Registry** (imagenes de los servicios) | `devops/maven/settings.xml`, job `docker:servicios` |
| 2. Servidor CI/CD | **GitLab CI/CD** con `.gitlab-ci.yml` en la raiz. Equivalentes GitHub Actions y Jenkins. | `.gitlab-ci.yml`, `.github/workflows/lanzamiento.yml`, `Jenkinsfile` |
| 3. Pipeline por fases | version -> build -> test (JUnit) -> package -> docker -> deploy -> publish -> release | `.gitlab-ci.yml` |
| 4. Transicion al despliegue | Aprobacion manual, tag `vX.Y.Z` y Release de GitLab con las imagenes de los cuatro servicios | jobs `publish:release` y `release` |

---

## Paso 1. Artefactos versionados

Cada pipeline que pasa las pruebas deja artefactos **versionados**:

| Artefacto | Donde queda | Origen |
|-----------|-------------|--------|
| Imagenes de `auth`, `planes`, `progreso` y `admin` | Container Registry (`registry.gitlab.com/nicollflorez/smartbody/<servicio>:<version>`) | `services/` (job `docker:servicios`) |
| App Android (`com.smartbody:smartbody-android:<version>`, apk) | Package Registry | `android/` |

- Las versiones de desarrollo llevan sufijo `-SNAPSHOT` (`1.0.5-SNAPSHOT`) y se actualizan
  en cada push a `main`. Las versiones oficiales (`1.0.5`) se publican una sola vez y quedan
  asociadas a una etiqueta de Git, por lo que siempre se sabe que binario exacto corresponde
  a cada lanzamiento.
- La version se define **en un solo lugar**: `services/pom.xml` (la version de todos los modulos).
  El pipeline la propaga al APK (`versionName`) y usa el numero de pipeline como `versionCode`.
- Las credenciales nunca estan en el codigo: `devops/maven/settings.xml` usa el token del
  job (`CI_JOB_TOKEN`) que GitLab genera en cada ejecucion.

**Por que los registros de GitLab y no Nexus.** El equipo desarrolla en un portatil con 4 GB de
RAM; Nexus 3 requiere ~2.7 GB de heap (y Docker Desktop otros 2 GB), lo que impide compilar la app
al mismo tiempo. Los registros de GitLab cumplen el mismo rol (repositorios privados del proyecto,
versionados, con control de acceso) sin consumir recursos locales.

## Paso 2. Servidor de integracion y entrega continua

El pipeline esta definido como codigo en `.gitlab-ci.yml` y lo ejecutan los runners
compartidos de gitlab.com. Se dispara:

| Evento | Que hace |
|--------|----------|
| Merge request hacia `main` | build + test de servicios y Android. No publica nada. |
| `push` a `main` | build + test + package + docker (cuatro imagenes) + deploy en kind + **publish:snapshot** del APK. |
| *Build > Pipelines > New pipeline* con el input `publicar_release` marcado | Todo lo anterior con la version oficial; `publish:release` espera aprobacion y luego **release** (tag + Release). |

Equivalentes incluidos en el repositorio para las otras herramientas del plan:

- `.github/workflows/lanzamiento.yml`: la misma canalizacion en GitHub Actions, publicando el APK en
  GitHub Packages (el codigo tambien vive en `github.com/Nicollflorez/SmartBody1`).
- `Jenkinsfile`: pipeline declarativo de Jenkins con las mismas fases y parametros
  (`devops/jenkins/run-jenkins.ps1` lo arranca sin Docker).

## Paso 3. Fases del pipeline

| Fase | Servicios (`services/`) | Android (`android/`) | Resultado |
|------|-------------------------|----------------------|-----------|
| **version** | `mvn help:evaluate` lee la version del pom; en release se quita `-SNAPSHOT` | | `1.0.5-SNAPSHOT` o `1.0.5` (artefacto dotenv) |
| **build** | `./mvnw compile` en los cuatro modulos | `./gradlew assembleRelease` | Codigo compilado y APK |
| **test** | `./mvnw test` (pruebas JUnit de auth, planes, progreso y admin) | `./gradlew testDebugUnitTest` | Reporte JUnit en la pestana *Tests* del pipeline; si falla, no se publica |
| **package** | `./mvnw package` -> un jar por servicio | `app-release-unsigned.apk` | Artefactos descargables del pipeline |
| **docker** | Kaniko construye una imagen por servicio con `services/Dockerfile` | | Imagenes en el Container Registry |
| **deploy** | `nginx:validate` (`nginx -t` del gateway), `k8s:validate` (kubeconform) y `k8s:kind:microservicios` (cluster kind + coleccion end-to-end) | | Despliegue de prueba verificado |
| **publish** | `mvn deploy:deploy-file` del APK | | Package Registry |

Servicios y Android se ejecutan **en paralelo** en runners distintos (imagen
`eclipse-temurin:17` y `cirruslabs/android-sdk:36`). La fase *publish* sube exactamente
el binario que paso las pruebas (no recompila): principio de promocion de artefactos.

## Paso 4. Transicion al despliegue (Etapa 6)

1. Un responsable ejecuta *Build > Pipelines > New pipeline* en `main` y marca el input
   `publicar_release` (opcionalmente `version_release` y la `api_base_url` real del gateway que
   llevara el APK). Los inputs se declaran en `spec:inputs` al inicio de `.gitlab-ci.yml`.
2. El pipeline compila y prueba la version oficial y se **detiene en `publish:release`**,
   un job manual: la aprobacion del lanzamiento es pulsar *Play*.
3. Al aprobarse:
   - se publica el APK oficial en el Package Registry;
   - el job `release` crea la etiqueta `vX.Y.Z` y el **Release de GitLab** (*Deploy >
     Releases*) con enlaces al APK y a las cuatro imagenes. Si existe la variable `GITLAB_PUSH_TOKEN`
     (token de proyecto con `write_repository`), tambien hace el commit `Release vX.Y.Z` y
     prepara la siguiente version de desarrollo (`X.Y.Z+1-SNAPSHOT`).
4. La Etapa 6 toma las imagenes del Container Registry y las despliega con `docker-compose.yml` o
   con `k8s/desplegar.sh` (ver [`DESPLIEGUE_Y_OPERACION.md`](DESPLIEGUE_Y_OPERACION.md)).

   La imagen no contiene claves ni contrasenas: todo llega por variables de entorno y el
   directorio de claves RSA se monta como volumen (`/app/keys`).

---

## Puesta en marcha

1. Proyecto en gitlab.com: `https://gitlab.com/Nicollflorez/smartbody` (publico). Subir el
   codigo con `git push gitlab main`; el primer push ya ejecuta el pipeline y publica el
   SNAPSHOT vigente. Los runners compartidos requieren validar la cuenta (tarjeta, sin
   cobro) la primera vez.
2. (Opcional) *Settings > CI/CD > Variables*: `GITLAB_PUSH_TOKEN` (protegido y enmascarado)
   para que el release haga el commit de version.
3. Para liberar: *Build > Pipelines > New pipeline* > marcar `publicar_release` > aprobar
   `publish:release` con *Play*.

## Pendientes conocidos

- El APK se publica **sin firmar** (`app-release-unsigned.apk`); para distribuirlo en
  Play Store hay que agregar un `signingConfig` con un keystore guardado como variable
  protegida del proyecto.
- Las pruebas instrumentadas de Android (dispositivo) no forman parte del pipeline; solo las
  unitarias.
- Este pipeline no se ha ejecutado todavia tras la eliminacion del monolito: su primera ejecucion
  en GitLab o GitHub es la verificacion definitiva.

---

## Historial: ejecuciones de referencia del 13 de octubre de 2026

Corresponden al pipeline anterior, con el monolito (`backend/`) como artefacto principal. Se
conservan como evidencia de la etapa.

| Plataforma | Que demuestra | Enlace |
|------------|---------------|--------|
| GitLab | Pipeline de `main`: build, test, package y publish del SNAPSHOT | https://gitlab.com/Nicollflorez/smartbody/-/pipelines/2943581923 |
| GitLab | Lanzamiento oficial con aprobacion manual en `publish:release`, tag `v1.0.1` y Release | https://gitlab.com/Nicollflorez/smartbody/-/pipelines/2944130264 |
| GitLab | Release `v1.0.1` con enlaces al jar y al apk | https://gitlab.com/Nicollflorez/smartbody/-/releases/v1.0.1 |
| GitLab | Lanzamiento completo con `GITLAB_PUSH_TOKEN`: commits `Release v1.0.3` y `1.0.4-SNAPSHOT`, tag `v1.0.3` y Release | https://gitlab.com/Nicollflorez/smartbody/-/pipelines/2944247199 · https://gitlab.com/Nicollflorez/smartbody/-/releases/v1.0.3 |
| GitHub | Pipeline equivalente en Actions (snapshot) | https://github.com/Nicollflorez/SmartBody1/actions/runs/38429738543 |
| GitHub | Release `v1.0.0` con jar y apk adjuntos | https://github.com/Nicollflorez/SmartBody1/releases/tag/v1.0.0 |
