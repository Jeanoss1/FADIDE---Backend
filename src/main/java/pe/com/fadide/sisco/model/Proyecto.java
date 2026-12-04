package pe.com.fadide.sisco.model;

import java.util.HashSet;
import java.util.Set;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "proyectos")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Proyecto {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_proyecto")
    private Long idProyecto;

    @NotBlank(message = "El nombre de la obra es obligatorio")
    @Size(max = 150, message = "El nombre no puede superar 150 caracteres")
    @Column(name = "nombre", nullable = false, length = 150)
    private String nombre;

    @NotBlank(message = "La ubicación es obligatoria")
    @Size(max = 200, message = "La ubicación no puede superar 200 caracteres")
    @Column(name = "ubicacion", nullable = false, length = 200)
    private String ubicacion;

    @NotNull(message = "El estado es obligatorio")
    @Enumerated(EnumType.STRING)
    @Column(name = "estado", nullable = false, length = 20)
    @Builder.Default
    private EstadoProyecto estado = EstadoProyecto.PLANIFICADO;

    @NotNull(message = "La obra debe pertenecer a un cliente")
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_cliente", nullable = false)
    private Cliente cliente;

    // Residente de obra: ingeniero colegiado que designa el contratista (no es usuario del sistema)
    @Size(max = 150, message = "El nombre del residente no puede superar 150 caracteres")
    @Column(name = "residente", length = 150)
    private String residente;

    @Size(max = 10, message = "El CIP del residente no puede superar 10 caracteres")
    @Column(name = "cip_residente", length = 10)
    private String cipResidente;

    // Responsables de la obra: los asigna el ADMIN y pueden quedar sin asignar.
    // Gestor: contratos, pagos, penalidades y licencias. Supervisor: supervisiones en campo.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_gestor")
    private Usuario gestor;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_supervisor")
    private Usuario supervisor;

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
            name = "proyecto_contratista",
            joinColumns = @JoinColumn(name = "id_proyecto"),
            inverseJoinColumns = @JoinColumn(name = "id_contratista")
    )
    @Builder.Default
    private Set<Contratista> contratistas = new HashSet<>();
}
