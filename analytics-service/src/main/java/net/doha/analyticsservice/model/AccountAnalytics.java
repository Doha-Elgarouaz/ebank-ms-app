package net.doha.analyticsservice.model;

import java.time.Instant;

public record AccountAnalytics(
        String accountNumber,
        Instant windowStart,
        Instant windowEnd,
        long operationCount,
        double totalCredit,
        double totalDebit,
        double netAmount
) {}
