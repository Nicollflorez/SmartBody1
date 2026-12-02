package com.smartbody.progreso.agente;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartbody.progreso.cliente.ClienteUsuarioYPlanes;
import com.smartbody.progreso.entity.AgenteMemoria;
import com.smartbody.progreso.entity.FactorRespuesta;
import com.smartbody.progreso.entity.Medida;
import com.smartbody.progreso.entity.Prediccion;
import com.smartbody.progreso.repository.AgenteMemoriaRepository;
import com.smartbody.progreso.repository.FactorRespuestaRepository;
import com.smartbody.progreso.repository.MedidaRepository;
import com.smartbody.progreso.repository.PrediccionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.PlatformTransactionManager;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Ciclo percibir -> decidir -> actuar -> aprender del agente de progreso, con repositorios simulados. */
class AgenteProgresoTest {

    private static final long USUARIO = 4L;

    private PrediccionRepository predicciones;
    private MedidaRepository medidas;
    private FactorRespuestaRepository factores;
    private AgenteMemoriaRepository memoria;
    private ClienteAgentesPlanes planes;
    private RegistroMensajesAgente registro;
    private AgenteMetricas metricas;
    private ClienteUsuarioYPlanes clienteUsuario;
    private AgenteProgreso agente;

    @BeforeEach
    void preparar() {
        predicciones = mock(PrediccionRepository.class);
        medidas = mock(MedidaRepository.class);
        factores = mock(FactorRespuestaRepository.class);
        memoria = mock(AgenteMemoriaRepository.class);
        planes = mock(ClienteAgentesPlanes.class);
        registro = mock(RegistroMensajesAgente.class);
        metricas = mock(AgenteMetricas.class);
        clienteUsuario = mock(ClienteUsuarioYPlanes.class);
        agente = new AgenteProgreso(predicciones, medidas, factores, memoria, planes, registro, metricas,
                mock(PlatformTransactionManager.class), new ObjectMapper(), 7, clienteUsuario);
        when(planes.adherencia(any(), anyInt())).thenReturn(Optional.empty());
    }

    @Test
    void mantenerPesoSinEstimacionUsaLaPrimeraMedidaComoReferencia() {
        // Usuario con objetivo MANTENER_PESO y sin estimacion: referencia 80 kg hace 10 dias; hoy pesa 82 kg.
        Medida primera = new Medida();
        ReflectionTestUtils.setField(primera, "registradoEn", LocalDateTime.now().minusDays(10));
        primera.setUsuarioId(USUARIO);
        primera.setPesoKg(80.0);
        Medida ultima = new Medida();
        ReflectionTestUtils.setField(ultima, "registradoEn", LocalDateTime.now());
        ultima.setUsuarioId(USUARIO);
        ultima.setPesoKg(82.0);
        when(medidas.findByUsuarioIdOrderByRegistradoEnAsc(USUARIO)).thenReturn(List.of(primera, ultima));
        when(clienteUsuario.objetivoDeUsuario(USUARIO)).thenReturn(Optional.of("MANTENER_PESO"));

        PercepcionProgreso percepcion = agente.percibir(USUARIO);
        DecisionProgreso decision = agente.decidir(percepcion);

        assertThat(percepcion.objetivo()).isEqualTo("MANTENER_PESO");
        assertThat(percepcion.pesoInicial()).isEqualTo(80.0);
        assertThat(decision.estado()).isEqualTo(EstadoAgente.ESTANCADO);
        assertThat(decision.direccion()).isEqualTo("SUBE");
        assertThat(decision.informar()).isTrue();
    }

    @Test
    void sinEstimacionYSinObjetivoDeMantenerNoDecide() {
        when(medidas.findByUsuarioIdOrderByRegistradoEnAsc(USUARIO)).thenReturn(List.of(medida(80), medida(81)));
        when(clienteUsuario.objetivoDeUsuario(USUARIO)).thenReturn(Optional.of("PERDER_PESO"));

        assertThat(agente.percibir(USUARIO)).isNull();
    }

    @Test
    void sinPrediccionNoHayPercepcion() {
        when(predicciones.findByUsuarioIdOrderByFechaPrediccionDesc(USUARIO)).thenReturn(List.of());

        assertThat(agente.percibir(USUARIO)).isNull();
    }

    @Test
    void conMenosDeDosMedidasNoDecide() {
        when(predicciones.findByUsuarioIdOrderByFechaPrediccionDesc(USUARIO))
                .thenReturn(List.of(prediccion(LocalDateTime.now().minusDays(28))));
        when(medidas.findByUsuarioIdOrderByRegistradoEnAsc(USUARIO)).thenReturn(List.of(medida(80)));

        assertThat(agente.percibir(USUARIO)).isNull();
    }

    @Test
    void antesDeSieteDiasNoDecide() {
        when(predicciones.findByUsuarioIdOrderByFechaPrediccionDesc(USUARIO))
                .thenReturn(List.of(prediccion(LocalDateTime.now().minusDays(3))));
        when(medidas.findByUsuarioIdOrderByRegistradoEnAsc(USUARIO)).thenReturn(List.of(medida(80), medida(79)));

        assertThat(agente.percibir(USUARIO)).isNull();
    }

    @Test
    void sinTiempoTranscurridoNoDecideAunqueLaRegladeDiasSeaCero() {
        // Con 0 dias minimos (solo pruebas), una estimacion creada ahora mismo no tiene tiempo para medir ritmo.
        AgenteProgreso sinEsperaMinima = new AgenteProgreso(predicciones, medidas, factores, memoria, planes, registro,
                metricas, mock(PlatformTransactionManager.class), new ObjectMapper(), 0, clienteUsuario);
        when(predicciones.findByUsuarioIdOrderByFechaPrediccionDesc(USUARIO))
                .thenReturn(List.of(prediccion(LocalDateTime.now().plusSeconds(1))));
        when(medidas.findByUsuarioIdOrderByRegistradoEnAsc(USUARIO)).thenReturn(List.of(medida(80), medida(80)));

        assertThat(sinEsperaMinima.percibir(USUARIO)).isNull();
    }

    @Test
    void usaLaAdherenciaMedidaCuandoPlanesTieneSesiones() {
        when(predicciones.findByUsuarioIdOrderByFechaPrediccionDesc(USUARIO))
                .thenReturn(List.of(prediccion(LocalDateTime.now().minusDays(28))));
        when(medidas.findByUsuarioIdOrderByRegistradoEnAsc(USUARIO)).thenReturn(List.of(medida(80), medida(79)));
        when(planes.adherencia(USUARIO, 14)).thenReturn(Optional.of(new AdherenciaRemota(7, 10, true)));

        PercepcionProgreso percepcion = agente.percibir(USUARIO);

        assertThat(percepcion.adherencia()).isCloseTo(0.7, within(1e-9));
        assertThat(percepcion.fuenteAdherencia()).isEqualTo("MEDIDA");
    }

    @Test
    void usaLaAdherenciaDeclaradaSiNuncaSeMarcoUnaSesion() {
        when(predicciones.findByUsuarioIdOrderByFechaPrediccionDesc(USUARIO))
                .thenReturn(List.of(prediccion(LocalDateTime.now().minusDays(28))));
        when(medidas.findByUsuarioIdOrderByRegistradoEnAsc(USUARIO)).thenReturn(List.of(medida(80), medida(79)));
        when(planes.adherencia(USUARIO, 14)).thenReturn(Optional.of(new AdherenciaRemota(0, 0, false)));

        PercepcionProgreso percepcion = agente.percibir(USUARIO);

        assertThat(percepcion.adherencia()).isCloseTo(0.8, within(1e-9));
        assertThat(percepcion.fuenteAdherencia()).isEqualTo("DECLARADA");
    }

    @Test
    void unEstancamientoPideInformeYActualizaElFactor() {
        // Pierde 1 kg en 4 semanas con un ritmo esperado de 1 kg/sem: ritmo real 0,25 -> ESTANCADO.
        DecisionProgreso decision = agente.decidir(percepcion(1.0));

        assertThat(decision.estado()).isEqualTo(EstadoAgente.ESTANCADO);
        assertThat(decision.informar()).isTrue();
        assertThat(decision.factorNuevo()).isCloseTo(0.775, within(1e-9));
        assertThat(decision.semanasAjustadas()).isCloseTo(10 / 0.775, within(1e-6));
    }

    @Test
    void actuarEnviaElInformeAPlanesYGuardaElFactor() {
        when(factores.findById(USUARIO)).thenReturn(Optional.empty());
        when(predicciones.findById(7L)).thenReturn(Optional.of(prediccion(LocalDateTime.now().minusDays(28))));

        agente.actuar(agente.decidir(percepcion(1.0)));

        verify(planes).enviarInforme(any(InformeAgente.class));
        verify(registro).registrarEnviado(any(), any(), any(), any(), any());
        verify(factores).save(any(FactorRespuesta.class));
    }

    @Test
    void unFalloDeRedAlEnviarElInformeNoRompeElCiclo() {
        when(factores.findById(USUARIO)).thenReturn(Optional.empty());
        doThrow(new IllegalStateException("planes caido")).when(planes).enviarInforme(any(InformeAgente.class));

        agente.actuar(agente.decidir(percepcion(1.0)));

        verify(registro).registrarFallido(any(), any(), any(), any(), any());
    }

    @Test
    void enRitmoNoInformaAPlanes() {
        // Pierde 4 kg en 4 semanas con meta de 1 kg/sem: ritmo real 1,0 -> EN_RITMO.
        PercepcionProgreso enRitmo = new PercepcionProgreso(USUARIO, 7L, "PERDER_PESO", 80.0, 70.0, 76.0, 10.0, 4.0,
                LocalDateTime.now().minusDays(28), 1.0, 1.0, "MEDIDA");

        DecisionProgreso decision = agente.decidir(enRitmo);
        agente.actuar(decision);

        assertThat(decision.estado()).isEqualTo(EstadoAgente.EN_RITMO);
        assertThat(decision.informar()).isFalse();
        verify(planes, never()).enviarInforme(any(InformeAgente.class));
    }

    @Test
    void laRecompensaSeGuardaEnLaMemoriaDelAjuste() {
        AgenteMemoria ajuste = new AgenteMemoria(USUARIO, "PROGRESO", "PERDER_PESO", null, "AJUSTE_APLICADO", "55", "{}");
        when(memoria.findFirstByUsuarioIdAndAgenteAndAccionAndReferencia(USUARIO, "PROGRESO", "AJUSTE_APLICADO", "55"))
                .thenReturn(Optional.of(ajuste));

        agente.aprender(USUARIO, 0.8, "55");

        assertThat(ajuste.getRecompensa()).isEqualTo(0.8);
        assertThat(ajuste.getRecompensaEn()).isNotNull();
    }

    /** Percepcion de un usuario que pesa 79 kg tras 4 semanas, con meta de 1 kg/sem. */
    private PercepcionProgreso percepcion(double adherencia) {
        return new PercepcionProgreso(USUARIO, 7L, "PERDER_PESO", 80.0, 70.0, 79.0, 10.0, 4.0,
                LocalDateTime.now().minusDays(28), 1.0, adherencia, "MEDIDA");
    }

    private static Prediccion prediccion(LocalDateTime fecha) {
        Prediccion p = new Prediccion();
        ReflectionTestUtils.setField(p, "id", 7L);
        p.setUsuarioId(USUARIO);
        p.setObjetivo("PERDER_PESO");
        p.setPesoInicialKg(80.0);
        p.setPesoObjetivoKg(70.0);
        p.setAlturaCm(175.0);
        p.setEdad(30);
        p.setSexo("MASCULINO");
        p.setSemanasEstimadas(10.0);
        p.setFechaPrediccion(fecha);
        p.setAdherenciaDeclaradaPct(80.0);
        return p;
    }

    private static Medida medida(double peso) {
        Medida m = new Medida();
        m.setUsuarioId(USUARIO);
        m.setPesoKg(peso);
        ReflectionTestUtils.setField(m, "registradoEn", LocalDateTime.now().minusDays(1));
        return m;
    }
}
