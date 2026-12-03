package pe.com.fadide.sisco.service.implementation;

import java.util.Comparator;
import java.util.List;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ResponseStatusException;

import lombok.RequiredArgsConstructor;
import pe.com.fadide.sisco.dto.RolRequestDTO;
import pe.com.fadide.sisco.dto.RolResponseDTO;
import pe.com.fadide.sisco.model.Rol;
import pe.com.fadide.sisco.repository.RolRepository;
import pe.com.fadide.sisco.repository.UsuarioRepository;
import pe.com.fadide.sisco.service.RolService;

@Service
@RequiredArgsConstructor
public class RolServiceImpl implements RolService {

    /**
     * Roles de los que depende la seguridad (@PreAuthorize y SecurityConfig): se pueden describir,
     * pero no renombrar ni eliminar, porque el sistema dejaría de reconocer sus permisos.
     */
    public static final Set<String> ROLES_SISTEMA = Set.of("ADMIN", "GESTOR", "SUPERVISOR", "CLIENTE");

    private final RolRepository rolRepository;
    private final UsuarioRepository usuarioRepository;

    @Override
    @Transactional(readOnly = true)
    public List<RolResponseDTO> findAll() {
        return rolRepository.findAll().stream()
                .sorted(Comparator.comparing((Rol r) -> !ROLES_SISTEMA.contains(r.getNombre())).thenComparing(Rol::getNombre))
                .map(this::toResponse)
                .toList();
    }

    @Override
    @Transactional
    public RolResponseDTO create(RolRequestDTO dto) {
        String nombre = dto.getNombre().trim();
        if (rolRepository.findByNombre(nombre).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Ya existe un rol con el nombre " + nombre);
        }
        Rol rol = Rol.builder().nombre(nombre).descripcion(limpiar(dto.getDescripcion())).build();
        return toResponse(rolRepository.save(rol));
    }

    @Override
    @Transactional
    public RolResponseDTO update(Long id, RolRequestDTO dto) {
        Rol rol = buscar(id);
        String nombre = dto.getNombre().trim();
        // Regla: los roles del sistema conservan su nombre
        if (ROLES_SISTEMA.contains(rol.getNombre()) && !rol.getNombre().equals(nombre)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "El rol " + rol.getNombre() + " es del sistema: solo se puede modificar su descripción");
        }
        rolRepository.findByNombre(nombre)
                .filter(otro -> !otro.getIdRol().equals(id))
                .ifPresent(otro -> {
                    throw new ResponseStatusException(HttpStatus.CONFLICT, "Ya existe un rol con el nombre " + nombre);
                });
        rol.setNombre(nombre);
        rol.setDescripcion(limpiar(dto.getDescripcion()));
        return toResponse(rolRepository.save(rol));
    }

    @Override
    @Transactional
    public void deleteById(Long id) {
        Rol rol = buscar(id);
        if (ROLES_SISTEMA.contains(rol.getNombre())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "No se puede eliminar: " + rol.getNombre() + " es un rol del sistema");
        }
        // Regla: no se puede eliminar un rol que todavía tiene usuarios asignados
        if (usuarioRepository.existsByRol_IdRol(id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "No se puede eliminar: el rol tiene usuarios asignados. Reasígnelos primero");
        }
        rolRepository.delete(rol);
    }

    private Rol buscar(Long id) {
        return rolRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Rol no encontrado con ID: " + id));
    }

    private static String limpiar(String texto) {
        return StringUtils.hasText(texto) ? texto.trim() : null;
    }

    private RolResponseDTO toResponse(Rol r) {
        return RolResponseDTO.builder()
                .idRol(r.getIdRol())
                .nombre(r.getNombre())
                .descripcion(r.getDescripcion())
                .usuarios(usuarioRepository.countByRol_IdRol(r.getIdRol()))
                .sistema(ROLES_SISTEMA.contains(r.getNombre()))
                .build();
    }
}
