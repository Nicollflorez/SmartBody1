package com.smartbody.planes.agente;

import org.junit.jupiter.api.Test;

import java.util.List;

import static com.smartbody.planes.agente.AccionAjuste.AGREGAR_CARDIO;
import static com.smartbody.planes.agente.AccionAjuste.AUMENTAR_CALORIAS;
import static com.smartbody.planes.agente.AccionAjuste.AUMENTAR_VOLUMEN;
import static com.smartbody.planes.agente.AccionAjuste.MANTENER;
import static com.smartbody.planes.agente.AccionAjuste.REDUCIR_CALORIAS;
import static com.smartbody.planes.agente.AccionAjuste.SEMANA_DESCARGA;
import static org.assertj.core.api.Assertions.assertThat;

/** Tabla de acciones permitidas y reglas de seguridad obligatorias del agente de planes. */
class ReglasAjusteTest {

    /** Hombre de 1,80 m con 2.000 kcal de plan, gasto de 2.200 y 3 dias de 45 minutos. */
    private static ReglasAjuste.Contexto hombre() {
        return new ReglasAjuste.Contexto(true, 2000, 2200, null, 1.80, 3, 45);
    }

    @Test
    void perderPesoEstancadoPermiteReducirCaloriasCardioOVolumen() {
        assertThat(ReglasAjuste.permitidas("PERDER_PESO", "ESTANCADO", null))
                .containsExactly(REDUCIR_CALORIAS, AGREGAR_CARDIO, AUMENTAR_VOLUMEN);
    }

    @Test
    void perderPesoDemasiadoRapidoSoloPermiteSubirCalorias() {
        assertThat(ReglasAjuste.permitidas("PERDER_PESO", "DEMASIADO_RAPIDO", null))
                .containsExactly(AUMENTAR_CALORIAS);
    }

    @Test
    void ganarMasaAdelantadoPermiteMantenerOSemanaDeDescarga() {
        assertThat(ReglasAjuste.permitidas("GANAR_MASA", "ADELANTADO", null))
                .containsExactly(MANTENER, SEMANA_DESCARGA);
    }

    @Test
    void mantenerPesoEligeLaCalibracionSegunLaDireccion() {
        assertThat(ReglasAjuste.permitidas("MANTENER_PESO", "ESTANCADO", "SUBE")).containsExactly(REDUCIR_CALORIAS);
        assertThat(ReglasAjuste.permitidas("MANTENER_PESO", "ESTANCADO", "BAJA")).containsExactly(AUMENTAR_CALORIAS);
    }

    @Test
    void sinAccionesParaEstadosQueNoLaTienen() {
        assertThat(ReglasAjuste.permitidas("GANAR_MASA", "DEMASIADO_RAPIDO", null)).isEmpty();
        assertThat(ReglasAjuste.permitidas("PERDER_PESO", "EN_RITMO", null)).isEmpty();
    }

    @Test
    void lasCaloriasNuncaBajanDelMinimoPorSexo() {
        // Hombre: 1.650 - 150 = 1.500 kcal, justo en el minimo: es seguro (gasto 1.700, balance 200).
        // Con 1.600 bajaria a 1.450, por debajo del minimo.
        ReglasAjuste.Contexto justo = new ReglasAjuste.Contexto(true, 1650, 1700, null, 1.80, 3, 45);
        ReglasAjuste.Contexto bajo = new ReglasAjuste.Contexto(true, 1600, 1700, null, 1.80, 3, 45);
        assertThat(ReglasAjuste.violacion(REDUCIR_CALORIAS, justo)).isNull();
        assertThat(ReglasAjuste.violacion(REDUCIR_CALORIAS, bajo)).contains("minimo seguro");
        // Mujer: el minimo es 1.200.
        ReglasAjuste.Contexto mujerBaja = new ReglasAjuste.Contexto(false, 1300, 1800, null, 1.60, 3, 45);
        assertThat(ReglasAjuste.violacion(REDUCIR_CALORIAS, mujerBaja)).contains("minimo seguro");
    }

    @Test
    void elBalanceEnergeticoNoSuperaSeiscientasKcal() {
        // Gasto 2.500 y plan de 1.800: reducir a 1.650 deja un deficit de 850 kcal.
        ReglasAjuste.Contexto deficitGrande = new ReglasAjuste.Contexto(true, 1800, 2500, null, 1.80, 3, 45);
        assertThat(ReglasAjuste.violacion(REDUCIR_CALORIAS, deficitGrande)).contains("600 kcal");
    }

    @Test
    void elPesoObjetivoNoPuedeDejarUnImcBajo() {
        ReglasAjuste.Contexto conObjetivo = hombre().conPesoObjetivo(50.0);
        assertThat(ReglasAjuste.violacion(AUMENTAR_VOLUMEN, conObjetivo)).contains("IMC");
    }

    @Test
    void elCardioSoloSiCabeEnLaDisponibilidad() {
        assertThat(ReglasAjuste.violacion(AGREGAR_CARDIO, hombre())).isNull();
        ReglasAjuste.Contexto sietesDias = new ReglasAjuste.Contexto(true, 2000, 2200, null, 1.80, 7, 45);
        ReglasAjuste.Contexto minutosCortos = new ReglasAjuste.Contexto(true, 2000, 2200, null, 1.80, 3, 20);
        assertThat(ReglasAjuste.violacion(AGREGAR_CARDIO, sietesDias)).contains("disponibilidad");
        assertThat(ReglasAjuste.violacion(AGREGAR_CARDIO, minutosCortos)).contains("disponibilidad");
    }

    @Test
    void elVolumenNoTocaLasReglasDeCalorias() {
        assertThat(ReglasAjuste.violacion(AUMENTAR_VOLUMEN, hombre())).isNull();
        assertThat(ReglasAjuste.violacion(MANTENER, hombre())).isNull();
    }

    @Test
    void laRazonVaEnEspanolSencillo() {
        String razon = ReglasAjuste.razon("ESTANCADO", REDUCIR_CALORIAS);
        assertThat(razon).contains("ritmo esperado").contains("bajar 150 kcal al día");
        assertThat(ReglasAjuste.razon("DEMASIADO_RAPIDO", AUMENTAR_CALORIAS)).contains("por tu salud");
    }

    @Test
    void laDeltaDeCaloriasEsDeCientoCincuenta() {
        assertThat(ReglasAjuste.deltaCalorias(REDUCIR_CALORIAS)).isEqualTo(-150);
        assertThat(ReglasAjuste.deltaCalorias(AUMENTAR_CALORIAS)).isEqualTo(150);
        assertThat(ReglasAjuste.deltaCalorias(AUMENTAR_VOLUMEN)).isZero();
        assertThat(List.of(ReglasAjuste.DIAS_ENTRE_AJUSTES, ReglasAjuste.DIAS_CADUCIDAD))
                .containsExactly(14, 7);
    }
}
