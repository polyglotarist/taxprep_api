package com.taxprep.api.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.resource.PathResourceResolver;

import java.io.IOException;

/**
 * Serves the Angular app that the Docker build copies into classpath:/static.
 * A real file (main-*.js, favicon.ico) is returned as is; any other path, such as /engagements/5 after a page
 * refresh, gets index.html so Angular's router can show it. /api and /actuator are never answered with the app.
 * When the app runs without the front end (from IntelliJ), there is no index.html and nothing changes.
 */
@Configuration
public class SpaConfig implements WebMvcConfigurer {

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/**")
            .addResourceLocations("classpath:/static/")
            .resourceChain(true)
            .addResolver(new PathResourceResolver() {
                @Override
                protected Resource getResource(String path, Resource location) throws IOException {
                    if (path.startsWith("api/") || path.startsWith("actuator/")) {
                        return null;
                    }
                    Resource file = path.isEmpty() ? null : location.createRelative(path);
                    if (file != null && file.exists() && file.isReadable() && !file.getFile().isDirectory()) {
                        return file;
                    }
                    if (path.contains(".")) {
                        return null;   // a missing file stays a 404 instead of becoming the app
                    }
                    Resource index = new ClassPathResource("/static/index.html");
                    return index.exists() ? index : null;
                }
            });
    }
}
