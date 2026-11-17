package br.com.ecommerce.backend.entity;

/** What an admin sees at a glance. Precedence when several apply: INACTIVE, SCHEDULED, EXPIRED, EXHAUSTED. */
public enum CouponStatus {
    ACTIVE,
    INACTIVE,
    SCHEDULED,
    EXPIRED,
    EXHAUSTED
}
