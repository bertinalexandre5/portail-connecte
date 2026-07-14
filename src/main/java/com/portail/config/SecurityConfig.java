package com.portail.config;

import com.portail.securite.JwtFiltre;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
public class SecurityConfig {

    private final JwtFiltre jwtFiltre;

    public SecurityConfig(JwtFiltre jwtFiltre) {
        this.jwtFiltre = jwtFiltre;
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session ->
                        session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/", "/index.html").permitAll()
                        .requestMatchers("/auth/**").permitAll()

                        // L'historique : réservé aux ADMIN
                        .requestMatchers("/portail/historique").hasRole("ADMIN")
                        // Le reste du portail (ouvrir, fermer, état) : tout utilisateur connecté
                        .requestMatchers("/portail/**").authenticated()
                        // Gestion des comptes : réservée aux ADMIN
                        .requestMatchers("/admin/**").hasRole("ADMIN")
                        .anyRequest().authenticated()
                )
                // On insère notre filtre AVANT le filtre d'authentification standard
                .addFilterBefore(jwtFiltre, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }
}