package com.point.api.establishment.domain;

public enum SubscriptionStatus {
    ACTIVE,
    TRIAL,
    PAST_DUE,
    CANCELED;

    /** Só ACTIVE e TRIAL aparecem na descoberta, abrem a página do local e liberam o chat. */
    public boolean isServiceable() {
        return this == ACTIVE || this == TRIAL;
    }
}
