package net.doha.ebankservice.entities;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AccountOperation {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long accountId;
    private String accountNumber;
    @Enumerated(EnumType.STRING)
    private OperationType type;
    private double amount;
    private String description;
    private Instant operationDate;
}
