package pe.com.fadide.sisco.service.implementation;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import pe.com.fadide.sisco.service.CorreoService;

/**
 * Envía las notificaciones por correo (SMTP). Si el correo está desactivado (MAIL_ENABLED=false) o el
 * servidor no responde, solo se registra en el log: la notificación dentro de la aplicación ya quedó guardada.
 */
@Slf4j
@Service
public class CorreoServiceImpl implements CorreoService {

    private final ObjectProvider<JavaMailSender> mailSender;
    private final boolean habilitado;
    private final String remitente;

    public CorreoServiceImpl(ObjectProvider<JavaMailSender> mailSender,
                             @Value("${sisco.correo.habilitado:false}") boolean habilitado,
                             @Value("${sisco.correo.remitente}") String remitente) {
        this.mailSender = mailSender;
        this.habilitado = habilitado;
        this.remitente = remitente;
    }

    @Async
    @Override
    public void enviar(String destinatario, String asunto, String cuerpo) {
        JavaMailSender sender = mailSender.getIfAvailable();
        if (!habilitado || sender == null) {
            log.debug("Correo desactivado; notificación a {}: {}", destinatario, asunto);
            return;
        }
        try {
            SimpleMailMessage mensaje = new SimpleMailMessage();
            mensaje.setFrom(remitente);
            mensaje.setTo(destinatario);
            mensaje.setSubject("[SISCO] " + asunto);
            mensaje.setText(cuerpo + "\n\n—\nSISCO · FADIDE Ingeniería y Construcción E.I.R.L.\n"
                    + "Este es un mensaje automático; no responda a este correo.");
            sender.send(mensaje);
        } catch (RuntimeException e) {
            log.warn("No se pudo enviar el correo a {}: {}", destinatario, e.getMessage());
        }
    }
}
