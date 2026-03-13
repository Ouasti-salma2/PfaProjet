package com.example.pfa__springBoot.Service;

import com.example.pfa__springBoot.Entity.Abonnement;
import com.example.pfa__springBoot.Entity.Paiement;
import com.example.pfa__springBoot.Repository.AbonnementRepository;
import com.example.pfa__springBoot.Repository.PaiementRepository;
import com.stripe.exception.StripeException;
import com.stripe.model.PaymentIntent;
import com.stripe.param.PaymentIntentCreateParams;
import org.springframework.stereotype.Service;
import com.stripe.model.Customer;
import com.stripe.param.CustomerCreateParams;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Service
public class StripePaymentService {

    private final PaiementRepository paiementRepository;
    private final AbonnementRepository abonnementRepository;

    public StripePaymentService(PaiementRepository paiementRepository, AbonnementRepository abonnementRepository) {
        this.paiementRepository = paiementRepository;
        this.abonnementRepository = abonnementRepository;
    }



    // ✅ Ici on crée le PaymentIntent
    public PaymentIntent createAbonnement(Long userId, String email, String stripePriceId) throws StripeException {

        // 1️⃣ Créer le Customer Stripe
        String name = "user-" + userId; // tu peux adapter avec nom/prénom si tu envoies depuis le front
        CustomerCreateParams customerParams =
                CustomerCreateParams.builder()
                        .setName(name)
                        .setEmail(email)  // ✅ email obligatoire pour Stripe
                        .setDescription("Customer for user " + userId)
                        .build();

        Customer customer = Customer.create(customerParams);
        String stripeCustomerId = customer.getId();

        // 2️⃣ Créer l'abonnement dans la base
        Abonnement abonnement = new Abonnement();
        abonnement.setUserId(userId);
        abonnement.setEmail(email);
        abonnement.setDateDebut(LocalDate.now());
        abonnement.setDateFin(LocalDate.now().plusMonths(1));
        abonnement.setStatut("ACTIF");
        abonnement.setStripePriceId(stripePriceId);
        abonnement.setStripeCustomerId(stripeCustomerId);
        abonnementRepository.save(abonnement);

        // 3️⃣ Créer l'abonnement côté Stripe
        com.stripe.param.SubscriptionCreateParams subParams =
                com.stripe.param.SubscriptionCreateParams.builder()
                        .setCustomer(stripeCustomerId)
                        .addItem(
                                com.stripe.param.SubscriptionCreateParams.Item.builder()
                                        .setPrice(stripePriceId)
                                        .build()
                        )
                        .setPaymentBehavior(
                                com.stripe.param.SubscriptionCreateParams.PaymentBehavior.DEFAULT_INCOMPLETE
                        )
                        .addExpand("latest_invoice.payment_intent")
                        .build();

        com.stripe.model.Subscription stripeSub = com.stripe.model.Subscription.create(subParams);

        // 4️⃣ Sauvegarder l'ID Stripe dans l'abonnement
        abonnement.setStripeSubscriptionId(stripeSub.getId());
        abonnementRepository.save(abonnement);

        // 5️⃣ Récupérer le PaymentIntent
        PaymentIntent paymentIntent = stripeSub
                .getLatestInvoiceObject()
                .getPaymentIntentObject();

        // 6️⃣ Créer un paiement dans la DB
        Paiement paiement = new Paiement();
        paiement.setAbonnement(abonnement);
        paiement.setMontant(paymentIntent.getAmount() / 100.0);
        paiement.setDatePaiement(LocalDateTime.now());
        paiement.setStatut("pending");
        paiement.setStripePaymentIntentId(paymentIntent.getId());
        paiementRepository.save(paiement);

        return paymentIntent;
    }

    // ----------------------
// Paiement One-Shot
// ----------------------
    public PaymentIntent createOneShotPayment(Long userId, double montant) throws StripeException {
        // 1️⃣ Créer un paiement temporaire sans abonnement
        Paiement paiement = new Paiement();
        paiement.setUserId(userId);
        paiement.setMontant(montant);
        paiement.setDatePaiement(LocalDateTime.now());
        paiement.setStatut("pending");
        paiementRepository.save(paiement);

        // 2️⃣ Créer le PaymentIntent Stripe
        PaymentIntentCreateParams params = PaymentIntentCreateParams.builder()
                .setAmount((long) (montant * 100)) // montant en centimes
                .setCurrency("MAD")
                .setAutomaticPaymentMethods(
                        PaymentIntentCreateParams.AutomaticPaymentMethods.builder()
                                .setEnabled(true)
                                .build()
                )
                .build();

        PaymentIntent paymentIntent = PaymentIntent.create(params);

        // 3️⃣ Mettre à jour le paiement avec l'ID Stripe
        paiement.setStripePaymentIntentId(paymentIntent.getId());
        paiementRepository.save(paiement);

        return paymentIntent;
    }
}