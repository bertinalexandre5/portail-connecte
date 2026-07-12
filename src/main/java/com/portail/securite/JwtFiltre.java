package com.portail.securite;

import com.portail.modele.Utilisateur;
import com.portail.repository.UtilisateurRepository;
import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;
import java.util.Optional;

@org.springframework.stereotype.Component
public class JwtFiltre extends OncePerRequestFilter {

    private final JwtService jwtService;
    private final UtilisateurRepository utilisateurRepository;

    public JwtFiltre(JwtService jwtService, UtilisateurRepository utilisateurRepository) {
        this.jwtService = jwtService;
        this.utilisateurRepository = utilisateurRepository;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {

        String enteteAuth = request.getHeader("Authorization");

        // Pas de jeton présenté : on laisse passer, le videur bloquera si la route est protégée
        if (enteteAuth == null || !enteteAuth.startsWith("Bearer ")) {
            filterChain.doFilter(request, response);
            return;
        }

        // Le jeton vient après le mot "Bearer "
        String token = enteteAuth.substring(7);

        if (jwtService.tokenValide(token)) {
            String email = jwtService.extraireEmail(token);
            Optional<Utilisateur> resultat = utilisateurRepository.findByEmail(email);

            if (resultat.isPresent() && resultat.get().isActif()) {
                Utilisateur utilisateur = resultat.get();

                // On construit le rôle au format attendu par Spring Security
                var autorites = List.of(
                        new SimpleGrantedAuthority("ROLE_" + utilisateur.getRole().name())
                );

                // On déclare à Spring : "cette requête vient de cet utilisateur authentifié"
                var authentification = new UsernamePasswordAuthenticationToken(
                        utilisateur.getEmail(), null, autorites
                );
                SecurityContextHolder.getContext().setAuthentication(authentification);
            }
        }

        filterChain.doFilter(request, response);
    }
}