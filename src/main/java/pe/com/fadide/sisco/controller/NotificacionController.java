package pe.com.fadide.sisco.controller;

import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import lombok.RequiredArgsConstructor;
import pe.com.fadide.sisco.dto.NotificacionResponseDTO;
import pe.com.fadide.sisco.service.NotificacionService;

/** Bandeja de notificaciones del usuario autenticado (cada uno ve solo las suyas). */
@RestController
@RequestMapping("/api/notificaciones")
@RequiredArgsConstructor
public class NotificacionController {

    private final NotificacionService notificacionService;

    @GetMapping
    public ResponseEntity<NotificacionResponseDTO.Bandeja> bandeja(Authentication authentication) {
        return ResponseEntity.ok(notificacionService.bandeja(authentication.getName()));
    }

    @PatchMapping("/{id}/leida")
    public ResponseEntity<Void> marcarLeida(@PathVariable Long id, Authentication authentication) {
        notificacionService.marcarLeida(id, authentication.getName());
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/leidas")
    public ResponseEntity<Map<String, Integer>> marcarTodas(Authentication authentication) {
        return ResponseEntity.ok(Map.of("actualizadas", notificacionService.marcarTodasLeidas(authentication.getName())));
    }
}
