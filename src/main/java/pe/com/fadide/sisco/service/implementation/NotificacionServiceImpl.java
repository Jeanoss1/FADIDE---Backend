package pe.com.fadide.sisco.service.implementation;

import pe.com.fadide.sisco.repository.ProyectoRepository;
import pe.com.fadide.sisco.model.Proyecto;
import java.util.List;
import java.util.ArrayList;
import java.time.LocalDateTime;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import lombok.RequiredArgsConstructor;
import pe.com.fadide.sisco.dto.NotificacionResponseDTO;
import pe.com.fadide.sisco.model.Notificacion;
import pe.com.fadide.sisco.model.Usuario;
import pe.com.fadide.sisco.repository.NotificacionRepository;
import pe.com.fadide.sisco.repository.UsuarioRepository;
import pe.com.fadide.sisco.service.CorreoService;
import pe.com.fadide.sisco.service.NotificacionService;

@Service
@RequiredArgsConstructor
public class NotificacionServiceImpl implements NotificacionService {

    private final NotificacionRepository notificacionRepository;
    private final UsuarioRepository usuarioRepository;
    private final CorreoService correoService;
    private final ProyectoRepository proyectoRepository;

    @Override
    @Transactional
    public void notificarRoles(Set<String> roles, String tipo, String titulo, String mensaje, String ruta, String clave) {
        enviar(usuarioRepository.findByRol_NombreInAndActivoTrue(roles), tipo, titulo, mensaje, ruta, clave);
    }

    @Override
    @Transactional
    public void notificarObra(Long idProyecto, String tipo, String titulo, String mensaje, String ruta, String clave) {
        List<Usuario> destinatarios = new ArrayList<>(usuarioRepository.findByRol_NombreInAndActivoTrue(Set.of("ADMIN")));
        proyectoRepository.findById(idProyecto)
                .map(Proyecto::getGestor)
                .filter(g -> Boolean.TRUE.equals(g.getActivo()))
                .ifPresent(destinatarios::add);
        enviar(destinatarios, tipo, titulo, mensaje, ruta, clave);
    }

    private void enviar(List<Usuario> destinatarios, String tipo, String titulo, String mensaje, String ruta, String clave) {
        String autor = usuarioActual();
        for (Usuario destinatario : destinatarios) {
            // Quien realizó la acción no se notifica a sí mismo
            if (destinatario.getCorreo().equalsIgnoreCase(autor)) {
                continue;
            }
            if (clave != null && notificacionRepository.existsByUsuario_IdUsuarioAndClave(destinatario.getIdUsuario(), clave)) {
                continue;
            }
            notificacionRepository.save(Notificacion.builder()
                    .usuario(destinatario)
                    .tipo(tipo)
                    .titulo(titulo)
                    .mensaje(mensaje)
                    .ruta(ruta)
                    .leida(false)
                    .fecha(LocalDateTime.now())
                    .clave(clave)
                    .build());
            correoService.enviar(destinatario.getCorreo(), titulo, "Hola " + destinatario.getNombreCompleto() + ",\n\n" + mensaje);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public NotificacionResponseDTO.Bandeja bandeja(String correo) {
        return new NotificacionResponseDTO.Bandeja(
                notificacionRepository.countByUsuario_CorreoAndLeidaFalse(correo),
                notificacionRepository.findTop30ByUsuario_CorreoOrderByFechaDesc(correo).stream().map(this::toDTO).toList());
    }

    @Override
    @Transactional
    public void marcarLeida(Long idNotificacion, String correo) {
        Notificacion n = notificacionRepository.findById(idNotificacion)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Notificación no encontrada"));
        // Cada usuario solo puede marcar sus propias notificaciones
        if (!n.getUsuario().getCorreo().equalsIgnoreCase(correo)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "La notificación pertenece a otro usuario");
        }
        n.setLeida(true);
        notificacionRepository.save(n);
    }

    @Override
    @Transactional
    public int marcarTodasLeidas(String correo) {
        return notificacionRepository.marcarTodasLeidas(correo);
    }

    private static String usuarioActual() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && !(auth instanceof AnonymousAuthenticationToken) ? auth.getName() : "";
    }

    private NotificacionResponseDTO toDTO(Notificacion n) {
        return NotificacionResponseDTO.builder()
                .idNotificacion(n.getIdNotificacion())
                .tipo(n.getTipo())
                .titulo(n.getTitulo())
                .mensaje(n.getMensaje())
                .ruta(n.getRuta())
                .leida(n.getLeida())
                .fecha(n.getFecha())
                .build();
    }
}
