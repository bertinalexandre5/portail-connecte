package com.portail.config;

import com.portail.modele.PorteCommande;
import com.portail.modele.PorteSimulee;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class PortailConfig {
    @Bean
    public PorteCommande porteCommande() {
        return new PorteSimulee();
    }
}
