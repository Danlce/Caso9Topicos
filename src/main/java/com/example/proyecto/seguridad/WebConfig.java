package com.example.proyecto.seguridad;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    /** Rutas que se pueden usar sin iniciar sesión. */
    public static final String[] RUTAS_PUBLICAS = {
            "/", "/login", "/logout", "/error",
            "/verificar", "/verificar/**", "/api/publico/**",
            "/css/**", "/js/**", "/img/**", "/favicon.ico"
    };

    private final AccesoInterceptor accesoInterceptor;

    public WebConfig(AccesoInterceptor accesoInterceptor) {
        this.accesoInterceptor = accesoInterceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(accesoInterceptor)
                .addPathPatterns("/**")
                .excludePathPatterns(RUTAS_PUBLICAS);
    }
}
