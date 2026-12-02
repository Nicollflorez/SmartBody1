// Prueba de extremo a extremo de los agentes adaptativos a traves del gateway.
//
// Recorre: registro -> perfil -> rutina -> plan -> estimacion -> dos medidas con el mismo peso (el usuario
// queda estancado) -> el agente propone un ajuste -> el usuario lo acepta -> el plan baja 150 kcal ->
// sesiones de adherencia -> /internal/ bloqueado.
//
// Requisitos de la prueba (solo para entorno de pruebas, no de produccion):
//   SMARTBODY_AGENTES_DIAS_MINIMOS=0   (progreso: decide sin esperar 7 dias)
//   SMARTBODY_AGENTES_EPSILON=0        (planes: propone la accion por defecto, sin exploracion)
//   SMARTBODY_AGENTES_SEMILLA=42       (planes: azar reproducible)
//
// Uso (Node 18 o superior):   node tests/e2e/flujo-agentes.mjs
// Variable opcional: SMARTBODY_URL (por defecto http://localhost:8080).

const BASE = process.env.SMARTBODY_URL ?? "http://localhost:8080";
const email = `agentes.${Date.now()}@prueba.local`;
const password = "Prueba1234";
const pasos = [];

async function llamar(metodo, ruta, cuerpo, token) {
  const respuesta = await fetch(BASE + ruta, {
    method: metodo,
    headers: { "Content-Type": "application/json", ...(token ? { Authorization: "Bearer " + token } : {}) },
    body: cuerpo ? JSON.stringify(cuerpo) : undefined,
  });
  let json = null;
  try {
    json = await respuesta.json();
  } catch {
    // Respuesta sin cuerpo (por ejemplo, 404 del gateway).
  }
  return { status: respuesta.status, body: json };
}

function comprobar(nombre, esperado, obtenido) {
  pasos.push({ nombre, esperado, obtenido, ok: String(obtenido) === String(esperado) });
}

const registro = await llamar("POST", "/api/auth/register", { nombre: "Prueba Agentes", email, password });
comprobar("registro", 201, registro.status);

const login = await llamar("POST", "/api/auth/login", { email, password });
const token = login.body?.token ?? login.body?.accessToken;
comprobar("login", 200, login.status);

const objetivos = await llamar("GET", "/api/objectives", null, token);
const perder = objetivos.body.find((o) => o.codigo === "PERDER_PESO");
const perfil = await llamar("PUT", "/api/users/profile", {
  edad: 30, sexo: "FEMENINO", pesoKg: 62, alturaCm: 165, nivelExperiencia: "INTERMEDIO",
  minutosPorSesion: 30, diasPorSemana: 5, objetivoId: perder.id, restriccionIds: [],
}, token);
comprobar("perfil completo", 200, perfil.status);

comprobar("rutina generada", 201, (await llamar("POST", "/api/routines/generate", null, token)).status);
const rutina = (await llamar("GET", "/api/routines/active", null, token)).body;
comprobar("plan nutricional generado", 201, (await llamar("POST", "/api/nutrition/generate", null, token)).status);
const planAntes = (await llamar("GET", "/api/nutrition/active", null, token)).body;

const prediccion = await llamar("POST", "/api/predicciones/tiempo-perdida-peso", {
  pesoInicial: 62, pesoObjetivo: 58, alturaCm: 165, edad: 30, sexo: "FEMENINO", objetivo: "PERDER_PESO",
  nivelActividad: "MODERADO", nivelExperiencia: "INTERMEDIO", tipoActividad: "MIXTO",
  entrenamientosSemana: 5, minutosSesion: 30, restriccionesTotal: 0, caloriasObjetivo: 1800,
  adherenciaNutricional: 90, adherenciaEjercicio: 100,
}, token);
comprobar("prediccion creada", 201, prediccion.status);
const prediccionId = prediccion.body?.id;

// Dos medidas con el mismo peso: el ritmo real es 0, el usuario queda ESTANCADO. La segunda dispara al agente.
comprobar("medida 1", 201, (await llamar("POST", "/api/progress", { pesoKg: 62 }, token)).status);
comprobar("medida 2 (dispara al agente)", 201, (await llamar("POST", "/api/progress", { pesoKg: 62 }, token)).status);

let pendientes = [];
for (let intento = 0; intento < 20 && pendientes.length === 0; intento++) {
  await new Promise((r) => setTimeout(r, 1500));
  pendientes = (await llamar("GET", "/api/ajustes/pendientes", null, token)).body ?? [];
}
comprobar("el agente propone un ajuste", "REDUCIR_CALORIAS", pendientes[0]?.accion);
comprobar("el ajuste queda PROPUESTO", "PROPUESTO", pendientes[0]?.estado);
const ajusteId = pendientes[0]?.id;

const aceptado = await llamar("POST", `/api/ajustes/${ajusteId}/aceptar`, null, token);
comprobar("aceptar el ajuste", "ACEPTADO", aceptado.body?.estado);
const planDespues = (await llamar("GET", "/api/nutrition/active", null, token)).body;
comprobar("el plan baja 150 kcal", planAntes.caloriasObjetivo - 150, planDespues.caloriasObjetivo);

const seguimiento = (await llamar("GET", `/api/predicciones/${prediccionId}/seguimiento`, null, token)).body;
comprobar("la estimacion ajustada aparece junto a la de Weka", true, seguimiento.semanasAjustadas != null);
comprobar("el estado del agente aparece", "ESTANCADO", seguimiento.estadoAgente);

comprobar("sesion de adherencia marcada", 201,
  (await llamar("POST", "/api/routines/sesiones", { rutinaId: rutina.id, diaRutina: 1 }, token)).status);
comprobar("la misma sesion no se marca dos veces el mismo dia", 409,
  (await llamar("POST", "/api/routines/sesiones", { rutinaId: rutina.id, diaRutina: 1 }, token)).status);

comprobar("un ajuste ya resuelto no se acepta de nuevo", 409,
  (await llamar("POST", `/api/ajustes/${ajusteId}/aceptar`, null, token)).status);

const internoBloqueado = await fetch(BASE + "/internal/agentes/planes/informe", { method: "POST" });
comprobar("/internal/ bloqueado por el gateway", 404, internoBloqueado.status);

const fallos = pasos.filter((p) => !p.ok);
for (const p of pasos) {
  console.log(`${p.ok ? "OK   " : "FALLO"} ${p.nombre} -> ${p.obtenido}${p.ok ? "" : " (esperado " + p.esperado + ")"}`);
}
console.log(fallos.length === 0 ? "FLUJO DE AGENTES COMPLETO OK" : `FALLOS: ${fallos.length}`);
process.exitCode = fallos.length === 0 ? 0 : 1;
