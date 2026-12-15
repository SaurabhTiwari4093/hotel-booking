package com.hotelbooking.api.payment;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import com.hotelbooking.domain.payment.CardPayment;
import com.hotelbooking.domain.payment.PaymentMethod;
import com.hotelbooking.domain.payment.UpiPayment;
import com.hotelbooking.domain.payment.WalletPayment;
import io.swagger.v3.oas.annotations.media.DiscriminatorMapping;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

/**
 * The JSON form of a payment method, told apart by its {@code type} field. A new method needs a record
 * here, one {@code @JsonSubTypes} entry and one {@code @DiscriminatorMapping} (so OpenAPI clients send the same
 * type name), plus its {@link PaymentMethod} in the domain.
 */
@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "type")
@JsonSubTypes({
        @JsonSubTypes.Type(value = PaymentMethodRequest.Card.class, name = "CARD"),
        @JsonSubTypes.Type(value = PaymentMethodRequest.Upi.class, name = "UPI"),
        @JsonSubTypes.Type(value = PaymentMethodRequest.Wallet.class, name = "WALLET")})
@Schema(discriminatorProperty = "type", discriminatorMapping = {
        @DiscriminatorMapping(value = "CARD", schema = PaymentMethodRequest.Card.class),
        @DiscriminatorMapping(value = "UPI", schema = PaymentMethodRequest.Upi.class),
        @DiscriminatorMapping(value = "WALLET", schema = PaymentMethodRequest.Wallet.class)})
public sealed interface PaymentMethodRequest {

    PaymentMethod toPaymentMethod();

    record Card(@NotBlank String cardToken) implements PaymentMethodRequest {

        @Override
        public PaymentMethod toPaymentMethod() {
            return new CardPayment(cardToken);
        }
    }

    record Upi(@NotBlank String vpa) implements PaymentMethodRequest {

        @Override
        public PaymentMethod toPaymentMethod() {
            return new UpiPayment(vpa);
        }
    }

    record Wallet(@NotBlank String provider, @NotBlank String walletId) implements PaymentMethodRequest {

        @Override
        public PaymentMethod toPaymentMethod() {
            return new WalletPayment(provider, walletId);
        }
    }
}
