package com.brickmotors.ms_usuarios.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import org.springdoc.core.customizers.OperationCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class SwaggerConfig {

    @Bean
    public OperationCustomizer permisos() {
        return (operacion, metodo) -> {
            var acceso = metodo.getMethodAnnotation(Acceso.class);
            if (metodo.getBeanType().getPackageName().startsWith("com.brickmotors") &&
                    (acceso == null || acceso.value() != Acceso.Nivel.PUBLICO) &&
                    !metodo.getBeanType().getSimpleName().equals("SaludController")) {
                operacion.addSecurityItem(new SecurityRequirement().addList("jwt"));
            }
            return operacion;
        };
    }

    @Bean
    public OpenAPI customOpenAPI() {
        return new OpenAPI()
                .components(new Components().addSecuritySchemes("jwt", new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")))
                .info(new Info()
                        .title("Brick Motors API")
                        .version("1.0")
                        .description("Backend de la tienda Brick Motors: usuarios, catálogo de sets LEGO, pedidos y contacto."));
    }
}