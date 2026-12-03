package pe.com.fadide.sisco.service.implementation;

import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import pe.com.fadide.sisco.dto.AuditoriaResponseDTO;
import pe.com.fadide.sisco.dto.FiltroBusqueda;
import pe.com.fadide.sisco.dto.PageResponse;
import pe.com.fadide.sisco.model.Auditoria;
import pe.com.fadide.sisco.repository.AuditoriaRepository;
import pe.com.fadide.sisco.service.AuditoriaService;
import pe.com.fadide.sisco.util.Especificaciones;

@Service
@RequiredArgsConstructor
public class AuditoriaServiceImpl implements AuditoriaService {

    private final AuditoriaRepository auditoriaRepository;

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void registrar(Auditoria auditoria) {
        auditoriaRepository.save(auditoria);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<AuditoriaResponseDTO> buscar(FiltroBusqueda filtro, String entidad, Pageable pageable) {
        return PageResponse.of(auditoriaRepository.findAll(Especificaciones.auditoria(filtro, entidad), pageable), this::toDTO);
    }

    private AuditoriaResponseDTO toDTO(Auditoria a) {
        return AuditoriaResponseDTO.builder()
                .idAuditoria(a.getIdAuditoria())
                .fecha(a.getFecha())
                .usuario(a.getUsuario())
                .accion(a.getAccion())
                .entidad(a.getEntidad())
                .idRegistro(a.getIdRegistro())
                .metodo(a.getMetodo())
                .ruta(a.getRuta())
                .estadoHttp(a.getEstadoHttp())
                .ip(a.getIp())
                .detalle(a.getDetalle())
                .build();
    }
}
