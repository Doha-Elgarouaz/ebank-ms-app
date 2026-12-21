package net.doha.creditservice.dto;

public record DecisionRequest(boolean accepted, String reason) {
}