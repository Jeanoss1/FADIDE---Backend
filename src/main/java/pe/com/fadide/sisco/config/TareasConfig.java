package pe.com.fadide.sisco.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Habilita las tareas programadas (alertas de licencias) y el envío asíncrono de correos. */
@Configuration
@EnableAsync
@EnableScheduling
public class TareasConfig {
}
