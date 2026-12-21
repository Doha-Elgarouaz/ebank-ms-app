package net.doha.creditservice.service;

import net.doha.creditservice.entities.Channel;
import net.doha.creditservice.entities.CreditRequest;
import net.doha.creditservice.entities.CreditStatus;
import net.doha.creditservice.repository.CreditRequestRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class CreditService {

    private static final BigDecimal MIN_AMOUNT = new BigDecimal("1000");
    private static final BigDecimal MAX_AMOUNT = new BigDecimal("1000000");
    private static final int MIN_DURATION = 6;
    private static final int MAX_DURATION = 300;

    private final CreditRequestRepository repository;

    public CreditService(CreditRequestRepository repository) {
        this.repository = repository;
    }

    public CreditRequest create(String clientId, BigDecimal amount, int durationMonths, Channel channel) {
        if (clientId == null || clientId.isBlank()) {
            throw badRequest("Le client est obligatoire");
        }
        if (amount == null || amount.compareTo(MIN_AMOUNT) < 0 || amount.compareTo(MAX_AMOUNT) > 0) {
            throw badRequest("Le montant doit être entre " + MIN_AMOUNT + " et " + MAX_AMOUNT);
        }
        if (durationMonths < MIN_DURATION || durationMonths > MAX_DURATION) {
            throw badRequest("La durée doit être entre " + MIN_DURATION + " et " + MAX_DURATION + " mois");
        }
        return repository.save(CreditRequest.builder()
                .reference("CR-" + UUID.randomUUID().toString().substring(0, 13).toUpperCase())
                .clientId(clientId)
                .amount(amount)
                .durationMonths(durationMonths)
                .status(CreditStatus.EN_ATTENTE)
                .channel(channel)
                .createdAt(Instant.now())
                .build());
    }

    public List<CreditRequest> findAll() {
        return repository.findAll();
    }

    public List<CreditRequest> findByClient(String clientId) {
        return repository.findByClientIdOrderByCreatedAtDesc(clientId);
    }

    public CreditRequest findByReference(String reference) {
        return repository.findById(reference)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Demande introuvable"));
    }

    public CreditRequest decide(String reference, boolean accepted, String reason) {
        CreditRequest request = findByReference(reference);
        if (request.getStatus() != CreditStatus.EN_ATTENTE) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cette demande est déjà traitée");
        }
        if (reason == null || reason.isBlank()) {
            throw badRequest("Le motif est obligatoire");
        }
        request.setStatus(accepted ? CreditStatus.ACCEPTEE : CreditStatus.REFUSEE);
        request.setReason(reason);
        request.setDecidedAt(Instant.now());
        return repository.save(request);
    }

    private ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}