package net.doha.creditservice.service;

import net.doha.creditservice.entities.TelegramLink;
import net.doha.creditservice.entities.TelegramLinkCode;
import net.doha.creditservice.repository.TelegramLinkCodeRepository;
import net.doha.creditservice.repository.TelegramLinkRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Service
public class TelegramLinkService {

    private static final Duration CODE_TTL = Duration.ofMinutes(10);

    private final TelegramLinkRepository linkRepository;
    private final TelegramLinkCodeRepository codeRepository;

    public TelegramLinkService(TelegramLinkRepository linkRepository,
                               TelegramLinkCodeRepository codeRepository) {
        this.linkRepository = linkRepository;
        this.codeRepository = codeRepository;
    }

    @Transactional
    public TelegramLinkCode generateLinkCode(String clientId) {
        codeRepository.deleteByClientId(clientId);
        String code = "LINK-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        return codeRepository.save(TelegramLinkCode.builder()
                .code(code)
                .clientId(clientId)
                .expiresAt(Instant.now().plus(CODE_TTL))
                .build());
    }

    public Optional<TelegramLink> findByClientId(String clientId) {
        return linkRepository.findByClientId(clientId);
    }

    public Optional<TelegramLink> findByChatId(String chatId) {
        return linkRepository.findById(chatId);
    }

    @Transactional
    public void unlink(String clientId) {
        linkRepository.deleteByClientId(clientId);
    }

    @Transactional
    public TelegramLink linkChat(String rawCode, String chatId) {
        if (rawCode == null || rawCode.isBlank() || chatId == null || chatId.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Code et identifiant Telegram obligatoires");
        }
        String code = rawCode.trim().toUpperCase();
        TelegramLinkCode linkCode = codeRepository.findById(code)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Code d'association invalide"));
        if (linkCode.getExpiresAt().isBefore(Instant.now())) {
            codeRepository.delete(linkCode);
            throw new ResponseStatusException(HttpStatus.GONE, "Code d'association expiré");
        }

        // Un seul chatId par client et un seul client par chatId
        linkRepository.deleteByClientId(linkCode.getClientId());
        linkRepository.findById(chatId).ifPresent(linkRepository::delete);

        TelegramLink saved = linkRepository.save(TelegramLink.builder()
                .chatId(chatId.trim())
                .clientId(linkCode.getClientId())
                .linkedAt(Instant.now())
                .build());
        codeRepository.delete(linkCode);
        return saved;
    }

    public String requireClientIdByChatId(String chatId) {
        if (chatId == null || chatId.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Identifiant Telegram manquant");
        }
        return linkRepository.findById(chatId.trim())
                .map(TelegramLink::getClientId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                        "Compte Telegram non associé. Générez un code depuis l'application Angular puis envoyez /lier CODE."));
    }
}
