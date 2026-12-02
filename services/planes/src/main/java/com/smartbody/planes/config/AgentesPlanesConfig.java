package com.smartbody.planes.config;

import com.smartbody.planes.agente.PoliticaAjuste;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.util.Random;

/**
 * Configuracion de los agentes de planes. La exploracion (epsilon) y la semilla del azar son configurables;
 * con semilla fija el comportamiento es reproducible (pruebas).
 */
@Configuration
@EnableScheduling
public class AgentesPlanesConfig {

    @Bean
    PoliticaAjuste politicaAjuste(@Value("${smartbody.agentes.epsilon:0.1}") double epsilon,
                                  @Value("${smartbody.agentes.semilla:}") String semilla) {
        Random azar = semilla == null || semilla.isBlank() ? new Random() : new Random(Long.parseLong(semilla));
        return new PoliticaAjuste(azar, epsilon);
    }
}
