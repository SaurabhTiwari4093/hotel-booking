package com.hotelbooking.domain.payment;

import com.hotelbooking.domain.common.Guard;

/** A payment from a prepaid wallet account, e.g. provider {@code PAYTM} and the guest's wallet id. */
public record WalletPayment(String provider, String walletId) implements PaymentMethod {

    public WalletPayment {
        provider = Guard.notBlank(provider, "provider");
        walletId = Guard.notBlank(walletId, "walletId");
    }

    @Override
    public String type() {
        return "WALLET";
    }

    @Override
    public String reference() {
        return provider + ":" + walletId;
    }
}
