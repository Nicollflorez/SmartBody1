// Prueba de extremo a extremo de las notificaciones de la app.
//
// Comprueba que el usuario recibe avisos de: rutina nueva, plan nuevo, bajar de peso (medida y perfil)
// y objetivo alcanzado; que cada aviso se entrega al celular una sola vez; y que el aviso de objetivo
// no se repite. Uso (Node 18+):  node tests/e2e/flujo-avisos.mjs   (variable opcional SMARTBODY_URL).

const BASE = process.env.SMARTBODY_URL ?? "http://localhost:8080";
const email = `avisos.${Date.now()}@prueba.local`;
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

// Espera hasta que aparezca un aviso del tipo indicado en la lista de pendientes (los avisos se generan en segundo plano).
async function esperarAviso(token, tipo, reintentos = 15) {
  const acumulados = [];
  for (let i = 0; i < reintentos; i++) {
    const nuevos = (await llamar("GET", "/api/notificaciones/pendientes-dispositivo", null, token)).body ?? [];
    acumulados.push(...nuevos);
    if (acumulados.some((n) => n.tipo === tipo)) return acumulados;
    await new Promise((r) => setTimeout(r, 1000));
  }
  return acumulados;
}

await llamar("POST", "/api/auth/register", { nombre: "Prueba Avisos", email, password });
const token = (await llamar("POST", "/api/auth/login", { email, password })).body.token;
const objetivo = (await llamar("GET", "/api/objectives", null, token)).body.find((o) => o.codigo === "PERDER_PESO");
await llamar("PUT", "/api/users/profile", {
  edad: 30, sexo: "FEMENINO", pesoKg: 62, alturaCm: 165, nivelExperiencia: "INTERMEDIO",
  minutosPorSesion: 30, diasPorSemana: 5, objetivoId: objetivo.id, restriccionIds: [],
}, token);

// Rutina y plan nuevos: cada uno debe generar su aviso.
comprobar("rutina generada", 201, (await llamar("POST", "/api/routines/generate", null, token)).status);
comprobar("plan nutricional generado", 201, (await llamar("POST", "/api/nutrition/generate", null, token)).status);
const deRutina = await esperarAviso(token, "RUTINA_NUEVA", 3);
comprobar("aviso de rutina nueva llega al celular", "RUTINA_NUEVA", deRutina.find((n) => n.tipo === "RUTINA_NUEVA")?.tipo);
comprobar("aviso de plan nuevo llega al celular", "PLAN_NUEVO", deRutina.find((n) => n.tipo === "PLAN_NUEVO")?.tipo);

// Estimacion con objetivo de 58 kg, y bajada de peso desde la medida.
await llamar("POST", "/api/predicciones/tiempo-perdida-peso", {
  pesoInicial: 62, pesoObjetivo: 58, alturaCm: 165, edad: 30, sexo: "FEMENINO", objetivo: "PERDER_PESO",
  nivelActividad: "MODERADO", nivelExperiencia: "INTERMEDIO", tipoActividad: "MIXTO",
  entrenamientosSemana: 5, minutosSesion: 30, restriccionesTotal: 0, caloriasObjetivo: 1800,
  adherenciaNutricional: 90, adherenciaEjercicio: 100,
}, token);
comprobar("primera medida 62 kg", 201, (await llamar("POST", "/api/progress", { pesoKg: 62 }, token)).status);
comprobar("medida 61 kg (bajo 1 kg)", 201, (await llamar("POST", "/api/progress", { pesoKg: 61 }, token)).status);
const bajada = await esperarAviso(token, "PESO_BAJO", 5);
comprobar("aviso 'has bajado de peso' llega", "PESO_BAJO", bajada.find((n) => n.tipo === "PESO_BAJO")?.tipo);
comprobar("el aviso de bajada dice cuanto falta", true,
  String(bajada.find((n) => n.tipo === "PESO_BAJO")?.mensaje ?? "").includes("Te faltan"));

// Cambio de peso desde el perfil: tambien cuenta como medida y tambien avisa.
comprobar("cambio de peso en el perfil a 58 kg", 200, (await llamar("PUT", "/api/users/profile", {
  edad: 30, sexo: "FEMENINO", pesoKg: 58, alturaCm: 165, nivelExperiencia: "INTERMEDIO",
  minutosPorSesion: 30, diasPorSemana: 5, objetivoId: objetivo.id, restriccionIds: [],
}, token)).status);
const objetivoAlcanzado = await esperarAviso(token, "OBJETIVO_ALCANZADO", 15);
comprobar("aviso 'objetivo alcanzado' llega desde el perfil", "OBJETIVO_ALCANZADO",
  objetivoAlcanzado.find((n) => n.tipo === "OBJETIVO_ALCANZADO")?.tipo);

// Cada aviso se entrega una sola vez y el de objetivo no se repite.
const otraVez = (await llamar("GET", "/api/notificaciones/pendientes-dispositivo", null, token)).body ?? [];
comprobar("ya entregados: no vuelven a llegar", 0, otraVez.length);
const todos = (await llamar("GET", "/api/notificaciones", null, token)).body ?? [];
comprobar("el aviso de objetivo aparece una sola vez", 1, todos.filter((n) => n.tipo === "OBJETIVO_ALCANZADO").length);

const fallos = pasos.filter((p) => !p.ok);
for (const p of pasos) {
  console.log(`${p.ok ? "OK   " : "FALLO"} ${p.nombre} -> ${p.obtenido}${p.ok ? "" : " (esperado " + p.esperado + ")"}`);
}
console.log(fallos.length === 0 ? "AVISOS COMPLETOS OK" : `FALLOS: ${fallos.length}`);
process.exitCode = fallos.length === 0 ? 0 : 1;
