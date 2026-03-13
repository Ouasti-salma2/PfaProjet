package com.example.pfa__springBoot.Controller;

import com.example.pfa__springBoot.Entity.Paiement;
import com.example.pfa__springBoot.Repository.PaiementRepository;
import com.stripe.model.Event;
import com.stripe.model.PaymentIntent;
import com.stripe.net.Webhook;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/stripe")
public class StripeWebhookController {

    @Value("${stripe.webhook.key}")
    private String stripeWebhookKey;

    private final PaiementRepository paiementRepository;

    public StripeWebhookController(PaiementRepository paiementRepository) {
        this.paiementRepository = paiementRepository;
    }

    @PostMapping("/webhook")
    public ResponseEntity<String> handleWebhook(@RequestBody String payload,
                                                @RequestHeader("Stripe-Signature") String sigHeader) {
        try {
            Event event = Webhook.constructEvent(payload, sigHeader, stripeWebhookKey);

            switch (event.getType()) {
                case "payment_intent.succeeded":
                    PaymentIntent pi = (PaymentIntent) event.getDataObjectDeserializer()
                            .getObject().orElseThrow();
                    Paiement paiement = paiementRepository.findByStripePaymentIntentId(pi.getId())
                            .orElseThrow();
                    paiement.setStatut("SUCCESS");
                    paiementRepository.save(paiement);
                    break;
                case "payment_intent.payment_failed":
                    PaymentIntent piFail = (PaymentIntent) event.getDataObjectDeserializer()
                            .getObject().orElseThrow();
                    Paiement paiementFail = paiementRepository.findByStripePaymentIntentId(piFail.getId())
                            .orElseThrow();
                    paiementFail.setStatut("FAILED");
                    paiementRepository.save(paiementFail);
                    break;
            }

            return ResponseEntity.ok("");
        } catch (Exception e) {
            return ResponseEntity.status(400).body("Webhook error");
        }
    }
}