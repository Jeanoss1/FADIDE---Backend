package pe.com.fadide.sisco.service.implementation;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Set;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import pe.com.fadide.sisco.model.Licencia;
import pe.com.fadide.sisco.repository.LicenciaRepository;
import pe.com.fadide.sisco.service.NotificacionService;

/**
 * Tarea programada: todos los días a las 07:00 (y al iniciar la aplicación) avisa al ADMIN y al GESTOR
 * de las licencias que vencen en los próximos días y de las que vencieron recientemente.
 * La clave de cada aviso evita repetirlo para la misma licencia y fecha de vencimiento.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AlertaLicenciasTarea {

    private static final Set<String> DESTINATARIOS = Set.of("ADMIN", "GESTOR");
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final LicenciaRepository licenciaRepository;
    private final NotificacionService notificacionService;

    @Value("${sisco.notificaciones.dias-licencia:30}")
    private int diasAnticipacion;

    @EventListener(ApplicationReadyEvent.class)
    public void alIniciar() {
        revisar();
    }

    @Scheduled(cron = "0 0 7 * * *", zone = "America/Lima")
    public void revisar() {
        try {
            LocalDate hoy = LocalDate.now();
            for (Licencia l : licenciaRepository.buscarPorVencer(hoy, hoy.plusDays(diasAnticipacion))) {
                long dias = ChronoUnit.DAYS.between(hoy, l.getFechaVencimiento());
                notificacionService.notificarRoles(DESTINATARIOS, "LICENCIA_POR_VENCER",
                        "Licencia por vencer: " + l.getNumero(),
                        "La licencia " + l.getNumero() + " de la obra " + l.getProyecto().getNombre() + " vence el "
                                + l.getFechaVencimiento().format(FECHA) + (dias == 0 ? " (hoy)." : " (en " + dias + " días)."),
                        "/pages/licencia", "LICENCIA_POR_VENCER:" + l.getIdLicencia() + ":" + l.getFechaVencimiento());
            }
            for (Licencia l : licenciaRepository.buscarPorVencer(hoy.minusDays(diasAnticipacion), hoy.minusDays(1))) {
                notificacionService.notificarRoles(DESTINATARIOS, "LICENCIA_VENCIDA",
                        "Licencia vencida: " + l.getNumero(),
                        "La licencia " + l.getNumero() + " de la obra " + l.getProyecto().getNombre() + " venció el "
                                + l.getFechaVencimiento().format(FECHA) + ". Gestione su renovación.",
                        "/pages/licencia", "LICENCIA_VENCIDA:" + l.getIdLicencia() + ":" + l.getFechaVencimiento());
            }
        } catch (RuntimeException e) {
            log.warn("No se pudo revisar el vencimiento de licencias: {}", e.getMessage());
        }
    }
}
