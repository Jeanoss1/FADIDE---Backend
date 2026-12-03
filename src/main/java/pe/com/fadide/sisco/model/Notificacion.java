package pe.com.fadide.sisco.model;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Notificación dentro de la aplicación para un usuario destinatario (también se envía por correo). */
@Entity
@Table(name = "notificaciones", indexes = {
        @Index(name = "idx_notificacion_usuario", columnList = "id_usuario, leida"),
        @Index(name = "idx_notificacion_clave", columnList = "id_usuario, clave")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Notificacion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_notificacion")
    private Long idNotificacion;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_usuario", nullable = false)
    private Usuario usuario;

    // LICENCIA_POR_VENCER, LICENCIA_VENCIDA, PAGO_REGISTRADO, PENALIDAD_APLICADA, SUPERVISION_REGISTRADA
    @Column(name = "tipo", nullable = false, length = 40)
    private String tipo;

    @Column(name = "titulo", nullable = false, length = 120)
    private String titulo;

    @Column(name = "mensaje", nullable = false, length = 500)
    private String mensaje;

    // Ruta del frontend que abre el registro relacionado (ej.: /pages/contrato/detail/3)
    @Column(name = "ruta", length = 200)
    private String ruta;

    @Column(name = "leida", nullable = false)
    @Builder.Default
    private Boolean leida = false;

    @Column(name = "fecha", nullable = false)
    private LocalDateTime fecha;

    // Evita duplicados en avisos periódicos (ej.: LICENCIA_POR_VENCER:5:2026-12-20)
    @Column(name = "clave", length = 150)
    private String clave;
}
