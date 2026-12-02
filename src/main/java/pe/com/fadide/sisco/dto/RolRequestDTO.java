package pe.com.fadide.sisco.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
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
public class RolRequestDTO {

    // Mayúsculas y guion bajo, como los roles de Spring Security (ROLE_<NOMBRE>)
    @NotBlank(message = "El nombre del rol es obligatorio")
    @Pattern(regexp = "[A-Z_]{3,50}", message = "El nombre debe tener entre 3 y 50 letras mayúsculas o guion bajo (ej.: ASISTENTE_OBRA)")
    private String nombre;

    @Size(max = 200, message = "La descripción no puede superar 200 caracteres")
    private String descripcion;
}
