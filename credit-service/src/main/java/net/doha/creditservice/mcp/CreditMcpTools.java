package net.doha.creditservice.mcp;

import net.doha.creditservice.entities.Channel;
import net.doha.creditservice.entities.CreditRequest;
import net.doha.creditservice.entities.TelegramLink;
import net.doha.creditservice.service.CreditService;
import net.doha.creditservice.service.TelegramLinkService;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;

@Service
public class CreditMcpTools {

    private final CreditService creditService;
    private final TelegramLinkService telegramLinkService;

    public CreditMcpTools(CreditService creditService, TelegramLinkService telegramLinkService) {
        this.creditService = creditService;
        this.telegramLinkService = telegramLinkService;
    }

    @McpTool(name = "linkTelegramAccount", description = "Associe un compte Telegram (chatId) à un client E-Bank via le code généré depuis Angular")
    public String linkTelegramAccount(
            @McpToolParam(description = "Le code d'association généré dans Angular, ex: LINK-A1B2C3") String code,
            @McpToolParam(description = "L'identifiant unique du chat Telegram") String chatId) {
        TelegramLink link = telegramLinkService.linkChat(code, chatId);
        return "Compte Telegram associé avec succès au client " + link.getClientId() + ".";
    }

    @McpTool(name = "getTelegramLinkStatus", description = "Vérifie si un chatId Telegram est associé à un client E-Bank")
    public String getTelegramLinkStatus(
            @McpToolParam(description = "L'identifiant unique du chat Telegram") String chatId) {
        return telegramLinkService.findByChatId(chatId)
                .map(link -> "LINKED:" + link.getClientId())
                .orElse("NOT_LINKED");
    }

    @McpTool(name = "submitCreditRequestFromTelegram", description = "Crée une demande de crédit pour le client associé au chatId Telegram après confirmation explicite")
    public CreditRequest submitCreditRequestFromTelegram(
            @McpToolParam(description = "L'identifiant unique du chat Telegram") String chatId,
            @McpToolParam(description = "Montant du crédit demandé en DH (entre 1000 et 1000000)") BigDecimal amount,
            @McpToolParam(description = "Durée du crédit en mois (entre 6 et 300)") int durationMonths) {
        String clientId = telegramLinkService.requireClientIdByChatId(chatId);
        return creditService.create(clientId, amount, durationMonths, Channel.TELEGRAM);
    }

    @McpTool(name = "getMyCreditRequestsFromTelegram", description = "Consulte le statut des demandes de crédit du client associé au chatId Telegram (extension suivi)")
    public List<CreditRequest> getMyCreditRequestsFromTelegram(
            @McpToolParam(description = "L'identifiant unique du chat Telegram") String chatId) {
        String clientId = telegramLinkService.requireClientIdByChatId(chatId);
        return creditService.findByClient(clientId);
    }
}
