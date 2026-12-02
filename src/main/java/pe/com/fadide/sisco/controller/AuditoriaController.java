package pe.com.fadide.sisco.controller;

import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import lombok.RequiredArgsConstructor;
import pe.com.fadide.sisco.dto.AuditoriaResponseDTO;
import pe.com.fadide.sisco.dto.FiltroBusqueda;
import pe.com.fadide.sisco.dto.PageResponse;
import pe.com.fadide.sisco.service.AuditoriaService;

/**
 * Consulta de la auditoría (solo ADMIN). Filtros: q (usuario, entidad o detalle), estado (acción),
 * desde/hasta (fecha) y entidad. Los registros los genera AuditoriaFilter; no hay altas manuales.
 */
@RestController
@RequestMapping("/api/auditoria")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class AuditoriaController {

    private final AuditoriaService auditoriaService;

    @GetMapping("/page")
    public ResponseEntity<PageResponse<AuditoriaResponseDTO>> paginar(
            @ParameterObject FiltroBusqueda filtro,
            @RequestParam(required = false) String entidad,
            @ParameterObject @PageableDefault(size = 20, sort = "fecha", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(auditoriaService.buscar(filtro, entidad, pageable));
    }
}
