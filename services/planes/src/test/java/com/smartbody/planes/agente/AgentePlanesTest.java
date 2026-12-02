package com.smartbody.planes.agente;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartbody.planes.cliente.PerfilCliente;
import com.smartbody.planes.repository.AgenteMemoriaRepository;
import com.smartbody.planes.repository.AjustePlanRepository;
import com.smartbody.planes.repository.RestriccionRepository;
import com.smartbody.planes.service.NutricionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.PlatformTransactionManager;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/** Decisiones del agente de planes: que propone, cuando calla y cuando bloquea por salud. */
class AgentePlanesTest {

    private static final long USUARIO = 4L;

    private AgentePlanes agente;

    @BeforeEach
    void preparar() {
        agente = new AgentePlanes(mock(PerfilCliente.class), mock(NutricionService.class),
                mock(RestriccionRepository.class), mock(AjustePlanRepository.class), mock(AgenteMemoriaRepository.class),
                mock(AgentePlanesMetricas.class), new PoliticaAjuste(new Random(42), 0.0),
                mock(PlatformTransactionManager.class), new ObjectMapper(), 14, mock(com.smartbody.planes.notificacion.AvisosPlanes.class));
    }

    @Test
    void unEstancamientoPropone_laAccionPorDefecto_siEsSegura() {
        DecisionPlanes d = agente.decidir(percepcion("ESTANCADO", null, false, false, 2000, 2200));

        assertThat(d.accion()).isEqualTo(AccionAjuste.REDUCIR_CALORIAS);
        assertThat(d.propone()).isTrue();
        assertThat(d.bloqueada()).isFalse();
        assertThat(d.razon()).contains("ritmo esperado");
        assertThat(d.parametros()).containsEntry("caloriasNuevas", 1850);
    }

    @Test
    void conRestriccionDeSaludSeBloqueaYNoPropone() {
        DecisionPlanes d = agente.decidir(percepcion("ESTANCADO", null, true, false, 2000, 2200));

        assertThat(d.bloqueada()).isTrue();
        assertThat(d.propone()).isTrue();
        assertThat(d.razon()).contains("valoración médica");
    }

    @Test
    void conUnAjusteEnLasUltimasDosSemanasNoPropone() {
        DecisionPlanes d = agente.decidir(percepcion("ESTANCADO", null, false, true, 2000, 2200));

        assertThat(d.propone()).isFalse();
    }

    @Test
    void enRitmoOConBajaAdherenciaNoHayNadaQueProponer() {
        assertThat(agente.decidir(percepcion("EN_RITMO", null, false, false, 2000, 2200)).propone()).isFalse();
        assertThat(agente.decidir(percepcion("BAJA_ADHERENCIA", null, false, false, 2000, 2200)).propone()).isFalse();
    }

    @Test
    void siLaAccionDeSubirCaloriasNoEsSeguraSeQuedaEnMantener() {
        // Demasiado rapido: la unica accion es subir calorias, pero con un gasto de 1.000 kcal el balance
        // superaria 600 kcal. La regla de seguridad la descarta y la decision es MANTENER.
        DecisionPlanes d = agente.decidir(percepcion("DEMASIADO_RAPIDO", null, false, false, 1520, 1000));

        assertThat(d.accion()).isEqualTo(AccionAjuste.MANTENER);
        assertThat(d.propone()).isFalse();
    }

    @Test
    void mantenerPesoConPesoSobreLaReferenciaReducelasCalorias() {
        DecisionPlanes d = agente.decidir(new PercepcionPlanes(USUARIO, informe("MANTENER_PESO", "ESTANCADO", "SUBE"),
                "MANTENER_PESO", false, false, contexto(2000, 2200), Map.of(), Map.of()));

        assertThat(d.accion()).isEqualTo(AccionAjuste.REDUCIR_CALORIAS);
    }

    private PercepcionPlanes percepcion(String estado, String direccion, boolean salud, boolean reciente,
                                        int caloriasActuales, int gasto) {
        return new PercepcionPlanes(USUARIO, informe("PERDER_PESO", estado, direccion), "PERDER_PESO", salud, reciente,
                contexto(caloriasActuales, gasto), Map.of(), Map.of());
    }

    private static ReglasAjuste.Contexto contexto(int caloriasActuales, int gasto) {
        return new ReglasAjuste.Contexto(true, caloriasActuales, gasto, null, 1.80, 3, 45);
    }

    private static InformeRecibido informe(String objetivo, String estado, String direccion) {
        return new InformeRecibido("m-1", USUARIO, objetivo, estado, 0.25, 1.0, 0.9, "MEDIDA",
                LocalDateTime.now(), 70.0, direccion);
    }
}
