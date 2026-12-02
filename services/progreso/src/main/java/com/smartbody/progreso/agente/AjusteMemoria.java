package com.smartbody.progreso.agente;

/**
 * Datos de un ajuste guardados en la memoria para calcular su recompensa 14 dias despues.
 * {@code pesoReferencia} es el peso de partida de la estimacion (se usa en mantener peso).
 */
public record AjusteMemoria(String objetivo, double pesoEnAjuste, double pesoReferencia, double ritmoMeta) {
}
