package pe.com.fadide.sisco.security;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.Arrays;
import java.util.List;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final CustomUserDetailsService userDetailsService;
    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final JwtAuthenticationEntryPoint jwtAuthenticationEntryPoint;
    private final JwtAccessDeniedHandler jwtAccessDeniedHandler;

    @Value("${sisco.cors.allowed-origins}")
    private String allowedOrigins;

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public DaoAuthenticationProvider authenticationProvider() {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider(userDetailsService);
        provider.setPasswordEncoder(passwordEncoder());
        return provider;
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }

    // Permite que el frontend Angular (otro origen) consuma la API
    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        // Patrones: permite orígenes exactos (http://192.168.56.30) o con comodín (https://sisco-*.onrender.com)
        config.setAllowedOriginPatterns(Arrays.stream(allowedOrigins.split(",")).map(String::trim).toList());
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("Authorization", "Content-Type"));
        // Necesario para que el navegador envíe y reciba la cookie HttpOnly (withCredentials)
        config.setAllowCredentials(true);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .cors(Customizer.withDefaults())
                // API stateless: sin sesión de servidor; la cookie es SameSite=Lax
                .csrf(csrf -> csrf.disable())
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        // Comprobante de sesión: requiere token válido (cualquier rol)
                        .requestMatchers("/api/auth/me").authenticated()
                        .requestMatchers("/api/auth/**").permitAll()
                        .requestMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**").permitAll()
                        // Errores no controlados: deja ver el código real (400/404/500) en vez de un 403 engañoso
                        .requestMatchers("/error").permitAll()
                        // ---------- Matriz de permisos por rol (actores del sistema) ----------
                        // Administración de usuarios y roles: solo ADMIN
                        .requestMatchers("/api/usuarios/**", "/api/roles/**", "/api/auditoria/**").hasRole("ADMIN")
                        // Gestión contractual y financiera: ADMIN y GESTOR (el supervisor no accede)
                        .requestMatchers("/api/licencias/**", "/api/pagos/**", "/api/penalidades/**").hasAnyRole("ADMIN", "GESTOR")
                        // Contratos: el supervisor solo los lee para elegir el contrato de una supervisión
                        .requestMatchers(HttpMethod.GET, "/api/contratos/**").hasAnyRole("ADMIN", "GESTOR", "SUPERVISOR")
                        .requestMatchers("/api/contratos/**").hasAnyRole("ADMIN", "GESTOR")
                        // Trabajo de campo: ADMIN y SUPERVISOR. El gestor solo consulta el avance de un
                        // contrato (detalle del contrato) para dar conformidad a los pagos.
                        .requestMatchers(HttpMethod.GET, "/api/supervisiones/contrato/**").hasAnyRole("ADMIN", "GESTOR", "SUPERVISOR")
                        .requestMatchers("/api/supervisiones/**", "/api/observaciones/**", "/api/evidencias/**").hasAnyRole("ADMIN", "SUPERVISOR")
                        // El cliente autoregistrado solo accede a su portal
                        .requestMatchers("/api/portal/**").hasRole("CLIENTE")
                        // Resto (clientes, contratistas, obras, dashboard, reportes): personal interno.
                        // La escritura de clientes/contratistas/obras se limita con @PreAuthorize y los
                        // tipos de reporte se filtran por rol en ReporteController.
                        .anyRequest().hasAnyRole("ADMIN", "GESTOR", "SUPERVISOR"))
                // 401 = sin token o token inválido; 403 = token válido pero rol sin permiso
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint(jwtAuthenticationEntryPoint)
                        .accessDeniedHandler(jwtAccessDeniedHandler))
                .authenticationProvider(authenticationProvider())
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }
}
