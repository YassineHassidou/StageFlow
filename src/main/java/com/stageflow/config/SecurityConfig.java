package com.stageflow.config;

import tools.jackson.databind.ObjectMapper;
import com.stageflow.exception.ApiError;
import com.stageflow.security.JwtAuthenticationFilter;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

@Configuration
@RequiredArgsConstructor
public class SecurityConfig {
    private final JwtAuthenticationFilter jwtAuthenticationFilter;

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, ObjectMapper objectMapper) throws Exception {
        http.csrf(csrf -> csrf.disable())
                .cors(cors -> { })
                .headers(headers -> headers.frameOptions(frame -> frame.sameOrigin()))
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint((request, response, exception) -> {
                            response.setStatus(HttpStatus.UNAUTHORIZED.value());
                            response.setContentType("application/json;charset=UTF-8");
                            objectMapper.writeValue(response.getWriter(), new ApiError(401, "Non authentifié",
                                    "Une authentification est requise.", Map.of()));
                        })
                        .accessDeniedHandler((request, response, exception) -> {
                            response.setStatus(HttpStatus.FORBIDDEN.value());
                            response.setContentType("application/json;charset=UTF-8");
                            objectMapper.writeValue(response.getWriter(), new ApiError(403, "Accès interdit",
                                    "Vous n\u2019avez pas les droits n\u00e9cessaires.", Map.of()));
                        }))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(
                                "/api/auth/register/etudiant",
                                "/api/auth/register/entreprise",
                                "/api/auth/login").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/offres").hasRole("ENTREPRISE")
                        .requestMatchers(HttpMethod.PUT, "/api/offres/**").hasRole("ENTREPRISE")
                        .requestMatchers(HttpMethod.DELETE, "/api/offres/**").hasRole("ENTREPRISE")
                        .requestMatchers(HttpMethod.GET, "/api/entreprise/offres").hasRole("ENTREPRISE")
                        .requestMatchers(HttpMethod.PATCH, "/api/entreprise/offres/*/cloturer").hasRole("ENTREPRISE")
                        .requestMatchers(HttpMethod.POST, "/api/offres/*/candidatures").hasRole("ETUDIANT")
                        .requestMatchers(HttpMethod.GET, "/api/etudiant/candidatures").hasRole("ETUDIANT")
                        .requestMatchers(HttpMethod.GET, "/api/entreprise/candidatures").hasRole("ENTREPRISE")
                        .requestMatchers(HttpMethod.POST, "/api/entreprise/candidatures/*/terminer").hasRole("ENTREPRISE")
                        .requestMatchers(HttpMethod.PUT, "/api/candidatures/*/accepter",
                                "/api/candidatures/*/refuser").hasRole("ENTREPRISE")
                        .requestMatchers(HttpMethod.GET, "/api/candidatures/*/convention")
                                .hasAnyRole("ETUDIANT", "ENTREPRISE")
                        .requestMatchers(HttpMethod.GET, "/api/candidatures/*/cv")
                                .hasAnyRole("ETUDIANT", "ENTREPRISE", "ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/etudiant/profil").hasRole("ETUDIANT")
                        .requestMatchers(HttpMethod.PUT, "/api/etudiant/profil").hasRole("ETUDIANT")
                        .requestMatchers("/api/etudiant/profil/cv").hasRole("ETUDIANT")
                        .requestMatchers("/api/admin/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/offres", "/api/offres/**")
                                .hasAnyRole("ETUDIANT", "ENTREPRISE", "ADMIN")
                        .anyRequest().authenticated())
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    AuthenticationManager authenticationManager(AuthenticationConfiguration configuration) throws Exception {
        return configuration.getAuthenticationManager();
    }

    @Bean
    CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOrigins(List.of(
                "http://localhost:5173",
                "http://localhost:5175",
                "http://127.0.0.1:5175"));
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(List.of("Authorization", "Content-Type"));
        configuration.setExposedHeaders(List.of("Content-Disposition"));
        configuration.setAllowCredentials(true);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }
}
