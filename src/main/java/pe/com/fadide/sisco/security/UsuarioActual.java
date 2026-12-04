package pe.com.fadide.sisco.security;

import java.util.Objects;
import java.util.Optional;

import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import pe.com.fadide.sisco.exception.ForbiddenException;
import pe.com.fadide.sisco.model.Proyecto;
import pe.com.fadide.sisco.model.Usuario;
import pe.com.fadide.sisco.repository.UsuarioRepository;
import pe.com.fadide.sisco.util.Especificaciones;

/**
 * Asignación de obras por rol, como en una empresa de supervisión real: el ADMIN asigna a cada obra
 * un gestor (contratos, pagos, penalidades, licencias) y un supervisor (trabajo de campo). El GESTOR
 * y el SUPERVISOR solo ven y modifican lo de sus obras asignadas; el ADMIN ve todo.
 */
@Component
public class UsuarioActual {

    // campo = atributo de Proyecto que guarda al responsable ("gestor" o "supervisor")
    public record Asignacion(String campo, String rol, Long idUsuario) {
    }

    private final UsuarioRepository usuarioRepository;

    public UsuarioActual(UsuarioRepository usuarioRepository) {
        this.usuarioRepository = usuarioRepository;
    }

    public boolean tieneRol(String rol) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getAuthorities().stream()
                .anyMatch(a -> ("ROLE_" + rol).equals(a.getAuthority()));
    }

    // Restricción por obra del usuario autenticado; vacía para el ADMIN (y fuera de una petición)
    public Optional<Asignacion> asignacion() {
        String campo = tieneRol("GESTOR") ? "gestor" : tieneRol("SUPERVISOR") ? "supervisor" : null;
        if (campo == null) {
            return Optional.empty();
        }
        String correo = SecurityContextHolder.getContext().getAuthentication().getName();
        return usuarioRepository.findByCorreo(correo)
                .map(u -> new Asignacion(campo, campo.toUpperCase(), u.getIdUsuario()));
    }

    // Agrega al listado el filtro "solo mis obras"; rutaHastaObra = camino desde la entidad hasta Proyecto
    public <T> Specification<T> filtrar(Specification<T> spec, String... rutaHastaObra) {
        return asignacion()
                .map(a -> spec.and(Especificaciones.<T>asignadaA(a.campo(), a.idUsuario(), rutaHastaObra)))
                .orElse(spec);
    }

    // Para listados en memoria: ¿la obra está asignada al usuario autenticado (o es ADMIN)?
    public boolean puedeVer(Proyecto obra) {
        return asignacion().map(a -> esResponsable(obra, a)).orElse(true);
    }

    // Regla: el gestor y el supervisor solo operan sobre las obras que el administrador les asignó
    public void verificarObraAsignada(Proyecto obra) {
        asignacion().ifPresent(a -> {
            if (!esResponsable(obra, a)) {
                throw new ForbiddenException("La obra «" + obra.getNombre() + "» no está asignada a usted como "
                        + a.campo() + ". Solicite al administrador que se la asigne.");
            }
        });
    }

    private boolean esResponsable(Proyecto obra, Asignacion a) {
        Usuario responsable = "gestor".equals(a.campo()) ? obra.getGestor() : obra.getSupervisor();
        return responsable != null && Objects.equals(responsable.getIdUsuario(), a.idUsuario());
    }
}
