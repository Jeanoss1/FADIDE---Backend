package pe.com.fadide.sisco.service;

import java.util.List;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import pe.com.fadide.sisco.exception.ConflictException;
import pe.com.fadide.sisco.exception.ResourceNotFoundException;
import pe.com.fadide.sisco.dto.FiltroBusqueda;
import pe.com.fadide.sisco.dto.PageResponse;
import pe.com.fadide.sisco.dto.SupervisionRequest;
import pe.com.fadide.sisco.dto.SupervisionResponse;
import pe.com.fadide.sisco.model.Contrato;
import pe.com.fadide.sisco.model.Supervision;
import pe.com.fadide.sisco.model.Usuario;
import pe.com.fadide.sisco.repository.ContratoRepository;
import pe.com.fadide.sisco.repository.EvidenciaRepository;
import pe.com.fadide.sisco.repository.ObservacionRepository;
import pe.com.fadide.sisco.repository.SupervisionRepository;
import pe.com.fadide.sisco.repository.UsuarioRepository;
import pe.com.fadide.sisco.security.UsuarioActual;
import pe.com.fadide.sisco.util.Especificaciones;

// Patrón Singleton: bean de Spring con una única instancia
@Service
public class SupervisionService {

    private final SupervisionRepository supervisionRepository;
    private final ContratoRepository contratoRepository;
    private final ObservacionRepository observacionRepository;
    private final EvidenciaRepository evidenciaRepository;
    private final UsuarioRepository usuarioRepository;
    private final NotificacionService notificacionService;
    private final UsuarioActual usuarioActual;

    public SupervisionService(SupervisionRepository supervisionRepository,
                              ContratoRepository contratoRepository,
                              ObservacionRepository observacionRepository,
                              EvidenciaRepository evidenciaRepository,
                              UsuarioRepository usuarioRepository,
                              NotificacionService notificacionService,
                              UsuarioActual usuarioActual) {
        this.supervisionRepository = supervisionRepository;
        this.contratoRepository = contratoRepository;
        this.observacionRepository = observacionRepository;
        this.evidenciaRepository = evidenciaRepository;
        this.usuarioRepository = usuarioRepository;
        this.notificacionService = notificacionService;
        this.usuarioActual = usuarioActual;
    }

    @Transactional(readOnly = true)
    public List<SupervisionResponse> listar() {
        // El supervisor solo ve las supervisiones de sus obras asignadas
        return supervisionRepository.listarTodas().stream()
                .filter(s -> usuarioActual.puedeVer(s.getContrato().getProyecto()))
                .map(SupervisionResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public SupervisionResponse obtener(Long id) {
        return SupervisionResponse.from(buscar(id));
    }

    @Transactional(readOnly = true)
    public SupervisionResponse obtenerPorContrato(Long idContrato) {
        return supervisionRepository.buscarPorContrato(idContrato)
                .map(SupervisionResponse::from)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No existe una supervisión para el contrato con id " + idContrato));
    }

    @Transactional
    public SupervisionResponse crear(SupervisionRequest request, String correoAutenticado) {
        if (supervisionRepository.existsByContratoId(request.idContrato())) {
            throw new ConflictException("El contrato ya tiene una supervisión asociada");
        }
        Usuario autor = buscarUsuarioPorCorreo(correoAutenticado);
        Contrato contrato = buscarContrato(request.idContrato());
        usuarioActual.verificarObraAsignada(contrato.getProyecto());
        Supervision supervision = Supervision.builder()
                .fechaRegistro(request.fecha())
                .avancePorcentual(request.avance())
                .observaciones(request.descripcion())
                .contrato(contrato)
                .usuario(autor)
                .tipoAutor(autor.getRol().getNombre())
                .build();
        Supervision guardada = supervisionRepository.save(supervision);
        // El gestor de la obra ve el avance en el detalle del contrato (para la conformidad de pagos)
        notificacionService.notificarObra(contrato.getProyecto().getIdProyecto(), "SUPERVISION_REGISTRADA",
                "Supervisión en " + guardada.getContrato().getNumeroContrato(),
                autor.getNombreCompleto() + " registró una supervisión con " + request.avance() + " % de avance físico en el contrato "
                        + guardada.getContrato().getNumeroContrato() + ".",
                "/pages/contrato/detail/" + guardada.getContrato().getIdContrato(), null);
        return SupervisionResponse.from(guardada);
    }

    @Transactional
    public SupervisionResponse actualizar(Long id, SupervisionRequest request) {
        Supervision supervision = buscar(id);
        usuarioActual.verificarObraAsignada(supervision.getContrato().getProyecto());
        if (supervisionRepository.existsByContratoIdAndIdSupervisionNot(request.idContrato(), id)) {
            throw new ConflictException("El contrato ya tiene una supervisión asociada");
        }
        supervision.setFechaRegistro(request.fecha());
        supervision.setAvancePorcentual(request.avance());
        supervision.setObservaciones(request.descripcion());
        Contrato contrato = buscarContrato(request.idContrato());
        usuarioActual.verificarObraAsignada(contrato.getProyecto());
        supervision.setContrato(contrato);
        return SupervisionResponse.from(supervisionRepository.save(supervision));
    }

    @Transactional
    public void eliminar(Long id) {
        Supervision supervision = buscar(id);
        usuarioActual.verificarObraAsignada(supervision.getContrato().getProyecto());
        if (observacionRepository.existsBySupervisionId(id) || evidenciaRepository.existsBySupervisionId(id)) {
            throw new ConflictException(
                    "No se puede eliminar la supervisión porque tiene observaciones o evidencias asociadas");
        }
        supervisionRepository.delete(supervision);
    }

    private Supervision buscar(Long id) {
        return supervisionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Supervisión no encontrada con id " + id));
    }

    private Contrato buscarContrato(Long idContrato) {
        return contratoRepository.findById(idContrato)
                .orElseThrow(() -> new ResourceNotFoundException("Contrato no encontrado con id " + idContrato));
    }

    private Usuario buscarUsuarioPorCorreo(String correo) {
        return usuarioRepository.findByCorreo(correo)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario autenticado no encontrado con correo " + correo));
    }

    // Listado paginado con búsqueda y filtros (GET /api/{recurso}/page)
    @Transactional(readOnly = true)
    public PageResponse<SupervisionResponse> buscar(FiltroBusqueda filtro, Pageable pageable) {
        Specification<Supervision> spec = usuarioActual.filtrar(Especificaciones.supervisiones(filtro), "contrato", "proyecto");
        return PageResponse.of(supervisionRepository.findAll(spec, pageable), SupervisionResponse::from);
    }
}
