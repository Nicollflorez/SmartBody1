package com.smartbody.planes.agente;

import java.util.Map;

/**
 * Resultado del razonamiento del agente de planes. Si {@code accion} es MANTENER y no esta bloqueada,
 * no se propone nada. Si {@code bloqueada} es verdadero, el usuario tiene una restriccion de salud.
 */
public record DecisionPlanes(Long usuarioId,
                             String objetivo,
                             String estado,
                             AccionAjuste accion,
                             boolean bloqueada,
                             String razon,
                             Map<String, Object> parametros) {

    public static DecisionPlanes mantener(Long usuarioId, String objetivo, String estado, String razon) {
        return new DecisionPlanes(usuarioId, objetivo, estado, AccionAjuste.MANTENER, false, razon, Map.of());
    }

    public boolean propone() {
        return accion != AccionAjuste.MANTENER || bloqueada;
    }
}
