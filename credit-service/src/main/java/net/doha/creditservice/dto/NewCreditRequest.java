package net.doha.creditservice.dto;

import java.math.BigDecimal;

public record NewCreditRequest(BigDecimal amount, int durationMonths) {
}