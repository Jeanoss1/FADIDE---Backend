package pe.com.fadide.sisco.dto;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RolResponseDTO {
    private Long idRol;
    private String nombre;
    private String descripcion;
    // Cantidad de usuarios con este rol
    private long usuarios;
    // Rol del sistema (ADMIN, GESTOR, SUPERVISOR, CLIENTE): no se puede renombrar ni eliminar
    private boolean sistema;
}
