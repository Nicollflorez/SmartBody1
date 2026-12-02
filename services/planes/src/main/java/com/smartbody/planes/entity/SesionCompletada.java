package com.smartbody.planes.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** Sesion de la rutina que el usuario marco como completada: la adherencia medida (tabla sesiones_completadas). */
@Entity
@Table(name = "sesiones_completadas")
public class SesionCompletada {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "usuario_id", nullable = false)
    private Long usuarioId;

    @Column(name = "rutina_id", nullable = false)
    private Long rutinaId;

    @Column(name = "dia_rutina", nullable = false)
    private int diaRutina;

    @Column(nullable = false)
    private LocalDate fecha;

    @Column(name = "creado_en", nullable = false)
    private LocalDateTime creadoEn = LocalDateTime.now();

    public SesionCompletada() {
    }

    public SesionCompletada(Long usuarioId, Long rutinaId, int diaRutina, LocalDate fecha) {
        this.usuarioId = usuarioId;
        this.rutinaId = rutinaId;
        this.diaRutina = diaRutina;
        this.fecha = fecha;
    }

    public Long getId() { return id; }
    public Long getUsuarioId() { return usuarioId; }
    public Long getRutinaId() { return rutinaId; }
    public int getDiaRutina() { return diaRutina; }
    public LocalDate getFecha() { return fecha; }
    public LocalDateTime getCreadoEn() { return creadoEn; }
}
