package com.portail.config;

import com.portail.modele.PorteCommande;
import com.portail.modele.PorteSimulee;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Clock;

@Configuration
public class PortailConfig {
    @Bean
    public PorteCommande porteCommande() {
        return new PorteSimulee();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    // Horloge injectable : les classes qui dépendent de l'heure peuvent ainsi être testées avec une heure fixée
    @Bean
    public Clock horloge() {
        return Clock.systemUTC();
    }
}
