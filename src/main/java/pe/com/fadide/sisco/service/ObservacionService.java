package pe.com.fadide.sisco.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import pe.com.fadide.sisco.exception.ResourceNotFoundException;
import pe.com.fadide.sisco.dto.ObservacionRequest;
import pe.com.fadide.sisco.dto.ObservacionResponse;
import pe.com.fadide.sisco.model.Observacion;
import pe.com.fadide.sisco.model.Supervision;
import pe.com.fadide.sisco.repository.ObservacionRepository;
import pe.com.fadide.sisco.repository.SupervisionRepository;
import pe.com.fadide.sisco.security.UsuarioActual;

// Patrón Singleton: bean de Spring con una única instancia
@Service
public class ObservacionService {

    private final ObservacionRepository observacionRepository;
    private final SupervisionRepository supervisionRepository;
    private final UsuarioActual usuarioActual;

    public ObservacionService(ObservacionRepository observacionRepository,
                              SupervisionRepository supervisionRepository,
                              UsuarioActual usuarioActual) {
        this.observacionRepository = observacionRepository;
        this.supervisionRepository = supervisionRepository;
        this.usuarioActual = usuarioActual;
    }

    @Transactional(readOnly = true)
    public List<ObservacionResponse> listar(Long idSupervision) {
        List<Observacion> observaciones = idSupervision == null
                ? observacionRepository.listarTodas()
                : observacionRepository.buscarPorSupervision(idSupervision);
        return observaciones.stream().map(ObservacionResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public ObservacionResponse obtener(Long id) {
        return ObservacionResponse.from(buscar(id));
    }

    @Transactional
    public ObservacionResponse crear(ObservacionRequest request) {
        Observacion observacion = Observacion.builder()
                .descripcion(request.descripcion().trim())
                .fecha(request.fecha())
                .supervision(buscarSupervision(request.idSupervision()))
                .build();
        return ObservacionResponse.from(observacionRepository.save(observacion));
    }

    @Transactional
    public ObservacionResponse actualizar(Long id, ObservacionRequest request) {
        Observacion observacion = buscar(id);
        usuarioActual.verificarObraAsignada(observacion.getSupervision().getContrato().getProyecto());
        observacion.setDescripcion(request.descripcion().trim());
        observacion.setFecha(request.fecha());
        observacion.setSupervision(buscarSupervision(request.idSupervision()));
        return ObservacionResponse.from(observacionRepository.save(observacion));
    }

    @Transactional
    public void eliminar(Long id) {
        Observacion observacion = buscar(id);
        usuarioActual.verificarObraAsignada(observacion.getSupervision().getContrato().getProyecto());
        observacionRepository.delete(observacion);
    }

    private Observacion buscar(Long id) {
        return observacionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Observación no encontrada con id " + id));
    }

    // Además de buscarla, verifica que la obra de la supervisión esté asignada al supervisor
    private Supervision buscarSupervision(Long idSupervision) {
        Supervision supervision = supervisionRepository.findById(idSupervision)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Supervisión no encontrada con id " + idSupervision));
        usuarioActual.verificarObraAsignada(supervision.getContrato().getProyecto());
        return supervision;
    }
}
