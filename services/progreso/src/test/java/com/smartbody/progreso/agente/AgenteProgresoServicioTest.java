package com.smartbody.progreso.agente;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartbody.progreso.cliente.ClienteUsuarioYPlanes;
import com.smartbody.progreso.entity.AgenteMemoria;
import com.smartbody.progreso.entity.Prediccion;
import com.smartbody.progreso.repository.AgenteMemoriaRepository;
import com.smartbody.progreso.repository.FactorRespuestaRepository;
import com.smartbody.progreso.repository.MedidaRepository;
import com.smartbody.progreso.repository.PrediccionRepository;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.PlatformTransactionManager;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Recepcion de ajustes desde planes: idempotente por mensaje y sin registrar dos veces el mismo ajuste. */
class AgenteProgresoServicioTest {

    private final AgenteMemoriaRepository memoria = mock(AgenteMemoriaRepository.class);
    private final RegistroMensajesAgente registro = mock(RegistroMensajesAgente.class);

    private AgenteProgresoServicio servicio(boolean habilitado) {
        return new AgenteProgresoServicio(mock(AgenteProgreso.class), mock(MedidaRepository.class),
                mock(PrediccionRepository.class), memoria, mock(FactorRespuestaRepository.class),
                mock(ClienteAgentesPlanes.class), registro, mock(AgenteMetricas.class), new ObjectMapper(),
                mock(PlatformTransactionManager.class), habilitado, mock(ClienteUsuarioYPlanes.class), 14);
    }

    private static AjusteAplicadoMensaje ajuste(String mensajeId) {
        return new AjusteAplicadoMensaje(mensajeId, 4L, 2L, "REDUCIR_CALORIAS", 1820, null, LocalDateTime.now());
    }

    @Test
    void unMensajeYaRecibidoSeDevuelveComoDuplicado() {
        when(registro.yaRecibido("m-1")).thenReturn(true);

        assertThat(servicio(true).recibirAjustePlan(ajuste("m-1"))).isEqualTo("DUPLICADO");
        verify(registro, never()).registrarRecibido(anyString(), anyString(), anyString(), anyString(), any());
    }

    private final PrediccionRepository predicciones = mock(PrediccionRepository.class);

    private static Prediccion prediccion() {
        Prediccion p = new Prediccion();
        p.setUsuarioId(4L);
        p.setObjetivo("PERDER_PESO");
        p.setPesoInicialKg(62.0);
        p.setPesoObjetivoKg(58.0);
        p.setSemanasEstimadas(13.8);
        p.setFechaPrediccion(LocalDateTime.now().minusDays(10));
        return p;
    }

    private AgenteProgresoServicio servicioConPrediccion(boolean habilitado) {
        when(predicciones.findByUsuarioIdOrderByFechaPrediccionDesc(4L)).thenReturn(List.of(prediccion()));
        return new AgenteProgresoServicio(mock(AgenteProgreso.class), mock(MedidaRepository.class), predicciones,
                memoria, mock(FactorRespuestaRepository.class), mock(ClienteAgentesPlanes.class), registro,
                mock(AgenteMetricas.class), new ObjectMapper(), mock(PlatformTransactionManager.class), habilitado, mock(ClienteUsuarioYPlanes.class), 14);
    }

    @Test
    void unAjusteYaRegistradoNoSeGuardaOtraVezAunqueLlegueConOtroMensajeId() {
        when(registro.yaRecibido("m-2")).thenReturn(false);
        AgenteMemoria existente = new AgenteMemoria(4L, "PROGRESO", "PERDER_PESO", null, "AJUSTE_APLICADO", "2", "{}");
        when(memoria.findFirstByUsuarioIdAndAgenteAndAccionAndReferencia(eq(4L), eq("PROGRESO"),
                eq("AJUSTE_APLICADO"), eq("2"))).thenReturn(Optional.of(existente));

        assertThat(servicioConPrediccion(true).recibirAjustePlan(ajuste("m-2"))).isEqualTo("RECIBIDO");
        verify(memoria, never()).save(any(AgenteMemoria.class));
    }

    @Test
    void unAjusteNuevoSeRegistraParaCalcularsuRecompensa() {
        when(registro.yaRecibido("m-4")).thenReturn(false);
        when(memoria.findFirstByUsuarioIdAndAgenteAndAccionAndReferencia(eq(4L), eq("PROGRESO"),
                eq("AJUSTE_APLICADO"), eq("2"))).thenReturn(Optional.empty());

        assertThat(servicioConPrediccion(true).recibirAjustePlan(ajuste("m-4"))).isEqualTo("RECIBIDO");
        verify(memoria).save(any(AgenteMemoria.class));
    }

    @Test
    void unAjusteDeMantenerPesoSinEstimacionGuardaLaPrimeraMedidaComoReferencia() {
        // Sin prediccion: el ajuste es de mantener peso y la referencia es la primera medida del usuario.
        MedidaRepository medidas = mock(MedidaRepository.class);
        ClienteUsuarioYPlanes perfiles = mock(ClienteUsuarioYPlanes.class);
        com.smartbody.progreso.entity.Medida primera = new com.smartbody.progreso.entity.Medida();
        primera.setUsuarioId(4L);
        primera.setPesoKg(80.0);
        when(medidas.findByUsuarioIdOrderByRegistradoEnAsc(4L)).thenReturn(List.of(primera));
        when(medidas.findFirstByUsuarioIdOrderByRegistradoEnDesc(4L)).thenReturn(Optional.of(primera));
        when(perfiles.objetivoDeUsuario(4L)).thenReturn(Optional.of("MANTENER_PESO"));
        when(registro.yaRecibido("m-5")).thenReturn(false);
        when(memoria.findFirstByUsuarioIdAndAgenteAndAccionAndReferencia(eq(4L), eq("PROGRESO"),
                eq("AJUSTE_APLICADO"), eq("2"))).thenReturn(Optional.empty());
        AgenteProgresoServicio servicio = new AgenteProgresoServicio(mock(AgenteProgreso.class), medidas,
                mock(PrediccionRepository.class), memoria, mock(FactorRespuestaRepository.class),
                mock(ClienteAgentesPlanes.class), registro, mock(AgenteMetricas.class), new ObjectMapper(),
                mock(PlatformTransactionManager.class), true, perfiles, 14);

        assertThat(servicio.recibirAjustePlan(ajuste("m-5"))).isEqualTo("RECIBIDO");
        verify(memoria).save(any(AgenteMemoria.class));
    }

    @Test
    void conElAgenteDeshabilitadoNoRecibeNada() {
        assertThat(servicio(false).recibirAjustePlan(ajuste("m-3"))).isEqualTo("DESHABILITADO");
    }
}
