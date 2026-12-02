package com.smartbody.comun.agente;

/**
 * Ciclo de un agente adaptativo: percibir -> razonar (decidir) -> actuar -> aprender.
 * La memoria (recordar y planificar) vive en cada implementacion, en las tablas agente_memoria
 * y ajustes_plan. {@code percibir} devuelve {@code null} cuando no hay datos suficientes para decidir.
 *
 * @param <P> percepcion: datos que el agente reune del usuario
 * @param <D> decision: lo que el agente resuelve hacer
 */
public interface AgenteAdaptativo<P, D> {

    P percibir(Long usuarioId);

    D decidir(P percepcion);

    void actuar(D decision);

    void aprender(Long usuarioId, double recompensa, String contexto);
}
