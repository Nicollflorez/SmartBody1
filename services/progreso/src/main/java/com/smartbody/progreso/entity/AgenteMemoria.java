package com.smartbody.progreso.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/** Memoria de los agentes: percepciones, avisos, ajustes aplicados y recompensas (tabla agente_memoria). */
@Entity
@Table(name = "agente_memoria")
public class AgenteMemoria {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "usuario_id", nullable = false)
    private Long usuarioId;

    @Column(nullable = false, length = 20)
    private String agente;

    @Column(length = 20)
    private String objetivo;

    @Column(name = "estado_percibido", length = 30)
    private String estadoPercibido;

    @Column(nullable = false, length = 40)
    private String accion;

    /** Identificador externo del objeto que se evalua (por ejemplo, el id del ajuste de plan). */
    @Column(length = 60)
    private String referencia;

    @Column(columnDefinition = "JSON")
    private String parametros;

    private Double recompensa;

    @Column(name = "creado_en", nullable = false)
    private LocalDateTime creadoEn = LocalDateTime.now();

    @Column(name = "recompensa_en")
    private LocalDateTime recompensaEn;

    public AgenteMemoria() {
    }

    public AgenteMemoria(Long usuarioId, String agente, String objetivo, String estadoPercibido, String accion,
                         String referencia, String parametros) {
        this.usuarioId = usuarioId;
        this.agente = agente;
        this.objetivo = objetivo;
        this.estadoPercibido = estadoPercibido;
        this.accion = accion;
        this.referencia = referencia;
        this.parametros = parametros;
    }

    public Long getId() { return id; }
    public Long getUsuarioId() { return usuarioId; }
    public String getAgente() { return agente; }
    public String getObjetivo() { return objetivo; }
    public String getEstadoPercibido() { return estadoPercibido; }
    public String getAccion() { return accion; }
    public String getReferencia() { return referencia; }
    public String getParametros() { return parametros; }
    public Double getRecompensa() { return recompensa; }
    public LocalDateTime getCreadoEn() { return creadoEn; }
    public LocalDateTime getRecompensaEn() { return recompensaEn; }

    public void registrarRecompensa(double valor, LocalDateTime cuando) {
        this.recompensa = valor;
        this.recompensaEn = cuando;
    }
}
