package net.doha.creditservice.entities;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreditRequest {
    @Id
    private String reference;
    private String clientId;
    private BigDecimal amount;
    private int durationMonths;
    @Enumerated(EnumType.STRING)
    private CreditStatus status;
    @Enumerated(EnumType.STRING)
    private Channel channel;
    private Instant createdAt;
    private Instant decidedAt;
    private String reason;
}