package com.portail.config;

import com.portail.securite.JwtFiltre;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;

@Configuration
public class SecurityConfig {

    // Tout vient de ce site, sauf la feuille de style et les polices de Google Fonts. Aucun script ni style écrit
    // dans la page elle-même (« inline ») n'est autorisé : ils sont dans app.js et style.css.
    private static final String POLITIQUE_DE_CONTENU = "default-src 'self'; "
            + "script-src 'self'; "
            + "style-src 'self' https://fonts.googleapis.com; "
            + "font-src https://fonts.gstatic.com; "
            + "img-src 'self' data:; "
            + "connect-src 'self'; "
            + "object-src 'none'; "
            + "base-uri 'self'; "
            + "form-action 'self'; "
            + "frame-ancestors 'none'";

    private final JwtFiltre jwtFiltre;

    public SecurityConfig(JwtFiltre jwtFiltre) {
        this.jwtFiltre = jwtFiltre;
    }

    // L'authentification passe par notre filtre JWT. Ce gestionnaire vide empêche Spring Boot de créer un
    // utilisateur "user" dont le mot de passe généré serait affiché dans les logs.
    @Bean
    public UserDetailsService userDetailsService() {
        return new InMemoryUserDetailsManager();
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session ->
                        session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                // En-têtes qui limitent ce que le navigateur accepte de charger et d'exécuter : même si du code
                // malveillant s'infiltrait dans une page, il ne pourrait pas appeler un autre site ni s'exécuter
                .headers(headers -> headers
                        .contentSecurityPolicy(csp -> csp.policyDirectives(POLITIQUE_DE_CONTENU))
                        .referrerPolicy(referrer -> referrer
                                .policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.NO_REFERRER)))
                .authorizeHttpRequests(auth -> auth
                        // La page et ses fichiers : publics (la connexion se fait sur la page elle-même)
                        .requestMatchers("/", "/index.html", "/style.css", "/app.js").permitAll()
                        .requestMatchers("/auth/**").permitAll()

                        // L'historique : réservé aux ADMIN
                        .requestMatchers("/portail/historique").hasRole("ADMIN")
                        // Le reste du portail (ouvrir, fermer, état) : tout utilisateur normal. Un utilisateur qui doit
                        // encore changer son mot de passe provisoire n'a aucun de ces rôles : il est refusé ici.
                        .requestMatchers("/portail/**").hasAnyRole("USER", "ADMIN")
                        // Gestion des comptes : réservée aux ADMIN
                        .requestMatchers("/admin/**").hasRole("ADMIN")
                        // Espace personnel (profil, changement de mot de passe) : tout utilisateur connecté
                        .requestMatchers("/compte/**").authenticated()
                        .anyRequest().authenticated()
                )
                // On insère notre filtre AVANT le filtre d'authentification standard
                .addFilterBefore(jwtFiltre, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }
}