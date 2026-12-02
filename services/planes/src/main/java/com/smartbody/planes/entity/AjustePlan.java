package com.smartbody.planes.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/** Ajuste propuesto por el agente de planes; el usuario lo acepta o lo rechaza (tabla ajustes_plan). */
@Entity
@Table(name = "ajustes_plan")
public class AjustePlan {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "usuario_id", nullable = false)
    private Long usuarioId;

    @Column(nullable = false, length = 40)
    private String accion;

    @Column(nullable = false, length = 500)
    private String razon;

    @Column(columnDefinition = "JSON")
    private String parametros;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private EstadoAjuste estado = EstadoAjuste.PROPUESTO;

    @Column(name = "creado_en", nullable = false)
    private LocalDateTime creadoEn = LocalDateTime.now();

    @Column(name = "resuelto_en")
    private LocalDateTime resueltoEn;

    @Column(name = "rutina_version_nueva")
    private Long rutinaVersionNueva;

    @Column(name = "plan_version_nuevo")
    private Long planVersionNuevo;

    public AjustePlan() {
    }

    public AjustePlan(Long usuarioId, String accion, String razon, String parametros, EstadoAjuste estado) {
        this.usuarioId = usuarioId;
        this.accion = accion;
        this.razon = razon;
        this.parametros = parametros;
        this.estado = estado;
    }

    public Long getId() { return id; }
    public Long getUsuarioId() { return usuarioId; }
    public String getAccion() { return accion; }
    public String getRazon() { return razon; }
    public String getParametros() { return parametros; }
    public EstadoAjuste getEstado() { return estado; }
    public LocalDateTime getCreadoEn() { return creadoEn; }
    public LocalDateTime getResueltoEn() { return resueltoEn; }
    public Long getRutinaVersionNueva() { return rutinaVersionNueva; }
    public Long getPlanVersionNuevo() { return planVersionNuevo; }

    public void setParametros(String parametros) { this.parametros = parametros; }

    public void resolver(EstadoAjuste nuevoEstado, LocalDateTime cuando) {
        this.estado = nuevoEstado;
        this.resueltoEn = cuando;
    }

    public void vincularRutina(Long rutinaId) { this.rutinaVersionNueva = rutinaId; }

    public void vincularPlan(Long planId) { this.planVersionNuevo = planId; }
}
