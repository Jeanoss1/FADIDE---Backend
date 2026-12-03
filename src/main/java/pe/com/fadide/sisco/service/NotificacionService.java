package pe.com.fadide.sisco.service;

import java.util.Set;

import pe.com.fadide.sisco.dto.NotificacionResponseDTO;

public interface NotificacionService {

    /**
     * Crea una notificación para cada usuario activo de los roles indicados (excepto quien realizó la
     * acción) y la envía por correo. Si se indica clave, no se repite para el mismo usuario.
     */
    void notificarRoles(Set<String> roles, String tipo, String titulo, String mensaje, String ruta, String clave);

    NotificacionResponseDTO.Bandeja bandeja(String correo);

    void marcarLeida(Long idNotificacion, String correo);

    int marcarTodasLeidas(String correo);
}
