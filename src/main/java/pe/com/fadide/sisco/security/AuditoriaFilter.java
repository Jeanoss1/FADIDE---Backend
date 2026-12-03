package pe.com.fadide.sisco.security;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.ContentCachingRequestWrapper;
import org.springframework.web.util.ContentCachingResponseWrapper;
import pe.com.fadide.sisco.model.Auditoria;
import pe.com.fadide.sisco.service.AuditoriaService;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * Auditoría transversal (patrón Chain of Responsibility, igual que la cadena de Spring Security):
 * se ejecuta después de los filtros de seguridad, deja pasar la petición y, al terminar, registra
 * quién, qué y cuándo para toda operación que modifica datos (POST, PUT, PATCH, DELETE), los
 * inicios de sesión (correctos y fallidos) y los accesos denegados (403).
 * Las contraseñas y los tokens se eliminan del detalle antes de guardarlo.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AuditoriaFilter extends OncePerRequestFilter {

    private static final Set<String> METODOS = Set.of("POST", "PUT", "PATCH", "DELETE");
    private static final Set<String> CLAVES_SENSIBLES = Set.of("password", "contrasena", "token", "credential", "idtoken");
    private static final Pattern ID_EN_RUTA = Pattern.compile("/(\\d+)(?:/|$)");
    private static final int MAX_DETALLE = 1000;
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private static final Map<String, String> ENTIDADES = Map.ofEntries(
            Map.entry("usuarios", "Usuario"), Map.entry("roles", "Rol"), Map.entry("clientes", "Cliente"),
            Map.entry("contratistas", "Contratista"), Map.entry("proyectos", "Obra"), Map.entry("licencias", "Licencia"),
            Map.entry("contratos", "Contrato"), Map.entry("pagos", "Pago"), Map.entry("penalidades", "Penalidad"),
            Map.entry("supervisiones", "Supervisión"), Map.entry("observaciones", "Observación"),
            Map.entry("evidencias", "Evidencia"), Map.entry("notificaciones", "Notificación"), Map.entry("auth", "Sesión"));

    private final AuditoriaService auditoriaService;

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String ruta = ruta(request);
        // Marcar notificaciones como leídas no modifica datos críticos: no se audita
        return !METODOS.contains(request.getMethod()) || !ruta.startsWith("/api/") || ruta.startsWith("/api/notificaciones");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        boolean multipart = request.getContentType() != null && request.getContentType().startsWith("multipart/");
        HttpServletRequest req = multipart ? request : new ContentCachingRequestWrapper(request, 64 * 1024);
        ContentCachingResponseWrapper res = new ContentCachingResponseWrapper(response);
        try {
            chain.doFilter(req, res);
        } finally {
            try {
                registrar(req, res, multipart);
            } catch (RuntimeException e) {
                log.warn("No se pudo registrar la auditoría de {} {}: {}", request.getMethod(), ruta(request), e.getMessage());
            }
            res.copyBodyToResponse();
        }
    }

    private void registrar(HttpServletRequest req, ContentCachingResponseWrapper res, boolean multipart) {
        String ruta = ruta(req);
        String metodo = req.getMethod();
        int estado = res.getStatus();
        JsonNode cuerpo = multipart ? null : leer(((ContentCachingRequestWrapper) req).getContentAsByteArray());

        String accion;
        String usuario = usuarioAutenticado();
        if (ruta.startsWith("/api/auth/")) {
            String operacion = ruta.substring("/api/auth/".length());
            if (operacion.equals("logout")) {
                accion = "CIERRE_SESION";
            } else {
                boolean ok = estado < 400;
                accion = switch (operacion) {
                    case "register" -> ok ? "REGISTRO" : "REGISTRO_FALLIDO";
                    case "google" -> ok ? "INICIO_SESION_GOOGLE" : "INICIO_SESION_FALLIDO";
                    default -> ok ? "INICIO_SESION" : "INICIO_SESION_FALLIDO";
                };
                if (usuario == null && cuerpo != null && cuerpo.hasNonNull("correo")) {
                    usuario = cuerpo.get("correo").asString();
                }
                if (usuario == null && ok) {
                    JsonNode respuesta = leer(res.getContentAsByteArray());
                    if (respuesta != null && respuesta.hasNonNull("correo")) {
                        usuario = respuesta.get("correo").asString();
                    }
                }
            }
        } else if (estado == 403) {
            accion = "ACCESO_DENEGADO";
        } else if (estado >= 400) {
            return; // operación rechazada por validación o regla de negocio: no modificó datos
        } else {
            accion = switch (metodo) {
                case "POST" -> "CREAR";
                case "DELETE" -> "ELIMINAR";
                default -> ruta.endsWith("/estado") ? "CAMBIAR_ESTADO" : "ACTUALIZAR";
            };
        }

        Long idRegistro = idEnRuta(ruta);
        if (idRegistro == null && estado < 400) {
            idRegistro = primerId(leer(res.getContentAsByteArray()));
        }
        String detalle = multipart ? archivoSubido(req) : limpiar(cuerpo);

        auditoriaService.registrar(Auditoria.builder()
                .fecha(LocalDateTime.now())
                .usuario(usuario != null ? usuario : "anónimo")
                .accion(accion)
                .entidad(entidad(ruta))
                .idRegistro(idRegistro)
                .metodo(metodo)
                .ruta(recortar(ruta, 255))
                .estadoHttp(estado)
                .ip(ip(req))
                .detalle(detalle)
                .build());
    }

    // ---------- utilitarios ----------

    private static String ruta(HttpServletRequest req) {
        return req.getRequestURI().substring(req.getContextPath().length());
    }

    private static String usuarioAutenticado() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.isAuthenticated() && !(auth instanceof AnonymousAuthenticationToken) ? auth.getName() : null;
    }

    // "/api/penalidades/5/evidencias" -> "Evidencia de Penalidad"; "/api/contratos/3" -> "Contrato"
    private static String entidad(String ruta) {
        String[] partes = ruta.substring("/api/".length()).split("/");
        String principal = ENTIDADES.getOrDefault(partes[0], partes[0]);
        for (int i = 1; i < partes.length; i++) {
            if (ENTIDADES.containsKey(partes[i]) && !partes[i].equals(partes[0])) {
                return ENTIDADES.get(partes[i]) + " de " + principal;
            }
        }
        return principal;
    }

    private static Long idEnRuta(String ruta) {
        Matcher m = ID_EN_RUTA.matcher(ruta);
        Long ultimo = null;
        while (m.find()) {
            ultimo = Long.valueOf(m.group(1));
        }
        return ultimo;
    }

    private static JsonNode leer(byte[] contenido) {
        if (contenido == null || contenido.length == 0) {
            return null;
        }
        try {
            return JSON.readTree(new String(contenido, StandardCharsets.UTF_8));
        } catch (RuntimeException e) {
            return null; // cuerpo que no es JSON
        }
    }

    // Primer campo "idXxx" numérico de la respuesta (id del registro creado)
    private static Long primerId(JsonNode respuesta) {
        if (respuesta == null || !respuesta.isObject()) {
            return null;
        }
        for (Map.Entry<String, JsonNode> campo : respuesta.properties()) {
            if (campo.getKey().startsWith("id") && campo.getValue().isIntegralNumber()) {
                return campo.getValue().asLong();
            }
        }
        return null;
    }

    private static String limpiar(JsonNode cuerpo) {
        if (cuerpo == null) {
            return null;
        }
        if (cuerpo.isObject()) {
            ObjectNode copia = ((ObjectNode) cuerpo).deepCopy();
            copia.propertyNames().stream().toList().stream()
                    .filter(k -> CLAVES_SENSIBLES.stream().anyMatch(s -> k.toLowerCase().contains(s)))
                    .forEach(copia::remove);
            return recortar(copia.toString(), MAX_DETALLE);
        }
        return recortar(cuerpo.toString(), MAX_DETALLE);
    }

    private static String archivoSubido(HttpServletRequest req) {
        try {
            return req.getParts().stream()
                    .filter(p -> p.getSubmittedFileName() != null)
                    .map(p -> "archivo: " + p.getSubmittedFileName() + " (" + p.getSize() + " bytes)")
                    .findFirst().orElse("multipart");
        } catch (Exception e) {
            return "multipart";
        }
    }

    private static String ip(HttpServletRequest req) {
        String reenviada = req.getHeader("X-Forwarded-For");
        return recortar(reenviada != null && !reenviada.isBlank() ? reenviada.split(",")[0].trim() : req.getRemoteAddr(), 60);
    }

    private static String recortar(String texto, int max) {
        return texto == null || texto.length() <= max ? texto : texto.substring(0, max - 1) + "…";
    }
}
