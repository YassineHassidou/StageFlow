package com.stageflow.config;

import com.stageflow.service.ConventionStorageService;
import jakarta.servlet.MultipartConfigElement;
import org.springframework.boot.web.servlet.ServletRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.DispatcherServlet;

@Configuration
public class ConventionMultipartConfig {
    // Les limites Servlet s’appliquent avant le contrôleur, même sans Content-Length.
    // Le dispatcher principal conserve les limites 5/6 Mio des CV.
    @Bean
    ServletRegistrationBean<DispatcherServlet> depotConvention(WebApplicationContext contexte) {
        DispatcherServlet dispatcher = new DispatcherServlet(contexte);
        dispatcher.setPublishContext(false);
        var inscription = new ServletRegistrationBean<>(dispatcher, "/api/admin/convention-document");
        inscription.setName("depotConvention");
        inscription.setMultipartConfig(new MultipartConfigElement("",
                ConventionStorageService.MAX_PDF, 11L * 1024 * 1024, 0));
        return inscription;
    }
}
