package pe.com.fadide.sisco.dto;

import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PenalidadResponseDTO {
    private Long idPenalidad;
    private String tipo;
    private Integer diasAtraso;
    private BigDecimal montoUit;
    private BigDecimal montoSoles;
    private LocalDate fechaAplicacion;
    private String motivo;
    private String estado;
    private Long idContrato;
}