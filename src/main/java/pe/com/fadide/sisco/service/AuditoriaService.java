package pe.com.fadide.sisco.service;

import org.springframework.data.domain.Pageable;

import pe.com.fadide.sisco.dto.AuditoriaResponseDTO;
import pe.com.fadide.sisco.dto.FiltroBusqueda;
import pe.com.fadide.sisco.dto.PageResponse;
import pe.com.fadide.sisco.model.Auditoria;

public interface AuditoriaService {

    // Guarda el registro en su propia transacción: un fallo de auditoría no afecta la operación auditada
    void registrar(Auditoria auditoria);

    PageResponse<AuditoriaResponseDTO> buscar(FiltroBusqueda filtro, String entidad, Pageable pageable);
}
