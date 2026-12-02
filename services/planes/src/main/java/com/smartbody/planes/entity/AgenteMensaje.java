package com.smartbody.planes.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/** Mensajes entre agentes (tabla agente_mensajes). Una fila por direccion: ENVIADO o RECIBIDO. */
@Entity
@Table(name = "agente_mensajes")
public class AgenteMensaje {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "mensaje_id", nullable = false, length = 36)
    private String mensajeId;

    @Column(nullable = false, length = 10)
    private String direccion;

    @Column(nullable = false, length = 20)
    private String emisor;

    @Column(nullable = false, length = 20)
    private String receptor;

    @Column(nullable = false, length = 40)
    private String tipo;

    @Column(columnDefinition = "JSON")
    private String contenido;

    @Column(nullable = false, length = 20)
    private String estado;

    @Column(name = "creado_en", nullable = false)
    private LocalDateTime creadoEn = LocalDateTime.now();

    public AgenteMensaje() {
    }

    public AgenteMensaje(String mensajeId, String direccion, String emisor, String receptor, String tipo,
                         String contenido, String estado) {
        this.mensajeId = mensajeId;
        this.direccion = direccion;
        this.emisor = emisor;
        this.receptor = receptor;
        this.tipo = tipo;
        this.contenido = contenido;
        this.estado = estado;
    }

    public Long getId() { return id; }
    public String getMensajeId() { return mensajeId; }
    public String getDireccion() { return direccion; }
    public String getEstado() { return estado; }
    public LocalDateTime getCreadoEn() { return creadoEn; }
}
