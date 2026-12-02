package com.smartbody.planes.agente;

import java.util.Map;

/** Lo que el agente de planes reune antes de decidir: el informe de progreso y el contexto del usuario. */
public record PercepcionPlanes(Long usuarioId,
                               InformeRecibido informe,
                               String objetivo,
                               boolean restriccionSalud,
                               boolean ajusteReciente,
                               ReglasAjuste.Contexto contexto,
                               Map<AccionAjuste, PoliticaAjuste.Puntuacion> puntuacionesUsuario,
                               Map<AccionAjuste, PoliticaAjuste.Puntuacion> puntuacionesGlobales) {

    public PercepcionPlanes conInforme(InformeRecibido nuevoInforme) {
        ReglasAjuste.Contexto contextoConPeso = contexto.conPesoObjetivo(
                nuevoInforme == null ? null : nuevoInforme.pesoObjetivo());
        return new PercepcionPlanes(usuarioId, nuevoInforme, objetivo, restriccionSalud, ajusteReciente,
                contextoConPeso, puntuacionesUsuario, puntuacionesGlobales);
    }
}
