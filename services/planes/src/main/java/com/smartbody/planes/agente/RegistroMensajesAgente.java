package com.smartbody.planes.agente;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartbody.planes.entity.AgenteMensaje;
import com.smartbody.planes.repository.AgenteMensajeRepository;
import org.springframework.stereotype.Component;

/** Registro de los mensajes entre agentes. El receptor ignora los duplicados (idempotencia). */
@Component
public class RegistroMensajesAgente {

    static final String ENVIADO = "ENVIADO";
    static final String RECIBIDO = "RECIBIDO";

    private final AgenteMensajeRepository repositorio;
    private final ObjectMapper json;

    public RegistroMensajesAgente(AgenteMensajeRepository repositorio, ObjectMapper json) {
        this.repositorio = repositorio;
        this.json = json;
    }

    public boolean yaRecibido(String mensajeId) {
        return repositorio.existsByMensajeIdAndDireccion(mensajeId, RECIBIDO);
    }

    public void registrarRecibido(String mensajeId, String emisor, String receptor, String tipo, Object contenido) {
        repositorio.save(new AgenteMensaje(mensajeId, RECIBIDO, emisor, receptor, tipo, aJson(contenido), RECIBIDO));
    }

    public void registrarEnviado(String mensajeId, String emisor, String receptor, String tipo, Object contenido) {
        repositorio.save(new AgenteMensaje(mensajeId, ENVIADO, emisor, receptor, tipo, aJson(contenido), ENVIADO));
    }

    public void registrarFallido(String mensajeId, String emisor, String receptor, String tipo, Object contenido) {
        repositorio.save(new AgenteMensaje(mensajeId, ENVIADO, emisor, receptor, tipo, aJson(contenido), "FALLIDO"));
    }

    private String aJson(Object valor) {
        try {
            return json.writeValueAsString(valor);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("No se pudo registrar el mensaje del agente", e);
        }
    }
}
