package com.smartbody.progreso.agente;

import com.smartbody.comun.agente.ReintentoMensaje;
import com.smartbody.comun.cliente.ClienteServicios;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Optional;

/** Comunicacion del agente de progreso con el agente de planes (rutas internas, con reintentos). */
@Component
public class ClienteAgentesPlanes {

    private static final Logger log = LoggerFactory.getLogger(ClienteAgentesPlanes.class);
    private static final String RUTA = "/internal/agentes/planes";

    private final ClienteServicios cliente;
    private final String urlPlanes;
    private final ReintentoMensaje.Espera espera = Thread::sleep;

    public ClienteAgentesPlanes(ClienteServicios cliente, @Value("${smartbody.servicios.planes}") String urlPlanes) {
        this.cliente = cliente;
        this.urlPlanes = urlPlanes;
    }

    public void enviarInforme(InformeAgente informe) {
        ReintentoMensaje.conReintentos(
                () -> cliente.interno().post(urlPlanes + RUTA + "/informe", informe, Void.class), espera);
    }

    public void enviarRecompensa(RecompensaAgente recompensa) {
        ReintentoMensaje.conReintentos(
                () -> cliente.interno().post(urlPlanes + RUTA + "/recompensa", recompensa, Void.class), espera);
    }

    /** Vacio si planes no responde: el agente usa entonces la adherencia declarada por el usuario. */
    public Optional<AdherenciaRemota> adherencia(Long usuarioId, int dias) {
        try {
            return Optional.ofNullable(cliente.interno().get(
                    urlPlanes + RUTA + "/usuarios/" + usuarioId + "/adherencia?dias=" + dias, AdherenciaRemota.class));
        } catch (RuntimeException e) {
            log.warn("No se pudo consultar la adherencia del usuario {} en planes: {}", usuarioId, e.getMessage());
            return Optional.empty();
        }
    }
}
