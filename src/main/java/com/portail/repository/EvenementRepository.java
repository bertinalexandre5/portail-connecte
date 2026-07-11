package com.portail.repository;

import com.portail.modele.EvenementPortail;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EvenementRepository extends JpaRepository<EvenementPortail, Long> {
}