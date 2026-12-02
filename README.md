<p align="center">
  <img src="img/logo_smartbody.png" alt="Logo de Smartbody" width="180">
</p>

# Smartbody

Aplicacion movil Android que genera **rutinas de entrenamiento y recomendaciones
nutricionales personalizadas** a partir de las caracteristicas fisicas, los objetivos,
la disponibilidad de tiempo y las restricciones de salud y alimentacion del usuario.

Proyecto academico de Ingenieria de Sistemas desarrollado como **Producto Minimo Viable (MVP)**
siguiendo el estandar **IEEE 830 con enfoque agil**.

---

## Arquitectura

```text
Aplicacion Android (Jetpack Compose + MVP)
              |
        Retrofit / OkHttp  →  Authorization: Bearer <JWT>
              |
     Nginx (API gateway, puerto 8080 / 80)
        |          |            |            |
      auth      planes      progreso      admin        (Spring Boot, un servicio por dominio)
        |          |            |            |
              MySQL / MariaDB: base unica smartbody_db
```

| Servicio | Responsabilidad | Rutas |
|----------|-----------------|-------|
| **auth** | Cuenta, login, JWT (emite los tokens), perfil y foto | `/api/auth/`, `/api/users/` |
| **planes** | Catalogos, rutinas y plan nutricional | `/api/objectives`, `/api/restrictions`, `/api/exercises`, `/api/routines`, `/api/nutrition` |
| **progreso** | Medidas, chatbot y predicciones de tiempo al peso objetivo | `/api/progress`, `/api/chat`, `/api/predicciones` |
| **admin** | Panel de administracion | `/api/admin/` |

| Capa de la app | Responsabilidad |
|----------------|-----------------|
| **View** (Compose) | Pantallas, formularios y estados visuales. Sin logica de negocio. |
| **Presenter** | Recibe eventos de la View, valida, llama al Model y decide que mostrar. |
| **Model** | DTO, repositorios y comunicacion con la API. |

El gateway expone una sola entrada: la app no conoce los puertos internos de cada servicio.
Las rutas `/internal/` no se publican hacia afuera. Los servicios se comunican entre si con un
token interno (`SMARTBODY_INTERNAL_TOKEN`).

---

## Estado del desarrollo

| Fase | Contenido | Estado |
|------|-----------|--------|
| 1 | Proyecto Android, servicios, base de datos y comunicacion | Completada |
| 2 | Registro, BCrypt, login, JWT, interceptor, proteccion de endpoints | Completada |
| 3 | Perfil: datos personales, fisicos, objetivo, restricciones, disponibilidad | Completada |
| 4 | Ejercicios, generacion de rutina, visualizacion, detalle, sustitucion | Completada |
| 5 | Alimentos, plan nutricional y sustitucion | Completada |
| 6 | Registro de medidas, historial y grafico de progreso | Completada |
| 7 | Notificaciones (Could have) | Parcial: aviso dentro de la app para renovar la rutina a los 28 dias; sin notificaciones push |
| 8 | Pruebas y documentacion final | En curso: faltan las pruebas manuales de las pantallas nuevas en el dispositivo |

### Funcionalidades por requisito

| Requisito | Implementacion |
|-----------|----------------|
| RF01 Registro | Pantalla de registro con validaciones; contrasena con BCrypt |
| RF02 Inicio de sesion | JWT RS256 guardado en DataStore |
| RF03 Datos personales | Asistente de perfil: edad, sexo, peso, altura e IMC; foto de perfil |
| RF04 Objetivo | 5 objetivos: perder peso, ganar masa, condicion fisica, mantener peso y resistencia |
| RF05 Restricciones | Salud (lesiones, hipertension, asma...) y alimentacion (alergias, lactosa, vegano...) con aviso de salud |
| RF06 Generacion | Motor de reglas por objetivo, nivel, dias, minutos y restricciones; plan nutricional con Mifflin-St Jeor |
| RF07 Visualizacion | Rutina por dias con series, repeticiones, tiempo y descanso; plan por comidas con calorias, macronutrientes, receta de cada comida y litros de agua al dia |
| RF08 Detalle | Descripcion, grupo muscular, equipo, prescripcion e instrucciones paso a paso |
| RF09 Sustitucion | Alternativas compatibles de ejercicios y alimentos |
| RF10 Medidas | Registro de peso y medidas, grafico de evolucion e historial |
| RF11 Notificaciones | Aviso en la pantalla de inicio cuando la rutina tiene 28 dias o mas |
| RF12 Cerrar sesion | Confirmacion, eliminacion del token y regreso al login sin historial |
| Administrador | Usa todos los modulos de la app como cualquier usuario y ademas tiene su panel: estadisticas, reporte de efectividad, detalle de cada usuario, generar un nuevo plan y activar o desactivar cuentas (sin ventas: no hay pagos en el MVP) |
| Chatbot | Boton flotante en las pantallas principales; asistente por reglas que responde con los datos del usuario (rutina, comidas, recetas, agua, progreso) |
| Tiempo hasta tu objetivo | Estimacion orientativa de las semanas hasta el peso objetivo con un modelo de Weka (REPTree) y seguimiento frente a las medidas reales. Ver [`mineria/`](mineria/) |

---

## Tecnologias

**Aplicacion movil**

- Kotlin, Android Studio, Jetpack Compose, Material 3
- Kotlin Coroutines, Navigation Compose
- Retrofit + OkHttp + Gson
- DataStore Preferences (almacenamiento del token)
- `minSdk 26`, `compileSdk 36`

**Servicios**

- Java 17, Spring Boot 3.2.4 (Web, Data JPA, Security, Validation, Actuator)
- Hibernate/JPA, MySQL Connector/J
- JJWT (RS256), BCrypt
- Weka 3.8.6 (modelo de prediccion en el servicio progreso)
- Maven (con wrapper incluido)

**Base de datos**

- MySQL / MariaDB con una sola base: `smartbody_db`

**Gateway y despliegue**

- Nginx como API gateway; Docker Compose o Kubernetes (kind) para desplegar

---

## Requisitos previos

- **JDK 17** (o superior compatible)
- **XAMPP** con MySQL/MariaDB (o cualquier servidor MySQL 8)
- **Android Studio** con un emulador (API 26 o superior) o un celular con depuracion USB
- Docker (opcional): sin Docker se puede levantar todo en el PC con Nginx para Windows (ver mas abajo)

No es necesario instalar Maven ni Gradle: ambos proyectos incluyen su *wrapper*.

---

## Instalacion paso a paso

### 1. Base de datos

1. Abre el **panel de control de XAMPP** e inicia **MySQL**.
2. Crea la base y los datos de prueba, en este orden:

   ```bash
   C:\xampp\mysql\bin\mysql.exe -u root --default-character-set=utf8mb4 < database/01_schema.sql
   C:\xampp\mysql\bin\mysql.exe -u root --default-character-set=utf8mb4 < database/02_datos_iniciales.sql
   C:\xampp\mysql\bin\mysql.exe -u root --default-character-set=utf8mb4 < database/03_predicciones.sql
   ```

   Los datos incluyen tildes y ñ: usa siempre `utf8mb4`.

> El script `01_schema.sql` **elimina y vuelve a crear** `smartbody_db`. Ejecutalo solo
> cuando quieras partir de cero.

### 2. Servicios (desarrollo local sin Docker)

Compila los cuatro servicios desde la carpeta `services/`:

```powershell
cd services
.\mvnw.cmd -DskipTests package
```

Cada servicio se arranca como un JAR en su puerto. Todos comparten la base `smartbody_db`, las
mismas claves JWT y el mismo token interno. Las claves estan en `keys/` (se generan una sola vez):

```powershell
$env:SMARTBODY_KEYS_DIR = "c:\proyects\SmartBody\keys"
$env:SMARTBODY_INTERNAL_TOKEN = "<un-token-largo-y-secreto>"
$env:SMARTBODY_URL_AUTH = "http://localhost:8081"
$env:SMARTBODY_URL_PLANES = "http://localhost:8082"
$env:SMARTBODY_URL_PROGRESO = "http://localhost:8083"

$env:SERVER_PORT = "8081"; java -jar services\auth\target\smartbody-auth-1.0.5-SNAPSHOT.jar
$env:SERVER_PORT = "8082"; java -jar services\planes\target\smartbody-planes-1.0.5-SNAPSHOT.jar
$env:SERVER_PORT = "8083"; java -jar services\progreso\target\smartbody-progreso-1.0.5-SNAPSHOT.jar
$env:SERVER_PORT = "8084"; java -jar services\admin\target\smartbody-admin-1.0.5-SNAPSHOT.jar
```

Si la carpeta `keys/` no existe, genera las claves con OpenSSL:

```bash
mkdir -p keys
openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out keys/private_key.pem
openssl rsa -pubout -in keys/private_key.pem -out keys/public_key.pem
```

**Gateway.** La app habla con un solo puerto (8080). Con Docker lo levanta `docker compose up -d`.
Sin Docker, usa Nginx para Windows con la misma configuracion ([`devops/nginx/gateway.conf`](devops/nginx/gateway.conf)),
cambiando sus rutas de Linux por rutas locales y los destinos por `127.0.0.1:8081`…`8084`.

Comprobacion rapida, a traves del gateway:

```bash
curl http://localhost:8080/api/ping
# {"servicio":"Smartbody API","estado":"ACTIVO","momento":"..."}
```

### 3. Aplicacion Android

1. Abre la carpeta `android/` con Android Studio (Android Studio creara `local.properties`
   con la ruta de tu SDK).
2. Inicia un emulador con API 26 o superior.
3. Ejecuta la aplicacion (`Run`), o desde consola:

   ```bash
   cd android
   ./gradlew installDebug
   ```

---

## Configuracion

Ningun secreto esta escrito en el codigo fuente. Todo se configura por variables de entorno
o propiedades externas.

### Servicios (`services/*/src/main/resources/application.yml`)

| Variable | Valor por defecto | Descripcion |
|----------|-------------------|-------------|
| `SMARTBODY_DB_HOST` | `localhost` | Host de MySQL |
| `SMARTBODY_DB_PORT` | `3306` | Puerto de MySQL |
| `SMARTBODY_DB_NAME` | `smartbody_db` | Nombre de la base de datos |
| `SMARTBODY_DB_USER` | `root` | Usuario de MySQL |
| `SMARTBODY_DB_PASSWORD` | *(vacio)* | Contrasena de MySQL (por defecto XAMPP no define ninguna) |
| `SMARTBODY_JWT_MINUTES` | `180` | Minutos de validez del token |
| `SMARTBODY_KEYS_DIR` | `./keys` | Directorio de las claves RSA |
| `SMARTBODY_INTERNAL_TOKEN` | *(vacio)* | Token que comparten los servicios entre si |
| `SMARTBODY_URL_AUTH`, `SMARTBODY_URL_PLANES`, `SMARTBODY_URL_PROGRESO` | `http://localhost:8081`, `:8082`, `:8083` | Donde viven los demas servicios |
| `SMARTBODY_AGENTES_ENABLED` | `true` | Agentes adaptativos (progreso y planes). Con `false`, la app se comporta como antes de los agentes |
| `SMARTBODY_AGENTES_CRON` | `0 0 6 * * MON` | Horario de la revision semanal del agente de progreso |
| `SMARTBODY_AGENTES_EPSILON` | `0.1` | Probabilidad de que el agente de planes explore una accion al azar |
| `SMARTBODY_AGENTES_SEMILLA` | *(vacio)* | Semilla del azar; solo para reproducir pruebas |
| `SMARTBODY_ADMIN_EMAIL` | *(vacio)* | Correo de la cuenta de administrador que se crea al arrancar |
| `SMARTBODY_ADMIN_PASSWORD` | *(vacio)* | Contrasena del administrador (minimo 10 caracteres; solo al crearlo) |
| `SMARTBODY_ADMIN_NOMBRE` | `Administrador` | Nombre visible del administrador |

**Crear el administrador** (una sola vez; despues ya no hace falta definir las variables):

```powershell
$env:SMARTBODY_ADMIN_EMAIL="admin@smartbody.com"; $env:SMARTBODY_ADMIN_PASSWORD="<contrasena segura>"
```

El administrador entra a la app con su correo como cualquier usuario y ademas ve la tarjeta **Panel de administracion** en Inicio y en Perfil.

### Android

La direccion de la API esta centralizada en `android/app/build.gradle.kts`, expuesta como `BuildConfig.API_BASE_URL`.
Debe apuntar al gateway (puerto 8080).

- Emulador (valor por defecto): `http://10.0.2.2:8080/`.
  `10.0.2.2` es la direccion con la que el emulador ve el `localhost` del computador.
  **No uses `localhost` desde el emulador.**
- **Celular conectado por USB:**

  1. En el celular activa las *Opciones de desarrollador* y la *Depuracion USB*
     (en Xiaomi tambien *Instalar via USB*).
  2. Agrega a `android/local.properties`:

     ```properties
     smartbody.apiBaseUrl=http://127.0.0.1:8080/
     ```

  3. Con el celular conectado, redirige el puerto y luego instala la aplicacion:

     ```bash
     adb reverse tcp:8080 tcp:8080
     ./gradlew installDebug
     ```

  Hay que repetir `adb reverse` cada vez que se reconecta el cable.

- Dispositivo fisico en la misma red WiFi (sin cable): compila con la IP del PC y agrega esa IP en
  `app/src/main/res/xml/network_security_config.xml`:

  ```bash
  ./gradlew installDebug -Psmartbody.apiBaseUrl=http://192.168.1.10:8080/
  ```

Prioridad de la URL: parametro `-Psmartbody.apiBaseUrl` > `local.properties` > emulador.

---

## Usuario de prueba

Creado por `database/02_datos_iniciales.sql`:

| Correo | Contrasena |
|--------|------------|
| `demo@smartbody.com` | `Smartbody123` |

Es una credencial ficticia unicamente para pruebas locales.

Para los reportes del administrador, el script tambien crea 5 usuarios de prueba (`laura`, `andres`, `camila`,
`julian` y `sofia` `@prueba.smartbody.com`, contrasena `Smartbody123`) con distintos objetivos y dos meses de medidas.

---

## Estructura del proyecto

```text
SmartBody/
├── android/                     Aplicacion Android (Kotlin + Compose, patron MVP)
├── services/                    Microservicios Spring Boot (Maven multimodulo)
│   ├── comun/                   Seguridad JWT, errores y cliente HTTP compartidos
│   ├── auth/                    Cuenta, JWT, perfil y foto
│   ├── planes/                  Catalogos, rutinas y nutricion (motor de reglas)
│   ├── progreso/                Medidas, chatbot y predicciones (Weka)
│   └── admin/                   Panel de administracion
├── database/                    Scripts SQL: esquema, datos iniciales y predicciones
├── devops/                      Nginx (gateway), Prometheus, Grafana, Maven y Jenkins
├── k8s/                         Manifiestos de Kubernetes (base, comun, ci) y script de despliegue
├── mineria/                     Modulo de mineria de datos con Weka (dataset, modelo y evidencia)
├── tests/e2e/                   Coleccion Postman de pruebas end-to-end
├── docs/                        Documentacion tecnica
├── docker-compose.yml           Despliegue local con Docker
└── keys/                        Claves RSA del JWT (no se versionan)
```

---

## Seguridad

- Contrasenas almacenadas con **BCrypt**; nunca en texto plano ni devueltas por la API.
- Autenticacion **JWT stateless** firmada con **RSA (RS256)**.
- La **clave privada permanece solo en el servicio auth**; los demas servicios y la aplicacion Android
  solo verifican o reciben el token.
- Todos los endpoints son privados salvo `/api/ping`, `/api/auth/register` y `/api/auth/login`.
- El gateway no publica `/internal/`: esas rutas son solo para la comunicacion entre servicios.
- Validacion de entradas **en la aplicacion y en los servicios** (nunca solo en el cliente).
- El token se guarda en **DataStore**, no en el codigo ni en archivos publicos.
- Trafico HTTP en claro permitido **solo** hacia el gateway de desarrollo; en un despliegue real debe usarse HTTPS.

---

## Pruebas

Servicios:

```powershell
cd services
.\mvnw.cmd test
```

Incluye JWT (token valido, manipulado, expirado, firmado con otra clave), registro y login (BCrypt,
correo duplicado, credenciales incorrectas), perfil, aislamiento de datos entre usuarios, los motores
de reglas, la validacion de la foto de perfil, el chatbot y las predicciones (carga del modelo,
validaciones, seguimiento y aislamiento entre usuarios). Incluye tambien los agentes adaptativos: reglas de
ajuste y de seguridad, politica epsilon-greedy con semilla, ciclo de aceptar y rechazar, idempotencia de los
mensajes, sesiones de adherencia y reintentos de envio.

Android:

```bash
cd android
./gradlew testDebugUnitTest
```

Incluye validaciones de formularios, formato de rutinas y medidas, saludo del chat, recordatorio de renovacion
y construccion de la peticion de prediccion, y los textos y calculos de los agentes (adherencia, dia de hoy).

Agentes adaptativos de extremo a extremo (script en Node, ver [`docs/AGENTES_ADAPTATIVOS.md`](docs/AGENTES_ADAPTATIVOS.md)):

```bash
SMARTBODY_AGENTES_DIAS_MINIMOS=0 SMARTBODY_AGENTES_EPSILON=0 SMARTBODY_AGENTES_SEMILLA=42 \
  node tests/e2e/flujo-agentes.mjs
```

End-to-end de la API (coleccion Postman ejecutada con Newman contra el gateway):

```bash
newman run tests/e2e/smartbody.postman_collection.json --env-var baseUrl=http://localhost:8080
```

---

## Integracion y entrega continua (CI/CD)

Cada `push` a `main` ejecuta el pipeline de **GitLab CI/CD** ([`.gitlab-ci.yml`](.gitlab-ci.yml)):
build -> test (servicios y Android) -> package -> docker (una imagen por servicio) -> deploy en un cluster
kind efimero con la coleccion end-to-end -> publish del APK en el **Package Registry**. Un lanzamiento
oficial se hace con *Run pipeline* y `PUBLICAR_RELEASE=true`: tras la aprobacion manual se etiqueta la
version (`vX.Y.Z`) y se crea el Release.

Equivalentes para Jenkins ([`Jenkinsfile`](Jenkinsfile)) y GitHub Actions
([`.github/workflows/lanzamiento.yml`](.github/workflows/lanzamiento.yml)).
Detalle en [`docs/GESTION_DE_LANZAMIENTO.md`](docs/GESTION_DE_LANZAMIENTO.md).

---

## Despliegue, operacion y monitoreo

```bash
docker compose up -d         # servidor con Docker: gateway en http://localhost/
k8s/desplegar.sh            # cluster Kubernetes: API en :30080, Grafana en :30300
```

Nginx es el unico punto de entrada ([`devops/nginx/gateway.conf`](devops/nginx/gateway.conf)). Prometheus y
Grafana monitorean los cuatro servicios con un panel provisionado ([`devops/prometheus/`](devops/prometheus/),
[`devops/grafana/`](devops/grafana/)). Detalle en
[`docs/DESPLIEGUE_Y_OPERACION.md`](docs/DESPLIEGUE_Y_OPERACION.md) y el diseno en
[`docs/ARQUITECTURA_MICROSERVICIOS.md`](docs/ARQUITECTURA_MICROSERVICIOS.md).

---

## Documentacion adicional

- [`docs/ARQUITECTURA_MICROSERVICIOS.md`](docs/ARQUITECTURA_MICROSERVICIOS.md) — division en auth, planes, progreso y admin, gateway y seguridad entre servicios
- [`docs/DESPLIEGUE_Y_OPERACION.md`](docs/DESPLIEGUE_Y_OPERACION.md) — Docker, Kubernetes, Nginx, Prometheus y Grafana
- [`docs/GESTION_DE_LANZAMIENTO.md`](docs/GESTION_DE_LANZAMIENTO.md) — pipeline de lanzamiento, repositorio de artefactos y release
- [`mineria/README.md`](mineria/README.md) — modelo Weka de tiempo al peso objetivo: datos, metodo y resultados
- [`docs/AGENTES_ADAPTATIVOS.md`](docs/AGENTES_ADAPTATIVOS.md) — agentes de progreso y de planes: que perciben, deciden y aprenden, reglas de seguridad y como probarlos
- [`docs/ARQUITECTURA.md`](docs/ARQUITECTURA.md) — capas, patron MVP, navegacion y extension a IA
- [`docs/API_ENDPOINTS.md`](docs/API_ENDPOINTS.md) — endpoints, formatos, reglas de generacion y codigos de estado
- [`docs/BASE_DE_DATOS.md`](docs/BASE_DE_DATOS.md) — modelo de datos y diagrama
- [`docs/CASOS_DE_PRUEBA.md`](docs/CASOS_DE_PRUEBA.md) — casos de prueba ejecutados
- [`docs/VERIFICACION_REQUISITOS.md`](docs/VERIFICACION_REQUISITOS.md) — cumplimiento de cada requisito del IEEE 830

---

## Aviso

Smartbody es un proyecto academico. Las rutinas y recomendaciones nutricionales que genera
**no sustituyen la valoracion de un profesional de la salud**.
