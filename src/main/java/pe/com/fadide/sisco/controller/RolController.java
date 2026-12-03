package pe.com.fadide.sisco.controller;

import java.util.List;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import pe.com.fadide.sisco.dto.RolRequestDTO;
import pe.com.fadide.sisco.dto.RolResponseDTO;
import pe.com.fadide.sisco.service.RolService;

/** Administración de roles: solo ADMIN (también restringido en SecurityConfig para /api/roles/**). */
@RestController
@RequestMapping("/api/roles")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class RolController {

    private final RolService rolService;

    @GetMapping
    public ResponseEntity<List<RolResponseDTO>> listAll() {
        return ResponseEntity.ok(rolService.findAll());
    }

    @PostMapping
    public ResponseEntity<RolResponseDTO> create(@Valid @RequestBody RolRequestDTO dto) {
        return new ResponseEntity<>(rolService.create(dto), HttpStatus.CREATED);
    }

    // Los roles del sistema solo admiten cambios en su descripción
    @PutMapping("/{id}")
    public ResponseEntity<RolResponseDTO> update(@PathVariable Long id, @Valid @RequestBody RolRequestDTO dto) {
        return ResponseEntity.ok(rolService.update(id, dto));
    }

    // No se eliminan roles del sistema ni roles con usuarios asignados (409)
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        rolService.deleteById(id);
        return ResponseEntity.noContent().build();
    }
}
