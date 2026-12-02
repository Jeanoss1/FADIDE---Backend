package pe.com.fadide.sisco.dto;

import java.time.LocalDateTime;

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
public class AuditoriaResponseDTO {
    private Long idAuditoria;
    private LocalDateTime fecha;
    private String usuario;
    private String accion;
    private String entidad;
    private Long idRegistro;
    private String metodo;
    private String ruta;
    private Integer estadoHttp;
    private String ip;
    private String detalle;
}
