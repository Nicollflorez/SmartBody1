package com.smartbody.progreso.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Activa el procesamiento asincrono y las tareas programadas de los agentes adaptativos. */
@Configuration
@EnableAsync
@EnableScheduling
public class AgentesConfig {
}
