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
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Clock;
import java.util.List;
import java.util.Optional;

@Component
public class JwtFiltre extends OncePerRequestFilter {

    // Autorité d'un utilisateur qui doit d'abord remplacer son mot de passe provisoire : aucune route protégée
    // par un rôle ne l'accepte, seules les routes « connecté » (changer son mot de passe) lui restent ouvertes.
    static final String AUTORITE_MOT_DE_PASSE_A_CHANGER = "ROLE_MOT_DE_PASSE_A_CHANGER";

    private final JwtService jwtService;
    private final UtilisateurRepository utilisateurRepository;
    private final Clock horloge;

    public JwtFiltre(JwtService jwtService, UtilisateurRepository utilisateurRepository, Clock horloge) {
        this.jwtService = jwtService;
        this.utilisateurRepository = utilisateurRepository;
        this.horloge = horloge;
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

        Optional<Claims> claims = jwtService.lire(token);
        if (claims.isPresent()) {
            Optional<Utilisateur> resultat = utilisateurRepository.findByEmail(claims.get().getSubject());

            if (resultat.isPresent() && estAccepte(resultat.get(), claims.get())) {
                Utilisateur utilisateur = resultat.get();

                // On construit le rôle au format attendu par Spring Security
                String autorite = utilisateur.isDoitChangerMotDePasse()
                        ? AUTORITE_MOT_DE_PASSE_A_CHANGER
                        : "ROLE_" + utilisateur.getRole().name();

                // On déclare à Spring : "cette requête vient de cet utilisateur authentifié"
                var authentification = new UsernamePasswordAuthenticationToken(
                        utilisateur.getEmail(), null, List.of(new SimpleGrantedAuthority(autorite))
                );
                SecurityContextHolder.getContext().setAuthentication(authentification);
            }
        }

        filterChain.doFilter(request, response);
    }

    // Le jeton n'est accepté que si le compte est utilisable (actif, non expiré) et si le jeton n'a pas été
    // invalidé depuis (changement ou réinitialisation du mot de passe)
    private boolean estAccepte(Utilisateur utilisateur, Claims claims) {
        return utilisateur.estUtilisable(horloge.instant())
                && jwtService.extraireVersion(claims) == utilisateur.getVersionJeton();
    }
}
