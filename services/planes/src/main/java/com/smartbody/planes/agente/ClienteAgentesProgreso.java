package com.smartbody.planes.agente;

import com.smartbody.comun.agente.ReintentoMensaje;
import com.smartbody.comun.cliente.ClienteServicios;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Comunicacion del agente de planes con el agente de progreso (rutas internas, con reintentos). */
@Component
public class ClienteAgentesProgreso {

    private final ClienteServicios cliente;
    private final String urlProgreso;
    private final ReintentoMensaje.Espera espera = Thread::sleep;

    public ClienteAgentesProgreso(ClienteServicios cliente, @Value("${smartbody.servicios.progreso}") String urlProgreso) {
        this.cliente = cliente;
        this.urlProgreso = urlProgreso;
    }

    public void enviarAjusteAplicado(AjusteAplicado aviso) {
        ReintentoMensaje.conReintentos(
                () -> cliente.interno().post(urlProgreso + "/internal/agentes/progreso/plan-ajustado", aviso, Void.class),
                espera);
    }
}
