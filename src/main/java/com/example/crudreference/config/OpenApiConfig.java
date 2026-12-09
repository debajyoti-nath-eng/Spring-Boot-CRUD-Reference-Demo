package com.example.crudreference.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * <b>springdoc-openapi</b>: generates an OpenAPI 3 document from the controllers at runtime.
 *
 * <ul>
 *   <li>JSON document: {@code /v3/api-docs}</li>
 *   <li>Interactive Swagger UI: {@code /swagger-ui.html}</li>
 * </ul>
 * <p>This bean only adds the title, description and license; endpoints, parameters and schemas are read
 * from Spring MVC annotations and the {@code @Operation}/{@code @Schema} annotations.</p>
 */
@Configuration(proxyBeanMethods = false)
public class OpenApiConfig {

    /**
     * @return API metadata shown at the top of Swagger UI
     */
    @Bean
    public OpenAPI crudReferenceOpenApi() {
        return new OpenAPI().info(new Info()
                .title("Spring Boot CRUD Reference API")
                .version("v1")
                .description("""
                        Reference CRUD API for categories and products. Shows paging, sorting, filtering, \
                        PUT vs PATCH, ETag / If-Match optimistic locking, RFC 9457 problem details and \
                        JSON/XML content negotiation.""")
                .license(new License().name("Apache-2.0").url("https://www.apache.org/licenses/LICENSE-2.0")));
    }
}
