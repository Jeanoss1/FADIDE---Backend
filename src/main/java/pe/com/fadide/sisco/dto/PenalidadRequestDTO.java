package pe.com.fadide.sisco.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PenalidadRequestDTO {

    // MORA u OTRA (por defecto OTRA)
    @Pattern(regexp = "MORA|OTRA", message = "El tipo debe ser MORA u OTRA")
    private String tipo;

    // Obligatorio para la penalidad por mora
    @Positive(message = "Los días de atraso deben ser mayores que cero")
    @Max(value = 3650, message = "Los días de atraso no pueden superar 3650")
    private Integer diasAtraso;

    // Obligatorio para otras penalidades; en la mora se calcula
    @Positive(message = "El monto en UIT debe ser mayor que cero")
    @Digits(integer = 6, fraction = 4, message = "El monto en UIT admite hasta 6 enteros y 4 decimales")
    private BigDecimal montoUit;

    @NotNull(message = "La fecha de aplicación es obligatoria")
    private LocalDate fechaAplicacion;

    @NotBlank(message = "El motivo es obligatorio")
    @Size(max = 255, message = "El motivo no puede superar 255 caracteres")
    private String motivo;

    @Size(max = 30, message = "El estado no puede superar 30 caracteres")
    private String estado;

    @NotNull(message = "El contrato es obligatorio")
    private Long idContrato;
}
