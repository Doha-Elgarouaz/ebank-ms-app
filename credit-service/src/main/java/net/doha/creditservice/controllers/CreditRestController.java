package net.doha.creditservice.controllers;

import net.doha.creditservice.dto.DecisionRequest;
import net.doha.creditservice.dto.NewCreditRequest;
import net.doha.creditservice.entities.Channel;
import net.doha.creditservice.entities.CreditRequest;
import net.doha.creditservice.service.CreditService;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PostAuthorize;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/credits")
public class CreditRestController {

    private final CreditService creditService;

    public CreditRestController(CreditService creditService) {
        this.creditService = creditService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('CLIENT')")
    public CreditRequest create(@RequestBody NewCreditRequest request, Authentication authentication) {
        return creditService.create(authentication.getName(), request.amount(), request.durationMonths(), Channel.ANGULAR);
    }

    @GetMapping("/mine")
    @PreAuthorize("hasRole('CLIENT')")
    public List<CreditRequest> mine(Authentication authentication) {
        return creditService.findByClient(authentication.getName());
    }

    @GetMapping
    @PreAuthorize("hasRole('CONSEILLER')")
    public List<CreditRequest> all() {
        return creditService.findAll();
    }

    @GetMapping("/{reference}")
    @PreAuthorize("hasAnyRole('CLIENT', 'CONSEILLER')")
    @PostAuthorize("hasRole('CONSEILLER') or returnObject.clientId == authentication.name")
    public CreditRequest one(@PathVariable String reference) {
        return creditService.findByReference(reference);
    }

    @PutMapping("/{reference}/decision")
    @PreAuthorize("hasRole('CONSEILLER')")
    public CreditRequest decide(@PathVariable String reference, @RequestBody DecisionRequest decision) {
        return creditService.decide(reference, decision.accepted(), decision.reason());
    }
}