package pe.com.fadide.sisco.service.implementation;

import java.util.List;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ResponseStatusException;
import pe.com.fadide.sisco.dto.FiltroBusqueda;
import pe.com.fadide.sisco.dto.PageResponse;
import pe.com.fadide.sisco.dto.UsuarioRequestDTO;
import pe.com.fadide.sisco.dto.UsuarioResponseDTO;
import pe.com.fadide.sisco.dto.UsuarioUpdateDTO;
import pe.com.fadide.sisco.model.Rol;
import pe.com.fadide.sisco.model.Usuario;
import pe.com.fadide.sisco.repository.RolRepository;
import pe.com.fadide.sisco.repository.SupervisionRepository;
import pe.com.fadide.sisco.repository.UsuarioRepository;
import pe.com.fadide.sisco.service.UsuarioService;
import pe.com.fadide.sisco.util.Especificaciones;

@Service
@RequiredArgsConstructor
public class UsuarioServiceImpl implements UsuarioService {

    private static final String ADMIN = "ADMIN";

    private final UsuarioRepository usuarioRepository;
    private final RolRepository rolRepository;
    private final SupervisionRepository supervisionRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    @Transactional(readOnly = true)
    public List<UsuarioResponseDTO> findAll() {
        return usuarioRepository.findAll().stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public UsuarioResponseDTO findById(Long id) {
        return toResponse(buscar(id));
    }

    @Override
    @Transactional
    public UsuarioResponseDTO create(UsuarioRequestDTO dto) {
        // Regla: el correo de cada usuario es unico
        if (usuarioRepository.existsByCorreo(dto.getCorreo())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Ya existe un usuario registrado con el correo: " + dto.getCorreo());
        }
        // Regla: las contraseñas se guardan encriptadas (BCrypt), nunca en texto plano
        Usuario usuario = Usuario.builder()
                .nombreCompleto(dto.getNombreCompleto())
                .correo(dto.getCorreo())
                .documento(dto.getDocumento())
                .password(passwordEncoder.encode(dto.getPassword()))
                .activo(true)
                .rol(buscarRol(dto.getIdRol()))
                .build();
        return toResponse(usuarioRepository.save(usuario));
    }

    @Override
    @Transactional
    public UsuarioResponseDTO update(Long id, UsuarioUpdateDTO dto, String correoActual) {
        Usuario usuario = buscar(id);
        if (usuarioRepository.existsByCorreoAndIdUsuarioNot(dto.getCorreo(), id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Ya existe otro usuario registrado con el correo: " + dto.getCorreo());
        }
        Rol nuevoRol = buscarRol(dto.getIdRol());
        boolean dejaDeSerAdmin = ADMIN.equals(usuario.getRol().getNombre()) && !ADMIN.equals(nuevoRol.getNombre());
        if (dejaDeSerAdmin) {
            // Regla: el administrador no puede quitarse su propio rol ni dejar el sistema sin administradores
            if (esElMismo(usuario, correoActual)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "No puede quitarse a sí mismo el rol de administrador");
            }
            validarQueQuedaOtroAdmin(usuario);
        }
        usuario.setNombreCompleto(dto.getNombreCompleto());
        usuario.setCorreo(dto.getCorreo());
        usuario.setDocumento(dto.getDocumento());
        usuario.setRol(nuevoRol);
        if (StringUtils.hasText(dto.getPassword())) {
            usuario.setPassword(passwordEncoder.encode(dto.getPassword()));
        }
        return toResponse(usuarioRepository.save(usuario));
    }

    // Desactivar es la forma segura de "dar de baja": conserva el historial (supervisiones registradas)
    @Override
    @Transactional
    public UsuarioResponseDTO cambiarEstado(Long id, boolean activo, String correoActual) {
        Usuario usuario = buscar(id);
        if (!activo) {
            if (esElMismo(usuario, correoActual)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "No puede desactivar su propia cuenta");
            }
            if (ADMIN.equals(usuario.getRol().getNombre()) && Boolean.TRUE.equals(usuario.getActivo())) {
                validarQueQuedaOtroAdmin(usuario);
            }
        }
        usuario.setActivo(activo);
        return toResponse(usuarioRepository.save(usuario));
    }

    @Override
    @Transactional
    public void delete(Long id, String correoActual) {
        Usuario usuario = buscar(id);
        if (esElMismo(usuario, correoActual)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "No puede eliminar su propia cuenta");
        }
        if (ADMIN.equals(usuario.getRol().getNombre()) && Boolean.TRUE.equals(usuario.getActivo())) {
            validarQueQuedaOtroAdmin(usuario);
        }
        // Regla: un usuario con supervisiones registradas no se borra (se pierde la trazabilidad): se desactiva
        if (supervisionRepository.existsByUsuario_IdUsuario(id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "No se puede eliminar: el usuario tiene supervisiones registradas. Desactívelo en su lugar");
        }
        usuarioRepository.delete(usuario);
    }

    // Listado paginado con búsqueda y filtros (GET /api/{recurso}/page)
    @Override
    @Transactional(readOnly = true)
    public PageResponse<UsuarioResponseDTO> buscar(FiltroBusqueda filtro, Pageable pageable) {
        return PageResponse.of(usuarioRepository.findAll(Especificaciones.usuarios(filtro), pageable), this::toResponse);
    }

    private void validarQueQuedaOtroAdmin(Usuario usuario) {
        if (usuarioRepository.countByRol_NombreAndActivoTrue(ADMIN) <= 1 && Boolean.TRUE.equals(usuario.getActivo())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Debe quedar al menos un administrador activo en el sistema");
        }
    }

    private static boolean esElMismo(Usuario usuario, String correoActual) {
        return correoActual != null && correoActual.equalsIgnoreCase(usuario.getCorreo());
    }

    private Usuario buscar(Long id) {
        return usuarioRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Usuario no encontrado con ID: " + id));
    }

    private Rol buscarRol(Long idRol) {
        return rolRepository.findById(idRol)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Rol no encontrado con ID: " + idRol));
    }

    private UsuarioResponseDTO toResponse(Usuario u) {
        return UsuarioResponseDTO.builder()
                .idUsuario(u.getIdUsuario())
                .nombreCompleto(u.getNombreCompleto())
                .correo(u.getCorreo())
                .documento(u.getDocumento())
                .activo(u.getActivo())
                .idRol(u.getRol().getIdRol())
                .nombreRol(u.getRol().getNombre())
                .build();
    }
}
