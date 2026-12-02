package pe.com.fadide.sisco.service;

import java.util.List;

import org.springframework.data.domain.Pageable;

import pe.com.fadide.sisco.dto.FiltroBusqueda;
import pe.com.fadide.sisco.dto.PageResponse;
import pe.com.fadide.sisco.dto.UsuarioRequestDTO;
import pe.com.fadide.sisco.dto.UsuarioResponseDTO;
import pe.com.fadide.sisco.dto.UsuarioUpdateDTO;

public interface UsuarioService {

    List<UsuarioResponseDTO> findAll();

    UsuarioResponseDTO findById(Long id);

    UsuarioResponseDTO create(UsuarioRequestDTO dto);

    // correoActual: el administrador que realiza la operación (no puede quitarse a sí mismo el acceso)
    UsuarioResponseDTO update(Long id, UsuarioUpdateDTO dto, String correoActual);

    UsuarioResponseDTO cambiarEstado(Long id, boolean activo, String correoActual);

    void delete(Long id, String correoActual);

    PageResponse<UsuarioResponseDTO> buscar(FiltroBusqueda filtro, Pageable pageable);
}
