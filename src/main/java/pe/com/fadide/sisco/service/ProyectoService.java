package pe.com.fadide.sisco.service;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import pe.com.fadide.sisco.exception.ConflictException;
import pe.com.fadide.sisco.exception.BadRequestException;
import pe.com.fadide.sisco.exception.ForbiddenException;
import pe.com.fadide.sisco.exception.ResourceNotFoundException;
import pe.com.fadide.sisco.dto.FiltroBusqueda;
import pe.com.fadide.sisco.dto.PageResponse;
import pe.com.fadide.sisco.dto.ProyectoRequest;
import pe.com.fadide.sisco.dto.ProyectoResponse;
import pe.com.fadide.sisco.model.Cliente;
import pe.com.fadide.sisco.model.Contratista;
import pe.com.fadide.sisco.model.EstadoProyecto;
import pe.com.fadide.sisco.model.Proyecto;
import pe.com.fadide.sisco.model.Usuario;
import pe.com.fadide.sisco.repository.ClienteRepository;
import pe.com.fadide.sisco.repository.ContratistaRepository;
import pe.com.fadide.sisco.repository.ContratoRepository;
import pe.com.fadide.sisco.repository.LicenciaRepository;
import pe.com.fadide.sisco.repository.ProyectoRepository;
import pe.com.fadide.sisco.repository.UsuarioRepository;
import pe.com.fadide.sisco.security.UsuarioActual;
import pe.com.fadide.sisco.util.Especificaciones;

// Patrón Singleton: bean de Spring con una única instancia
@Service
public class ProyectoService {

    private final ProyectoRepository proyectoRepository;
    private final ClienteRepository clienteRepository;
    private final ContratistaRepository contratistaRepository;
    private final LicenciaRepository licenciaRepository;
    private final ContratoRepository contratoRepository;
    private final UsuarioRepository usuarioRepository;
    private final UsuarioActual usuarioActual;

    public ProyectoService(ProyectoRepository proyectoRepository,
                           ClienteRepository clienteRepository,
                           ContratistaRepository contratistaRepository,
                           LicenciaRepository licenciaRepository,
                           ContratoRepository contratoRepository,
                           UsuarioRepository usuarioRepository,
                           UsuarioActual usuarioActual) {
        this.proyectoRepository = proyectoRepository;
        this.clienteRepository = clienteRepository;
        this.contratistaRepository = contratistaRepository;
        this.licenciaRepository = licenciaRepository;
        this.contratoRepository = contratoRepository;
        this.usuarioRepository = usuarioRepository;
        this.usuarioActual = usuarioActual;
    }

    @Transactional(readOnly = true)
    public List<ProyectoResponse> listar(EstadoProyecto estado, Long idCliente) {
        List<Proyecto> proyectos;
        if (estado != null && idCliente != null) {
            proyectos = proyectoRepository.buscarPorEstadoYCliente(estado, idCliente);
        } else if (estado != null) {
            proyectos = proyectoRepository.buscarPorEstado(estado);
        } else if (idCliente != null) {
            proyectos = proyectoRepository.buscarPorCliente(idCliente);
        } else {
            proyectos = proyectoRepository.listarTodos();
        }
        // El gestor y el supervisor solo ven las obras que tienen asignadas
        return proyectos.stream().filter(usuarioActual::puedeVer).map(ProyectoResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public ProyectoResponse obtener(Long id) {
        Proyecto proyecto = buscar(id);
        usuarioActual.verificarObraAsignada(proyecto);
        return ProyectoResponse.from(proyecto);
    }

    @Transactional
    public ProyectoResponse crear(ProyectoRequest request) {
        Proyecto proyecto = Proyecto.builder()
                .nombre(request.nombre().trim())
                .ubicacion(request.ubicacion().trim())
                .estado(request.estado() != null ? request.estado() : EstadoProyecto.PLANIFICADO)
                .cliente(buscarCliente(request.idCliente()))
                .contratistas(buscarContratistas(request.idContratistas()))
                .residente(textoOpcional(request.residente()))
                .cipResidente(textoOpcional(request.cipResidente()))
                .gestor(asignarResponsable(null, request.idGestor(), "GESTOR"))
                .supervisor(asignarResponsable(null, request.idSupervisor(), "SUPERVISOR"))
                .build();
        return ProyectoResponse.from(proyectoRepository.save(proyecto));
    }

    @Transactional
    public ProyectoResponse actualizar(Long id, ProyectoRequest request) {
        Proyecto proyecto = buscar(id);
        usuarioActual.verificarObraAsignada(proyecto);
        proyecto.setNombre(request.nombre().trim());
        proyecto.setUbicacion(request.ubicacion().trim());
        if (request.estado() != null) {
            proyecto.setEstado(request.estado());
        }
        proyecto.setCliente(buscarCliente(request.idCliente()));
        proyecto.setContratistas(buscarContratistas(request.idContratistas()));
        proyecto.setResidente(textoOpcional(request.residente()));
        proyecto.setCipResidente(textoOpcional(request.cipResidente()));
        proyecto.setGestor(asignarResponsable(proyecto.getGestor(), request.idGestor(), "GESTOR"));
        proyecto.setSupervisor(asignarResponsable(proyecto.getSupervisor(), request.idSupervisor(), "SUPERVISOR"));
        return ProyectoResponse.from(proyectoRepository.save(proyecto));
    }

    @Transactional
    public void eliminar(Long id) {
        Proyecto proyecto = buscar(id);
        if (licenciaRepository.existsByProyectoId(id)) {
            throw new ConflictException("No se puede eliminar el proyecto porque tiene una licencia asociada");
        }
        if (contratoRepository.existsByProyectoId(id)) {
            throw new ConflictException("No se puede eliminar el proyecto porque tiene un contrato asociado");
        }
        proyectoRepository.delete(proyecto);
    }

    private Proyecto buscar(Long id) {
        return proyectoRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Proyecto no encontrado con id " + id));
    }

    private Cliente buscarCliente(Long idCliente) {
        return clienteRepository.findById(idCliente)
                .orElseThrow(() -> new ResourceNotFoundException("Cliente no encontrado con id " + idCliente));
    }

    // Regla: solo el ADMIN asigna o cambia al gestor y al supervisor de la obra, y cada uno debe tener
    // el rol correspondiente y estar activo. Si el valor no cambia (p. ej., el gestor edita su obra), se conserva.
    private Usuario asignarResponsable(Usuario actual, Long idNuevo, String rol) {
        Long idActual = actual != null ? actual.getIdUsuario() : null;
        if (Objects.equals(idActual, idNuevo)) {
            return actual;
        }
        if (!usuarioActual.tieneRol("ADMIN")) {
            throw new ForbiddenException("Solo el administrador puede asignar o cambiar al "
                    + rol.toLowerCase() + " de una obra");
        }
        if (idNuevo == null) {
            return null;
        }
        Usuario usuario = usuarioRepository.findById(idNuevo)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado con id " + idNuevo));
        if (!rol.equals(usuario.getRol().getNombre()) || !Boolean.TRUE.equals(usuario.getActivo())) {
            throw new BadRequestException("El usuario " + usuario.getNombreCompleto() + " no es un "
                    + rol.toLowerCase() + " activo");
        }
        return usuario;
    }

    private static String textoOpcional(String valor) {
        return valor == null || valor.isBlank() ? null : valor.trim();
    }

    private Set<Contratista> buscarContratistas(Set<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return new HashSet<>();
        }
        List<Contratista> encontrados = contratistaRepository.findAllById(ids);
        if (encontrados.size() != ids.size()) {
            Set<Long> existentes = new HashSet<>();
            encontrados.forEach(c -> existentes.add(c.getIdContratista()));
            Set<Long> faltantes = new HashSet<>(ids);
            faltantes.removeAll(existentes);
            throw new ResourceNotFoundException("Contratistas no encontrados con id " + faltantes);
        }
        return new HashSet<>(encontrados);
    }

    // Listado paginado con búsqueda y filtros (GET /api/{recurso}/page)
    @Transactional(readOnly = true)
    public PageResponse<ProyectoResponse> buscar(FiltroBusqueda filtro, Pageable pageable) {
        Specification<Proyecto> spec = usuarioActual.filtrar(Especificaciones.proyectos(filtro));
        return PageResponse.of(proyectoRepository.findAll(spec, pageable), ProyectoResponse::from);
    }
}
