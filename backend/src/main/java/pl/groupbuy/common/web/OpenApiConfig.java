package pl.groupbuy.common.web;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * OpenAPI metadata. The specification is served at {@code /api/docs}, Swagger UI at
 * {@code /api/docs/ui} (see application.yml).
 */
@Configuration(proxyBeanMethods = false)
public class OpenApiConfig {

    @Bean
    public OpenAPI groupbuyOpenApi() {
        return new OpenAPI().info(new Info()
                .title("groupbuy API")
                .version("v1")
                .description("Platforma lokalnych zakupów grupowych z wyszukiwaniem kampanii w promieniu."));
    }
}
