package com.brickmotors.ms_usuarios.config;

import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.method.HandlerMethod;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Arrays;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class CorsConfig implements WebMvcConfigurer {

    private final String[] origenes;

    public CorsConfig(@Value("${brick.cors.allowed-origins}") String origenes, SesionJwt sesiones) {
        this.sesiones = sesiones;
        this.origenes = Arrays.stream(origenes.split(","))
                .map(String::trim)
                .filter(o -> !o.isEmpty())
                .toArray(String[]::new);
    }

    private final SesionJwt sesiones;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new HandlerInterceptor() {
            @Override
            public boolean preHandle(HttpServletRequest request,
                    HttpServletResponse response, Object handler) {
                if (!(handler instanceof HandlerMethod metodo)) return true;
                response.setHeader("Cache-Control", "no-store");
                Acceso acceso = metodo.getMethodAnnotation(Acceso.class);
                if (acceso != null && acceso.value() == Acceso.Nivel.PUBLICO) return true;
                var titular = sesiones.autenticar(request);
                if (titular == null) {
                    response.setStatus(401);
                    return false;
                }
                if (acceso == null && !titular.esAdmin()) {
                    response.setStatus(403);
                    return false;
                }
                if (acceso != null && acceso.value() == Acceso.Nivel.PERSONAL
                        && !titular.esAdmin() && !"VENDEDOR".equals(titular.rol())) {
                    response.setStatus(403);
                    return false;
                }
                request.setAttribute("titular", titular);
                return true;
            }
        }).addPathPatterns("/api/v1/**");
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/api/**")
                .allowedOrigins(origenes)
                .allowCredentials(true)
                .allowedMethods("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
                .allowedHeaders("*")
                .maxAge(3600);
    }
}