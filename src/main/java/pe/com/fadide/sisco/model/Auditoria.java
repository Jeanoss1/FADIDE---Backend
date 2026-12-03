package pe.com.fadide.sisco.model;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Registro de auditoría: quién (usuario), qué (acción sobre una entidad y su registro) y cuándo
 * (fecha y hora), con la IP de origen y un detalle sin datos sensibles. Solo se inserta; nunca se
 * modifica ni se elimina desde la aplicación.
 */
@Entity
@Table(name = "auditoria", indexes = {
        @Index(name = "idx_auditoria_fecha", columnList = "fecha"),
        @Index(name = "idx_auditoria_usuario", columnList = "usuario")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Auditoria {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_auditoria")
    private Long idAuditoria;

    @Column(name = "fecha", nullable = false)
    private LocalDateTime fecha;

    // Correo del usuario autenticado (o el intentado, en un inicio de sesión fallido)
    @Column(name = "usuario", nullable = false, length = 100)
    private String usuario;

    // CREAR, ACTUALIZAR, CAMBIAR_ESTADO, ELIMINAR, INICIO_SESION, INICIO_SESION_FALLIDO, ...
    @Column(name = "accion", nullable = false, length = 30)
    private String accion;

    @Column(name = "entidad", nullable = false, length = 60)
    private String entidad;

    @Column(name = "id_registro")
    private Long idRegistro;

    @Column(name = "metodo", nullable = false, length = 10)
    private String metodo;

    @Column(name = "ruta", nullable = false, length = 255)
    private String ruta;

    @Column(name = "estado_http", nullable = false)
    private Integer estadoHttp;

    @Column(name = "ip", length = 60)
    private String ip;

    @Column(name = "detalle", length = 1000)
    private String detalle;
}
