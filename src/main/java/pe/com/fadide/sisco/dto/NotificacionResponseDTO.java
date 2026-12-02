package pe.com.fadide.sisco.dto;

import java.time.LocalDateTime;
import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class NotificacionResponseDTO {
    private Long idNotificacion;
    private String tipo;
    private String titulo;
    private String mensaje;
    private String ruta;
    private Boolean leida;
    private LocalDateTime fecha;

    /** Bandeja del usuario: últimas notificaciones y total sin leer (para el contador de la campana). */
    public record Bandeja(long noLeidas, List<NotificacionResponseDTO> notificaciones) {
    }
}
