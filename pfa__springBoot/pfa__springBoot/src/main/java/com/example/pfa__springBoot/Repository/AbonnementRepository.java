package com.example.pfa__springBoot.Repository;

import com.example.pfa__springBoot.Entity.Abonnement;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository  // ✅ annotation manquante !
public interface AbonnementRepository extends JpaRepository<Abonnement, Long> {

    List<Abonnement> findByUserId(Long userId);
    // ✅ findByStripeSubscriptionId supprimé car champ absent dans l'entité
}