package com.smartbody.planes.agente;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartbody.comun.error.ApiException;
import com.smartbody.planes.cliente.PerfilRemoto;
import com.smartbody.planes.entity.AjustePlan;
import com.smartbody.planes.entity.EstadoAjuste;
import com.smartbody.planes.entity.Rutina;
import com.smartbody.planes.repository.AjustePlanRepository;
import com.smartbody.planes.repository.RutinaRepository;
import com.smartbody.planes.repository.SesionCompletadaRepository;
import com.smartbody.planes.service.NutricionService;
import com.smartbody.planes.service.VersionadorRutina;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.PlatformTransactionManager;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Ciclo de los ajustes: idempotencia, aceptar crea una version nueva, rechazar aprende y la propiedad del ajuste. */
class AgentePlanesServicioTest {

    private static final long USUARIO = 4L;

    private AgentePlanes agente;
    private AjustePlanRepository ajustes;
    private RutinaRepository rutinas;
    private VersionadorRutina versionador;
    private RegistroMensajesAgente registro;
    private ClienteAgentesProgreso progreso;
    private AgentePlanesServicio servicio;

    @BeforeEach
    void preparar() {
        agente = mock(AgentePlanes.class);
        ajustes = mock(AjustePlanRepository.class);
        rutinas = mock(RutinaRepository.class);
        versionador = mock(VersionadorRutina.class);
        registro = mock(RegistroMensajesAgente.class);
        progreso = mock(ClienteAgentesProgreso.class);
        servicio = new AgentePlanesServicio(agente, ajustes, rutinas, mock(SesionCompletadaRepository.class),
                mock(NutricionService.class), versionador, registro, mock(AgentePlanesMetricas.class), progreso,
                mock(PlatformTransactionManager.class), new ObjectMapper(), true, 7, mock(com.smartbody.planes.notificacion.AvisosPlanes.class));
    }

    @Test
    void unInformeDuplicadoSeIgnora() {
        when(registro.yaRecibido("m-1")).thenReturn(true);
        InformeRecibido informe = informe("m-1");

        assertThat(servicio.procesarInforme(informe)).isEqualTo("DUPLICADO");
        verify(agente, org.mockito.Mockito.never()).actuar(any());
    }

    @Test
    void unaRecompensaDuplicadaSeIgnora() {
        when(registro.yaRecibido("r-1")).thenReturn(true);

        assertThat(servicio.procesarRecompensa(new RecompensaRecibida("r-1", USUARIO, 9L, 0.7)))
                .isEqualTo("DUPLICADO");
    }

    @Test
    void aceptarCreaUnaVersionNuevaDeLaRutinaYAvisaAProgreso() {
        AjustePlan propuesta = propuesta(AccionAjuste.AUMENTAR_VOLUMEN, EstadoAjuste.PROPUESTO);
        when(ajustes.findByIdAndUsuarioId(7L, USUARIO)).thenReturn(Optional.of(propuesta));
        when(agente.contextoDe(USUARIO, perfil())).thenReturn(contexto());
        Rutina actual = rutina(3L);
        when(rutinas.findFirstByUsuarioIdAndActivaTrueOrderByGeneradaEnDesc(USUARIO)).thenReturn(Optional.of(actual));
        Rutina nueva = rutina(12L);
        when(versionador.crearVersion(any(), any(), any(), any())).thenReturn(nueva);

        AjusteResponse respuesta = servicio.aceptar(USUARIO, 7L, perfil());

        assertThat(respuesta.estado()).isEqualTo("ACEPTADO");
        assertThat(respuesta.rutinaVersionNueva()).isEqualTo(12L);
        verify(versionador).crearVersion(USUARIO, actual, AccionAjuste.AUMENTAR_VOLUMEN, Set.of());
        verify(progreso).enviarAjusteAplicado(any(AjusteAplicado.class));
    }

    @Test
    void rechazarRegistraRecompensaCeroParaQueElAgenteAprenda() {
        AjustePlan propuesta = propuesta(AccionAjuste.REDUCIR_CALORIAS, EstadoAjuste.PROPUESTO);
        when(ajustes.findByIdAndUsuarioId(7L, USUARIO)).thenReturn(Optional.of(propuesta));

        AjusteResponse respuesta = servicio.rechazar(USUARIO, 7L);

        assertThat(respuesta.estado()).isEqualTo("RECHAZADO");
        verify(agente).aprender(USUARIO, 0.0, "7");
    }

    @Test
    void unAjusteAjenoResponde404() {
        when(ajustes.findByIdAndUsuarioId(7L, 99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> servicio.rechazar(99L, 7L))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("No existe un ajuste");
    }

    @Test
    void unAjusteYaResueltoNoSePuedeAceptarDeNuevo() {
        AjustePlan resuelto = propuesta(AccionAjuste.AUMENTAR_VOLUMEN, EstadoAjuste.ACEPTADO);
        when(ajustes.findByIdAndUsuarioId(7L, USUARIO)).thenReturn(Optional.of(resuelto));

        assertThatThrownBy(() -> servicio.aceptar(USUARIO, 7L, perfil()))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("ya no está pendiente");
    }

    @Test
    void unFalloAlAvisarAProgresoNoDeshaceElAjuste() {
        AjustePlan propuesta = propuesta(AccionAjuste.MANTENER, EstadoAjuste.PROPUESTO);
        when(ajustes.findByIdAndUsuarioId(7L, USUARIO)).thenReturn(Optional.of(propuesta));
        when(agente.contextoDe(USUARIO, perfil())).thenReturn(contexto());
        org.mockito.Mockito.doThrow(new IllegalStateException("progreso caido"))
                .when(progreso).enviarAjusteAplicado(any());

        AjusteResponse respuesta = servicio.aceptar(USUARIO, 7L, perfil());

        assertThat(respuesta.estado()).isEqualTo("ACEPTADO");
        verify(registro).registrarFallido(any(), any(), any(), any(), any());
    }

    @Test
    void conElAgenteDeshabilitadoNoHaceNada() {
        AgentePlanesServicio apagado = new AgentePlanesServicio(agente, ajustes, rutinas,
                mock(SesionCompletadaRepository.class), mock(NutricionService.class), versionador, registro,
                mock(AgentePlanesMetricas.class), progreso, mock(PlatformTransactionManager.class),
                new ObjectMapper(), false, 7, mock(com.smartbody.planes.notificacion.AvisosPlanes.class));

        assertThat(apagado.procesarInforme(informe("m-9"))).isEqualTo("DESHABILITADO");
    }

    private static AjustePlan propuesta(AccionAjuste accion, EstadoAjuste estado) {
        AjustePlan ajuste = new AjustePlan(USUARIO, accion.name(), "razon", "{}", estado);
        ReflectionTestUtils.setField(ajuste, "id", 7L);
        return ajuste;
    }

    private static Rutina rutina(long id) {
        Rutina r = new Rutina();
        ReflectionTestUtils.setField(r, "id", id);
        return r;
    }

    private static InformeRecibido informe(String mensajeId) {
        return new InformeRecibido(mensajeId, USUARIO, "PERDER_PESO", "ESTANCADO", 0.2, 1.0, 0.9, "MEDIDA",
                LocalDateTime.now(), 70.0, null);
    }

    private static ReglasAjuste.Contexto contexto() {
        return new ReglasAjuste.Contexto(true, 2000, 2200, null, 1.80, 3, 45);
    }

    private static PerfilRemoto perfil() {
        return new PerfilRemoto(30, null, 80.0, 180.0, null, 45, 3, null, List.of(), true);
    }
}
