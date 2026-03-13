package com.example.pfa__springBoot.Repository;

import com.example.pfa__springBoot.Entity.Paiement;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface PaiementRepository extends JpaRepository<Paiement, Long> {

    // récupérer les paiements d'un utilisateur
    @Query("SELECT p FROM Paiement p WHERE p.abonnement.userId = :userId ORDER BY p.datePaiement DESC")
    List<Paiement> findByUserId(@Param("userId") Long userId);
    // ✅ Méthode pour retrouver un paiement par stripePaymentIntentId
    Optional<Paiement> findByStripePaymentIntentId(String stripePaymentIntentId);
}