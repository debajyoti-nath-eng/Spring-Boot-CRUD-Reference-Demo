package com.example.crudreference.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.web.servlet.config.annotation.ContentNegotiationConfigurer;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * <b>Spring MVC feature: content negotiation</b>, configured through {@link WebMvcConfigurer}.
 *
 * <p>The response format is chosen from the request's {@code Accept} header: {@code application/json}
 * (the default when the header is missing or {@code *}{@code /*}) or {@code application/xml} (enabled by
 * the {@code jackson-dataformat-xml} dependency). Errors follow the same rule:
 * {@code application/problem+json} or {@code application/problem+xml}. An unsupported {@code Accept},
 * e.g. {@code text/csv}, gets HTTP 406 Not Acceptable.</p>
 *
 * <p>Choosing the format with a {@code ?format=} query parameter is possible ({@code favorParameter(true)})
 * but is left off: the {@code Accept} header is the standard HTTP mechanism.</p>
 */
@Configuration(proxyBeanMethods = false)
public class WebConfig implements WebMvcConfigurer {

    @Override
    public void configureContentNegotiation(ContentNegotiationConfigurer configurer) {
        configurer
                .favorParameter(false)
                .ignoreAcceptHeader(false)
                .defaultContentType(MediaType.APPLICATION_JSON)
                .mediaType("json", MediaType.APPLICATION_JSON)
                .mediaType("xml", MediaType.APPLICATION_XML);
    }
}
