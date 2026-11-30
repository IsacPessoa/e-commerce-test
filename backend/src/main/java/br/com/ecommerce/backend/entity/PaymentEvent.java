package br.com.ecommerce.backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/** A provider notification that was already handled. Rows are only written by {@code PaymentEventRepository}. */
@Entity
@Table(name = "payment_events")
@Getter
@NoArgsConstructor
public class PaymentEvent {

    @Id
    @Column(name = "event_id")
    private String eventId;

    private String provider;

    private String type;

    @Column(name = "received_at")
    private LocalDateTime receivedAt;
}
