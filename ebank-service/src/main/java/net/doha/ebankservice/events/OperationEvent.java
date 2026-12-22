package net.doha.ebankservice.events;

import java.time.Instant;

public record OperationEvent(
        Long operationId,
        Long accountId,
        String accountNumber,
        String type,
        double amount,
        String description,
        Instant operationDate
) {}
