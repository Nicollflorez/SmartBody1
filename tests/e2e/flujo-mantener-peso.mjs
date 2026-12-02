// Prueba de extremo a extremo del agente de progreso para MANTENER PESO, sin estimacion de Weka.
//
// El usuario tiene objetivo MANTENER_PESO. Su primera medida (62 kg) es la referencia. Al subir a 64 kg
// el agente lo ve fuera de la tolerancia (SUBE), propone bajar 150 kcal, el usuario lo acepta y el plan baja.
//
// Requisitos (solo entorno de pruebas): SMARTBODY_AGENTES_DIAS_MINIMOS=0, SMARTBODY_AGENTES_EPSILON=0,
// SMARTBODY_AGENTES_SEMILLA=42. Uso: node tests/e2e/flujo-mantener-peso.mjs   (Node 18 o superior).

const BASE = process.env.SMARTBODY_URL ?? "http://localhost:8080";
const email = `mantener.${Date.now()}@prueba.local`;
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
    // Respuesta sin cuerpo.
  }
  return { status: respuesta.status, body: json };
}

function comprobar(nombre, esperado, obtenido) {
  pasos.push({ nombre, esperado, obtenido, ok: String(obtenido) === String(esperado) });
}

await llamar("POST", "/api/auth/register", { nombre: "Prueba Mantener", email, password });
const login = await llamar("POST", "/api/auth/login", { email, password });
const token = login.body?.token ?? login.body?.accessToken;

const objetivos = await llamar("GET", "/api/objectives", null, token);
const mantener = objetivos.body.find((o) => o.codigo === "MANTENER_PESO");
const perfil = await llamar("PUT", "/api/users/profile", {
  edad: 30, sexo: "FEMENINO", pesoKg: 62, alturaCm: 165, nivelExperiencia: "INTERMEDIO",
  minutosPorSesion: 30, diasPorSemana: 5, objetivoId: mantener.id, restriccionIds: [],
}, token);
comprobar("perfil con objetivo MANTENER_PESO", 200, perfil.status);

comprobar("rutina generada", 201, (await llamar("POST", "/api/routines/generate", null, token)).status);
comprobar("plan nutricional generado", 201, (await llamar("POST", "/api/nutrition/generate", null, token)).status);
const planAntes = (await llamar("GET", "/api/nutrition/active", null, token)).body;

// Primera medida: referencia del usuario. Segunda: sube 2 kg, fuera de la tolerancia de 1 kg.
comprobar("referencia: medida 62 kg", 201, (await llamar("POST", "/api/progress", { pesoKg: 62 }, token)).status);
comprobar("medida 64 kg (dispara al agente)", 201, (await llamar("POST", "/api/progress", { pesoKg: 64 }, token)).status);

let pendientes = [];
for (let intento = 0; intento < 20 && pendientes.length === 0; intento++) {
  await new Promise((r) => setTimeout(r, 1500));
  pendientes = (await llamar("GET", "/api/ajustes/pendientes", null, token)).body ?? [];
}
comprobar("el agente propone bajar calorias (el peso subio)", "REDUCIR_CALORIAS", pendientes[0]?.accion);
const ajusteId = pendientes[0]?.id;

const aceptado = await llamar("POST", `/api/ajustes/${ajusteId}/aceptar`, null, token);
comprobar("aceptar el ajuste", "ACEPTADO", aceptado.body?.estado);
const planDespues = (await llamar("GET", "/api/nutrition/active", null, token)).body;
comprobar("el plan baja 150 kcal", planAntes.caloriasObjetivo - 150, planDespues.caloriasObjetivo);

const fallos = pasos.filter((p) => !p.ok);
for (const p of pasos) {
  console.log(`${p.ok ? "OK   " : "FALLO"} ${p.nombre} -> ${p.obtenido}${p.ok ? "" : " (esperado " + p.esperado + ")"}`);
}
console.log(fallos.length === 0 ? "FLUJO MANTENER PESO COMPLETO OK" : `FALLOS: ${fallos.length}`);
process.exitCode = fallos.length === 0 ? 0 : 1;
