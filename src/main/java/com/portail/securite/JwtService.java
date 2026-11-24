package com.portail.securite;

import com.portail.modele.Utilisateur;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.Optional;

@Service
public class JwtService {

    private final SecretKey cleSignature;

    // Durée de validité d'un jeton : 7 jours (un jeton volé reste utilisable jusqu'à son expiration,
    // sauf si le mot de passe du compte change : voir la version du jeton)
    private static final long DUREE_VALIDITE_MS = 7L * 24 * 60 * 60 * 1000;

    private static final String CLE_VERSION = "ver";

    public JwtService(@Value("${jwt.secret}") String secret) {
        this.cleSignature = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    // Le jeton ne contient que l'email et la version du compte : le rôle et l'état sont relus en base à chaque
    // requête, ce qui rend effectifs tout de suite une désactivation ou un changement de rôle.
    public String genererToken(Utilisateur utilisateur) {
        Date maintenant = new Date();
        Date expiration = new Date(maintenant.getTime() + DUREE_VALIDITE_MS);

        return Jwts.builder()
                .subject(utilisateur.getEmail())
                .claim(CLE_VERSION, utilisateur.getVersionJeton())
                .issuedAt(maintenant)
                .expiration(expiration)
                .signWith(cleSignature)
                .compact();
    }

    // Lit un jeton, vérifie sa signature et sa date d'expiration. Vide si le jeton est invalide ou expiré.
    public Optional<Claims> lire(String token) {
        try {
            return Optional.of(Jwts.parser()
                    .verifyWith(cleSignature)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload());
        } catch (Exception e) {
            return Optional.empty();
        }
    }

    // Les jetons émis avant l'introduction de la version n'en ont pas : on les compte comme version 0
    public int extraireVersion(Claims claims) {
        Integer version = claims.get(CLE_VERSION, Integer.class);
        return version == null ? 0 : version;
    }
}
