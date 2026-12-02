package pe.com.fadide.sisco.config;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import pe.com.fadide.sisco.model.Rol;
import pe.com.fadide.sisco.model.Usuario;
import pe.com.fadide.sisco.repository.RolRepository;
import pe.com.fadide.sisco.repository.UsuarioRepository;

@Component
@RequiredArgsConstructor
public class DataSeeder implements CommandLineRunner {

    private final RolRepository rolRepository;
    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${sisco.admin.correo}")
    private String adminCorreo;

    @Value("${sisco.admin.password}")
    private String adminPassword;

    @Override
    public void run(String... args) {
        Rol admin = rol("ADMIN", "Acceso total: usuarios, roles, auditoría y todos los módulos");
        rol("GESTOR", "Gestión contractual: clientes, obras, licencias, contratos, pagos y penalidades");
        rol("SUPERVISOR", "Trabajo de campo: supervisiones, observaciones y evidencias");
        // Rol asignado a quien se autoregistra desde el portal público
        rol("CLIENTE", "Portal Mi Obra: consulta el avance de sus obras");

        if (usuarioRepository.findByCorreo(adminCorreo).isEmpty()) {
            usuarioRepository.save(Usuario.builder()
                    .nombreCompleto("Administrador SISCO")
                    .correo(adminCorreo)
                    .documento("00000000")
                    .password(passwordEncoder.encode(adminPassword))
                    .activo(true)
                    .rol(admin)
                    .build());
        }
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
