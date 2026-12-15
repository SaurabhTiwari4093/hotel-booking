package com.hotelbooking.infrastructure.payment;

import com.hotelbooking.application.port.PaymentGateway;
import com.hotelbooking.domain.common.Money;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Stands in for a real payment aggregator. It approves every charge except those whose payment reference
 * contains {@value #DECLINE_MARKER} (for example card token {@code tok_decline} or UPI id {@code decline@upi}),
 * so declines can be tried from the API. Like a real gateway, it answers a repeated idempotency key with the
 * first result, for charges and refunds alike.
 */
@Component
public class MockPaymentGateway implements PaymentGateway {

    private static final Logger log = LoggerFactory.getLogger(MockPaymentGateway.class);
    private static final String DECLINE_MARKER = "decline";

    private final Map<String, ChargeResult> chargeResultsByIdempotencyKey = new ConcurrentHashMap<>();
    private final Map<String, String> refundReferencesByIdempotencyKey = new ConcurrentHashMap<>();

    @Override
    public ChargeResult charge(ChargeRequest request) {
        return chargeResultsByIdempotencyKey.computeIfAbsent(request.idempotencyKey(), key -> decide(request));
    }

    @Override
    public String refund(String idempotencyKey, String chargeReference, Money amount) {
        return refundReferencesByIdempotencyKey.computeIfAbsent(idempotencyKey, key -> {
            String refundReference = "rfnd_" + UUID.randomUUID();
            log.info("Mock gateway refunded {} against {}: {}", amount, chargeReference, refundReference);
            return refundReference;
        });
    }

    private ChargeResult decide(ChargeRequest request) {
        if (request.method().reference().toLowerCase(Locale.ROOT).contains(DECLINE_MARKER)) {
            log.info("Mock gateway declined {} {}", request.method().type(), request.amount());
            return ChargeResult.declined("Declined by the issuer (simulated)");
        }
        String gatewayReference = "pay_" + UUID.randomUUID();
        log.info("Mock gateway charged {} via {}: {}", request.amount(), request.method().type(), gatewayReference);
        return ChargeResult.approved(gatewayReference);
    }
}
