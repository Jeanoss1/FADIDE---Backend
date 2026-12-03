package pe.com.fadide.sisco.service;

import java.util.List;

import pe.com.fadide.sisco.dto.RolRequestDTO;
import pe.com.fadide.sisco.dto.RolResponseDTO;

public interface RolService {

    List<RolResponseDTO> findAll();

    RolResponseDTO create(RolRequestDTO dto);

    RolResponseDTO update(Long id, RolRequestDTO dto);

    void deleteById(Long id);
}
