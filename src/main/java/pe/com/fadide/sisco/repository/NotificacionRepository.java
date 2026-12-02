package pe.com.fadide.sisco.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import pe.com.fadide.sisco.model.Notificacion;

public interface NotificacionRepository extends JpaRepository<Notificacion, Long> {

    List<Notificacion> findTop30ByUsuario_CorreoOrderByFechaDesc(String correo);

    long countByUsuario_CorreoAndLeidaFalse(String correo);

    boolean existsByUsuario_IdUsuarioAndClave(Long idUsuario, String clave);

    @Modifying
    @Query("update Notificacion n set n.leida = true where n.usuario.correo = :correo and n.leida = false")
    int marcarTodasLeidas(@Param("correo") String correo);
}
