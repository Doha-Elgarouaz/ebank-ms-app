package net.doha.creditservice.controllers;

import net.doha.creditservice.entities.TelegramLink;
import net.doha.creditservice.entities.TelegramLinkCode;
import net.doha.creditservice.service.TelegramLinkService;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.Optional;

@RestController
@RequestMapping("/credits/telegram")
public class TelegramLinkRestController {

    private final TelegramLinkService telegramLinkService;

    public TelegramLinkRestController(TelegramLinkService telegramLinkService) {
        this.telegramLinkService = telegramLinkService;
    }

    @PostMapping("/link-code")
    @PreAuthorize("hasRole('CLIENT')")
    public LinkCodeResponse generateCode(Authentication authentication) {
        TelegramLinkCode code = telegramLinkService.generateLinkCode(authentication.getName());
        return new LinkCodeResponse(code.getCode(), code.getExpiresAt());
    }

    @GetMapping("/link")
    @PreAuthorize("hasRole('CLIENT')")
    public LinkStatusResponse status(Authentication authentication) {
        Optional<TelegramLink> link = telegramLinkService.findByClientId(authentication.getName());
        return link.map(l -> new LinkStatusResponse(true, l.getChatId(), l.getLinkedAt()))
                .orElseGet(() -> new LinkStatusResponse(false, null, null));
    }

    @DeleteMapping("/link")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('CLIENT')")
    public void unlink(Authentication authentication) {
        telegramLinkService.unlink(authentication.getName());
    }

    public record LinkCodeResponse(String code, Instant expiresAt) {}
    public record LinkStatusResponse(boolean linked, String chatId, Instant linkedAt) {}
}
