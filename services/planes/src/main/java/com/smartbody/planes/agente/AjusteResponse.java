package com.smartbody.planes.agente;

import com.smartbody.planes.entity.AjustePlan;

import java.time.LocalDateTime;

/** Ajuste tal como lo ve el usuario en la app. */
public record AjusteResponse(Long id,
                             String accion,
                             String razon,
                             String estado,
                             LocalDateTime creadoEn,
                             LocalDateTime resueltoEn,
                             Long rutinaVersionNueva,
                             Long planVersionNuevo) {

    public static AjusteResponse desde(AjustePlan a) {
        return new AjusteResponse(a.getId(), a.getAccion(), a.getRazon(), a.getEstado().name(), a.getCreadoEn(),
                a.getResueltoEn(), a.getRutinaVersionNueva(), a.getPlanVersionNuevo());
    }
}
