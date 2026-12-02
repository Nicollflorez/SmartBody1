# Agentes adaptativos

Smartbody tiene dos agentes que cooperan entre sí, sin un orquestador central. Cada uno vive en su
servicio y sigue el ciclo **percibir → razonar → recordar → planificar → actuar → aprender**:

| Agente | Servicio | Qué hace |
|---|---|---|
| **AgenteProgreso** | `progreso` | Compara el peso real con la estimación de Weka, decide el estado del usuario, corrige la estimación con un factor personal y pide a planes un cambio cuando hace falta. |
| **AgentePlanes** | `planes` | Recibe el informe, elige un ajuste de rutina o de nutrición, lo propone al usuario y, solo si el usuario lo acepta, lo aplica. |

Los dos agentes **nunca cambian el plan por su cuenta**: el usuario siempre decide. La estimación de Weka
tampoco se modifica; la corregida se guarda aparte y se muestra junto a la original.

> **Aviso.** Las recomendaciones de los agentes son orientativas y no sustituyen a un profesional de la salud.

---

## 1. Qué percibe, decide y aprende cada agente

### AgenteProgreso (servicio `progreso`)

**Cuándo se activa**

- Después de cada medida guardada (`POST /api/progress`). Se ejecuta **en segundo plano, después de confirmar la
  transacción**: la respuesta al usuario nunca espera al agente ni se rompe si el agente falla.
- Una vez por semana (lunes a las 6:00, configurable con `SMARTBODY_AGENTES_CRON`) para los usuarios que tienen una
  estimación y no han registrado medidas en 7 días.

**Percibe** (solo si hay estimación activa, al menos 2 medidas y 7 días desde la estimación; si no, no decide):

- `ritmoEsperado = (pesoInicial − pesoObjetivo) / semanasEstimadas`
- `ritmoReal = (pesoInicial − pesoActual) / semanasTranscurridas` (en ganar masa, los signos se invierten)
- `adherencia` = sesiones completadas / planificadas en los últimos 14 días. Si el usuario nunca ha marcado una sesión,
  se usa el porcentaje que declaró al pedir la estimación y se marca como `DECLARADA`.

**Decide** el estado a partir de `ratio = ritmoReal / ritmoEsperado`:

| Estado | Condición |
|---|---|
| `BAJA_ADHERENCIA` | adherencia < 60 % **y** ratio < 0,85. No se pide cambiar el plan: solo se muestra un recordatorio. |
| `DEMASIADO_RAPIDO` | ratio > 1,5 en perder peso. |
| `ADELANTADO` | 1,15 < ratio ≤ 1,5 (y ratio > 1,5 en ganar masa). |
| `EN_RITMO` | 0,85 ≤ ratio ≤ 1,15. |
| `ESTANCADO` | ratio < 0,85. |

En mantener peso no hay ritmo: si la desviación respecto al peso de referencia es ≤ 1 kg es `EN_RITMO`; si no,
`ESTANCADO` con dirección `SUBE` o `BAJA`.

**Recuerda y aprende**

- **Factor de respuesta personal** (tabla `factor_respuesta`, inicia en 1,0). En cada percepción válida:
  `factor = 0,7 · factor + 0,3 · ratio`, recortado a [0,5 ; 2,0].
- **Estimación corregida**: `semanasAjustadas = semanasWeka / factor`. Se guarda en la estimación junto a la original
  y se expone en `GET /api/predicciones/{id}/seguimiento`.
- **Recompensa**: 14 días después de aplicar un ajuste calcula
  `r = max(0, 1 − |ritmoReal − ritmoMeta| / |ritmoMeta|)` y se la envía a planes. En mantener peso,
  `r = max(0, 1 − |desviación| / 2)`.

**Actúa**: si el estado no es `EN_RITMO` ni `BAJA_ADHERENCIA`, envía a planes
`POST /internal/agentes/planes/informe`.

### AgentePlanes (servicio `planes`)

**Recibe** el informe de progreso y reúne el contexto del usuario: su perfil, las calorías de su plan activo, el gasto
estimado, si tiene una restricción de salud y si ya se le propuso un ajuste en las últimas dos semanas.

**Acciones posibles**

| Acción | Efecto |
|---|---|
| `MANTENER` | Sin cambios. |
| `AUMENTAR_VOLUMEN` | +10 % de repeticiones y duración en los ejercicios de la rutina activa. |
| `AGREGAR_CARDIO` | Una sesión de cardio de 25 minutos, solo si cabe en la disponibilidad del usuario. |
| `REDUCIR_CALORIAS` | −150 kcal diarias (nueva versión del plan). |
| `AUMENTAR_CALORIAS` | +150 kcal diarias (nueva versión del plan). |
| `SEMANA_DESCARGA` | −30 % de volumen durante 7 días; al terminar se reactiva la versión anterior de la rutina. |

**Acciones permitidas por objetivo y estado**

| Objetivo | ESTANCADO | ADELANTADO | DEMASIADO_RAPIDO |
|---|---|---|---|
| Perder peso | REDUCIR_CALORIAS, AGREGAR_CARDIO, AUMENTAR_VOLUMEN | MANTENER | AUMENTAR_CALORIAS |
| Ganar masa muscular | AUMENTAR_CALORIAS, AUMENTAR_VOLUMEN | MANTENER, SEMANA_DESCARGA | — |
| Mejorar condición / resistencia | AUMENTAR_VOLUMEN, AGREGAR_CARDIO, SEMANA_DESCARGA | MANTENER | — |
| Mantener peso | REDUCIR (si sube) o AUMENTAR (si baja) | — | — |

**Selección con aprendizaje (epsilon-greedy)**

- Con probabilidad ε = 0,1 (configurable) elige una acción permitida al azar (exploración).
- Si no, elige la de mayor recompensa promedio **de ese usuario** para ese objetivo.
- **Arranque en frío**: si el usuario tiene menos de 2 resultados para una acción, usa el promedio **de todos los
  usuarios** con el mismo objetivo; si tampoco hay datos, usa la primera acción de la tabla (la regla por defecto).
- El azar es inyectable con semilla (`SMARTBODY_AGENTES_SEMILLA`), así que las pruebas son deterministas.

**Reglas de seguridad obligatorias**: una acción que viola alguna regla se descarta; si ninguna pasa, la decisión es
`MANTENER`.

- Calorías nunca por debajo de **1.500 kcal (hombres) / 1.200 kcal (mujeres y otras opciones)**.
- Balance energético de **máximo 600 kcal** frente al gasto estimado.
- El peso objetivo debe dejar un **IMC de 18,5 o más**.
- Como máximo **un ajuste cada 14 días** por usuario, y como máximo ±150 kcal o ±10 % de volumen por ciclo.
- Si el usuario tiene una **restricción de tipo SALUD**, no se propone ningún ajuste automático: la decisión queda
  registrada como `BLOQUEADA_POR_SALUD` con un aviso para consultar a un profesional.
- La validación de calorías, balance e IMC vive en `services/comun` (`ReglasSeguridadNutricion`) y la usan
  `progreso` (estimación) y `planes` (ajustes y generación del plan). Los valores son los mismos en ambos.

**Humano en el ciclo**

- El ajuste se guarda como `PROPUESTO` con una razón en español sencillo, por ejemplo:
  *"Tu progreso va por debajo del ritmo esperado; te proponemos bajar 150 kcal al día."*
- `GET /api/ajustes/pendientes` lista los ajustes que el usuario debe decidir.
- `POST /api/ajustes/{id}/aceptar` crea una **nueva versión** de la rutina o del plan (la anterior se desactiva, no se
  edita) y avisa a progreso. Si el usuario ya no cumple las reglas de seguridad, el ajuste se marca como expirado.
- `POST /api/ajustes/{id}/rechazar` registra recompensa 0 para esa acción.
- Las propuestas caducan a los **7 días** (`EXPIRADO`).
- Un usuario solo ve y resuelve **sus** ajustes. Si el ajuste es de otro, responde **404**.

---

## 2. Ciclo de mensajes entre agentes

```text
   usuario registra medida
          |  (despues de confirmar la transaccion, en segundo plano)
          v
  +------------------+   POST /internal/agentes/planes/informe    +------------------+
  |  AgenteProgreso  | -----------------------------------------> |   AgentePlanes   |
  |  (progreso)      |                                            |   (planes)       |
  |                  | <----------------------------------------- |                  |
  |                  |   POST /internal/agentes/progreso/          |  guarda ajuste   |
  |                  |        plan-ajustado  (al ACEPTAR)          |  PROPUESTO       |
  |                  |                                            |                  |
  |  recompensa a    | -----------------------------------------> |  aprende de la   |
  |  los 14 dias     |   POST /internal/agentes/planes/recompensa  |  recompensa      |
  +------------------+                                            +------------------+
          ^                                                               |
          |  GET /internal/agentes/planes/usuarios/{id}/adherencia        |
          +---------------------------------------------------------------+
```

- Cada mensaje lleva un `mensajeId` (UUID). El receptor **ignora los duplicados**.
- **Reintentos**: 3 intentos con esperas de 1 s y 3 s. Si todos fallan, el mensaje se registra como `FALLIDO` y el flujo
  del usuario no se ve afectado.
- Todos los mensajes quedan en la tabla `agente_mensajes`, con una fila por dirección (`ENVIADO` o `RECIBIDO`).
- Las rutas `/internal/` están protegidas con `X-Internal-Token` y el gateway las bloquea desde fuera (404).

---

## 3. Datos

Script `database/04_agentes.sql` (idempotente; se puede ejecutar varias veces):

| Tabla | Propósito |
|---|---|
| `sesiones_completadas` | Adherencia medida. Un usuario no puede marcar dos veces la misma sesión del mismo día. |
| `factor_respuesta` | Factor personal del agente de progreso. |
| `agente_memoria` | Percepciones, recordatorios, ajustes aplicados y recompensas. |
| `ajustes_plan` | Ajustes propuestos, su estado y la versión de rutina o plan que crearon. |
| `agente_mensajes` | Registro de los mensajes entre agentes. |
| `predicciones` (columnas nuevas) | `semanas_ajustadas`, `fecha_ajustada`, `factor_aplicado`, `adherencia_declarada_pct`. |

---

## 4. Configuración

| Variable | Servicio | Por defecto | Uso |
|---|---|---|---|
| `SMARTBODY_AGENTES_ENABLED` | progreso, planes | `true` | Con `false`, los agentes no hacen nada y la app se comporta como antes. |
| `SMARTBODY_AGENTES_CRON` | progreso | `0 0 6 * * MON` | Horario de la tarea semanal. |
| `SMARTBODY_AGENTES_DIAS_MINIMOS` | progreso | `7` | Días mínimos desde la estimación. Solo para pruebas. |
| `SMARTBODY_AGENTES_EPSILON` | planes | `0.1` | Probabilidad de explorar una acción al azar. |
| `SMARTBODY_AGENTES_SEMILLA` | planes | vacía | Semilla del azar. Vacía en producción. |
| `SMARTBODY_AGENTES_CRON_RECOMPENSAS` | progreso | `0 0 * * * *` | Cada cuánto se revisan las recompensas. |
| `SMARTBODY_AGENTES_DIAS_RECOMPENSA` | progreso | `14` | Días desde el ajuste hasta medir su recompensa. |
| `SMARTBODY_AGENTES_DIAS_CADUCIDAD` | planes | `7` | Días para que una propuesta sin respuesta caduque. |
| `SMARTBODY_AGENTES_DIAS_ENTRE_AJUSTES` | planes | `14` | Días mínimos entre dos propuestas al mismo usuario. |

Para probar sin esperar semanas, usa `tests/e2e/levantar-servicios.ps1 -Modo pruebas` (horarios cortos y plazos de
prueba). Con `-Modo produccion` (el predeterminado) no se define ninguna variable de prueba.
| `SMARTBODY_AGENTES_CRON_MANTENIMIENTO` | planes | `0 0 * * * *` | Cada cuánto se caducan propuestas y se revierten las semanas de descarga. |
| `SMARTBODY_URL_PROGRESO` | planes | `http://localhost:8083` | Dónde está progreso. |

**Métricas** (Prometheus, en `/actuator/prometheus`): `smartbody_agente_decisiones_total{agente,estado,accion}`,
`smartbody_agente_mensajes_total{tipo,estado}`, `smartbody_agente_recompensa_promedio{accion}` y
`smartbody_ajustes_total{estado}`. Grafana muestra el panel **Agentes adaptativos** en el dashboard
*Smartbody - Servicios*.

---

## 5. Cómo probarlo

### Pruebas unitarias

```bash
cd services && ./mvnw test          # comun, progreso y planes
cd android && ./gradlew testDebugUnitTest
```

### Prueba de extremo a extremo

Con la base de datos migrada (`04_agentes.sql`), los cuatro servicios en marcha y el gateway en el puerto 8080:

```bash
SMARTBODY_AGENTES_DIAS_MINIMOS=0 SMARTBODY_AGENTES_EPSILON=0 SMARTBODY_AGENTES_SEMILLA=42 \
  node tests/e2e/flujo-agentes.mjs
```

El script registra un usuario nuevo, dos medidas con el mismo peso y comprueba que aparece un ajuste propuesto,
que al aceptarlo el plan baja 150 kcal, que la estimación ajustada aparece y que `/internal/` responde 404.

---

## 6. Decisiones de implementación

Estas decisiones se tomaron al implementar la especificación. Cada una está marcada en el código.

- **Ventana de tiempo para el `ritmoReal`.** Se mide en milisegundos. Si la estimación no tiene tiempo transcurrido, no
  se decide (evita una división entre cero).
- **Fecha ajustada.** `fechaAjustada = fechaDeLaEstimación + semanasAjustadas`. La especificación decía "hoy + semanas
  ajustadas", pero `semanasAjustadas` es la duración total desde la estimación; así es coherente con la fecha que ya
  mostraba la app.
- **Tabla de mensajes compartida.** Como emisor y receptor escriben en la misma tabla, la restricción única es
  `(mensaje_id, dirección)`, no solo `mensaje_id`.
- **Reintentos.** Tres intentos con esperas de 1 s y 3 s entre ellos (dos esperas, no tres).
- **Restricción de salud.** Se toma como "requiere valoración médica" cualquier restricción de tipo `SALUD`; es el
  criterio que ya usa la app para avisar al usuario.
- **Informe ampliado.** El informe lleva dos campos opcionales más: `pesoObjetivo` (para la regla del IMC) y `direccion`
  (para mantener peso).
- **Sesiones solo del día actual.** Para evitar marcar sesiones pasadas y falsear la adherencia.

## 7. Limitaciones

- **Pocos datos al inicio.** Con pocas recompensas por usuario, la elección se apoya en el promedio global del objetivo.
- **Adherencia declarada como respaldo.** Hasta que el usuario marca sus sesiones, la adherencia es la que declaró.
- **Mantener peso no necesita Weka.** Sin estimación, el agente toma la primera medida del usuario como referencia y
  evalúa la desviación. Sí necesita que el usuario tenga el objetivo `MANTENER_PESO` en su perfil.
- **Perder y ganar peso sí dependen de Weka.** La estimación de Weka predice semanas hasta un peso objetivo; por eso
  solo acepta `PERDER_PESO` y `GANAR_MASA`. Reentrenar el modelo no lo cambia: no hay datos de tiempo para otros
  objetivos, y el modelo debe seguir siendo el mismo para comparar resultados.
- **Mejorar condición y resistencia no tienen agente.** Sus objetivos no tienen una magnitud numérica equivalente al
  peso (no hay "peso de referencia"). Para que el agente actúe sobre ellos haría falta una métrica medida por el usuario
  (por ejemplo, una prueba de cardio o la frecuencia cardíaca en reposo). Es un trabajo nuevo, no un ajuste.
- **El factor se aprende con un usuario.** No se comparte entre usuarios.
- **No es consejo médico.** Las reglas de seguridad reducen el riesgo, pero no sustituyen la valoración de un profesional.
- **Recompensas diferidas.** La recompensa de un ajuste se calcula 14 días después, en una revisión periódica. El horario
  es configurable (`SMARTBODY_AGENTES_CRON_RECOMPENSAS`) y en pruebas se acorta para comprobarla sin esperar.

## 8. Verificación en vivo de los enlaces

Probado contra el stack real (los cuatro servicios, la base y el gateway):

| Enlace | Resultado |
|---|---|
| progreso → planes: informe (ESTANCADO, perder y mantener) | Planes propone un ajuste PROPUESTO |
| planes → progreso: aviso de ajuste aceptado | Progreso guarda la memoria del ajuste y la referencia |
| progreso → planes: recompensa a los 14 días | Planes registra la recompensa del ajuste (0 en el caso probado, correcto) |
| planes: rechazar | Registra recompensa 0 para esa acción |
| planes: propuesta sin respuesta a los 7 días | Pasa a EXPIRADO |
| progreso → planes: adherencia | Devuelve sesiones completadas y planificadas |
| mensajes repetidos | Se ignoran (idempotencia) |
