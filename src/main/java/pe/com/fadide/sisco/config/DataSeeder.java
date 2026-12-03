package pe.com.fadide.sisco.config;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import pe.com.fadide.sisco.model.Rol;
import pe.com.fadide.sisco.repository.RolRepository;

/**
 * Garantiza el catálogo de roles del sistema, del que dependen @PreAuthorize y las guardas del frontend.
 * El código no crea usuarios ni contiene contraseñas: los usuarios se registran en la base de datos
 * (script datos-demo.sql con contraseñas BCrypt) o desde la administración de usuarios.
 */
@Component
@RequiredArgsConstructor
public class DataSeeder implements CommandLineRunner {

    private final RolRepository rolRepository;

    @Override
    public void run(String... args) {
        rol("ADMIN", "Acceso total: usuarios, roles, auditoría y todos los módulos");
        rol("GESTOR", "Gestión contractual: clientes, obras, licencias, contratos, pagos y penalidades");
        rol("SUPERVISOR", "Trabajo de campo: supervisiones, observaciones y evidencias");
        // Rol asignado a quien se autoregistra desde el portal público
        rol("CLIENTE", "Portal Mi Obra: consulta el avance de sus obras");
    }

    // Crea el rol si no existe y completa su descripción si está vacía
    private Rol rol(String nombre, String descripcion) {
        Rol rol = rolRepository.findByNombre(nombre)
                .orElseGet(() -> rolRepository.save(Rol.builder().nombre(nombre).build()));
        if (rol.getDescripcion() == null) {
            rol.setDescripcion(descripcion);
            rol = rolRepository.save(rol);
        }
        return rol;
    }
}
