package com.example.pfa__springBoot.Controller;

import com.example.pfa__springBoot.DTO.PaymentRequest;
import com.example.pfa__springBoot.Entity.Abonnement;
import com.example.pfa__springBoot.Repository.AbonnementRepository;
import com.example.pfa__springBoot.Service.StripePaymentService;
import com.stripe.exception.StripeException;
import com.stripe.model.PaymentIntent;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import com.stripe.model.Customer;
import com.stripe.param.CustomerCreateParams;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/paiement")

public class StripeController {

    private final StripePaymentService stripePaymentService;
    private final AbonnementRepository abonnementRepository;

    public StripeController(StripePaymentService stripePaymentService, AbonnementRepository abonnementRepository) {
        this.stripePaymentService = stripePaymentService;
        this.abonnementRepository = abonnementRepository;

    }

    @PostMapping("/one-shot")
    public ResponseEntity<Map<String, String>> createOneShotPayment(
            @RequestBody PaymentRequest request) throws StripeException {

        PaymentIntent paymentIntent =
                stripePaymentService.createOneShotPayment(
                        request.getUserId(),
                        request.getMontant()
                );

        Map<String, String> response = new HashMap<>();
        response.put("clientSecret", paymentIntent.getClientSecret());

        return ResponseEntity.ok(response);
    }



    @PostMapping("/create-abonnement")
    public ResponseEntity<Map<String, String>> createAbonnement(@RequestBody Map<String, String> request) throws StripeException {

        // 1️⃣ Récupérer les données envoyées par Angular
        Long userId = Long.valueOf(request.get("userId"));
        String email = request.get("email"); // ✅ email obligatoire
        String stripePriceId = request.get("stripePriceId");

        if (email == null || email.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "Email manquant"));
        }

        // 2️⃣ Créer le Customer Stripe
        Customer customer = Customer.create(
                CustomerCreateParams.builder()
                        .setEmail(email)
                        .setName("user-" + userId)
                        .setDescription("Customer for user " + userId)
                        .build()
        );
        String stripeCustomerId = customer.getId();

        // 3️⃣ Créer l'abonnement dans la base
        Abonnement abonnement = new Abonnement();
        abonnement.setUserId(userId);
        abonnement.setEmail(email); // ✅ obligatoire
        abonnement.setDateDebut(LocalDate.now());
        abonnement.setDateFin(LocalDate.now().plusMonths(1));
        abonnement.setStatut("ACTIF");
        abonnement.setStripePriceId( stripePriceId);
        abonnement.setStripeCustomerId(stripeCustomerId);
        abonnementRepository.save(abonnement);

        // 4️⃣ Créer l'abonnement côté Stripe
        com.stripe.model.Subscription stripeSub = com.stripe.model.Subscription.create(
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
                        .build()
        );

        // 5️⃣ Sauvegarder l'ID Stripe
        abonnement.setStripeSubscriptionId(stripeSub.getId());
        abonnementRepository.save(abonnement);

        // 6️⃣ Récupérer PaymentIntent pour le front
        PaymentIntent paymentIntent = stripeSub.getLatestInvoiceObject().getPaymentIntentObject();
        Map<String, String> response = new HashMap<>();
        response.put("clientSecret", paymentIntent.getClientSecret());

        return ResponseEntity.ok(response);
    }
}