package com.smartbody.progreso.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/** Factor de respuesta personal aprendido por el agente de progreso (tabla factor_respuesta). */
@Entity
@Table(name = "factor_respuesta")
public class FactorRespuesta {

    @Id
    @Column(name = "usuario_id")
    private Long usuarioId;

    @Column(nullable = false)
    private Double factor = 1.0;

    @Column(name = "n_observaciones", nullable = false)
    private int nObservaciones;

    @Column(name = "actualizado_en", nullable = false)
    private LocalDateTime actualizadoEn = LocalDateTime.now();

    public FactorRespuesta() {
    }

    public FactorRespuesta(Long usuarioId) {
        this.usuarioId = usuarioId;
    }

    public Long getUsuarioId() { return usuarioId; }
    public Double getFactor() { return factor; }
    public int getNObservaciones() { return nObservaciones; }

    public void actualizar(double nuevoFactor) {
        this.factor = nuevoFactor;
        this.nObservaciones++;
        this.actualizadoEn = LocalDateTime.now();
    }
}
