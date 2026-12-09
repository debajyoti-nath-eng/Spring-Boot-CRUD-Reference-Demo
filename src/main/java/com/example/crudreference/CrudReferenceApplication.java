package com.example.crudreference;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Entry point of the application.
 *
 * <p><b>Spring feature: {@code @SpringBootApplication}.</b> This single annotation combines
 * {@code @Configuration}, {@code @EnableAutoConfiguration} and {@code @ComponentScan}. Component scanning
 * starts in this package, which is why every other class lives in a sub-package of
 * {@code com.example.crudreference}.</p>
 *
 * <p>Note that {@code @EnableJpaAuditing} is deliberately <em>not</em> placed here but in
 * {@link com.example.crudreference.config.JpaConfig}: annotations on the main class are also applied to
 * test slices such as {@code @WebMvcTest}, which have no JPA infrastructure and would fail to start.</p>
 */
@SpringBootApplication
public class CrudReferenceApplication {

    /**
     * Starts the embedded Tomcat server and the Spring application context.
     *
     * @param args command-line arguments, e.g. {@code --spring.profiles.active=postgres}
     */
    public static void main(String[] args) {
        SpringApplication.run(CrudReferenceApplication.class, args);
    }
}
