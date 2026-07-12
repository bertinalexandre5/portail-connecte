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

@Service
public class JwtService {

    private final SecretKey cleSignature;

    // Durée de validité d'un jeton : 30 jours
    private static final long DUREE_VALIDITE_MS = 30L * 24 * 60 * 60 * 1000;

    public JwtService(@Value("${jwt.secret}") String secret) {
        this.cleSignature = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    public String genererToken(Utilisateur utilisateur) {
        Date maintenant = new Date();
        Date expiration = new Date(maintenant.getTime() + DUREE_VALIDITE_MS);

        return Jwts.builder()
                .subject(utilisateur.getEmail())
                .claim("role", utilisateur.getRole().name())
                .claim("pseudo", utilisateur.getPseudo())
                .issuedAt(maintenant)
                .expiration(expiration)
                .signWith(cleSignature)
                .compact();

    }
    // Lit un jeton, vérifie sa signature, et renvoie son contenu.
    // Si le jeton est invalide ou expiré, la lecture échoue (exception).
    public Claims lireClaims(String token) {
        return Jwts.parser()
                .verifyWith(cleSignature)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    // Récupère l'email (le "subject") contenu dans le jeton.
    public String extraireEmail(String token) {
        return lireClaims(token).getSubject();
    }

    // Vérifie qu'un jeton est authentique et non expiré.
    public boolean tokenValide(String token) {
        try {
            lireClaims(token);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

}