package pe.com.fadide.sisco.config;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Carga datos-demo.sql cuando la aplicación ya está lista (Hibernate creó las tablas y DataSeeder
 * registró los roles). Se activa con CARGAR_DATOS_DEMO=true; el script es idempotente, así que no
 * duplica datos en reinicios. Útil en la nube, donde no hay acceso por consola a la base de datos.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DatosDemoLoader {

    private final JdbcTemplate jdbcTemplate;

    @Value("${sisco.datos-demo.cargar:false}")
    private boolean cargar;

    @EventListener(ApplicationReadyEvent.class)
    public void cargarDatos() {
        if (!cargar) {
            return;
        }
        try {
            String sql = new ClassPathResource("datos-demo.sql").getContentAsString(StandardCharsets.UTF_8);
            jdbcTemplate.execute(sql);
            log.info("Datos de demostración verificados/cargados");
        } catch (IOException | RuntimeException e) {
            log.warn("No se pudieron cargar los datos de demostración: {}", e.getMessage());
        }
    }
}
