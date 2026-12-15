package com.hotelbooking.domain.payment;

import com.hotelbooking.domain.common.Guard;

import java.util.regex.Pattern;

/**
 * A card payment. The client tokenises the card with the gateway first, so the raw card number never
 * reaches this service.
 */
public record CardPayment(String cardToken) implements PaymentMethod {

    /** 12 to 19 digits: the shape of a card number once any separators are removed. */
    private static final Pattern CARD_NUMBER = Pattern.compile("\\d{12,19}");

    public CardPayment {
        cardToken = Guard.notBlank(cardToken, "cardToken");
        Guard.require(!CARD_NUMBER.matcher(cardToken.replaceAll("[^\\p{Alnum}]", "")).matches(),
                "cardToken must be a token from the payment gateway, not a card number");
    }

    @Override
    public String type() {
        return "CARD";
    }

    @Override
    public String reference() {
        return cardToken;
    }
}
