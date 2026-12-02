package pe.com.fadide.sisco.service;

public interface CorreoService {

    // Envío asíncrono: no retrasa la operación que originó la notificación
    void enviar(String destinatario, String asunto, String cuerpo);
}
