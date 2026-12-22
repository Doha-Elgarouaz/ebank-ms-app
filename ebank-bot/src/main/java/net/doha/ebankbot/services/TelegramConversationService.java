package net.doha.ebankbot.services;

import net.doha.ebankbot.agents.EbankAgent;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class TelegramConversationService {

    private static final BigDecimal MIN_AMOUNT = new BigDecimal("1000");
    private static final BigDecimal MAX_AMOUNT = new BigDecimal("1000000");
    private static final int MIN_DURATION = 6;
    private static final int MAX_DURATION = 300;
    private static final Pattern REFERENCE_PATTERN = Pattern.compile("\"reference\"\\s*:\\s*\"([^\"]+)\"");

    private final CreditMcpClientService creditMcp;
    private final EbankAgent ebankAgent;
    private final Map<String, CreditDraft> drafts = new ConcurrentHashMap<>();

    public TelegramConversationService(CreditMcpClientService creditMcp, EbankAgent ebankAgent) {
        this.creditMcp = creditMcp;
        this.ebankAgent = ebankAgent;
    }

    public String handleMessage(String chatId, String rawText) {
        String text = rawText == null ? "" : rawText.trim();
        if (text.isEmpty()) {
            return helpMessage();
        }

        String lower = text.toLowerCase();

        if (lower.equals("/start") || lower.equals("/help")) {
            return helpMessage();
        }

        if (lower.equals("/annuler") || lower.equals("/cancel")) {
            drafts.remove(chatId);
            return "Demande annulée. Aucune demande de crédit n'a été créée.";
        }

        if (lower.startsWith("/lier ")) {
            String code = text.substring(6).trim();
            return handleLink(chatId, code);
        }
        if (lower.equals("/lier")) {
            return "Usage : /lier CODE (généré depuis votre espace Angular 'Mes demandes').";
        }

        if (lower.equals("/mesdemandes")) {
            return handleMyRequests(chatId);
        }

        if (lower.equals("/credit")) {
            return startCreditDraft(chatId);
        }

        CreditDraft draft = drafts.get(chatId);
        if (draft != null) {
            return continueCreditDraft(chatId, draft, text, lower);
        }

        // Question libre sur les clients / comptes via Ollama + MCP
        try {
            return ebankAgent.chat(text, "tg-" + chatId);
        } catch (Exception e) {
            return "Service assistant IA indisponible pour le moment. Utilisez /lier, /credit, /mesdemandes ou /annuler.";
        }
    }

    private String handleLink(String chatId, String code) {
        try {
            return unwrapMcpResult(creditMcp.linkTelegramAccount(code, chatId));
        } catch (Exception e) {
            return "Impossible d'associer ce compte Telegram : " + cleanError(e.getMessage());
        }
    }

    private String handleMyRequests(String chatId) {
        try {
            String status = unwrapMcpResult(creditMcp.getTelegramLinkStatus(chatId));
            if (status.contains("NOT_LINKED")) {
                return "Votre compte Telegram n'est pas encore associé. Générez un code dans Angular puis envoyez /lier CODE.";
            }
            String result = unwrapMcpResult(creditMcp.getMyCreditRequestsFromTelegram(chatId));
            return formatCreditList(result);
        } catch (Exception e) {
            return "Impossible de consulter vos demandes : " + cleanError(e.getMessage());
        }
    }

    private String startCreditDraft(String chatId) {
        try {
            String status = unwrapMcpResult(creditMcp.getTelegramLinkStatus(chatId));
            if (status.contains("NOT_LINKED")) {
                return "Votre compte Telegram n'est pas associé à un compte E-Bank.\n"
                        + "1) Connectez-vous sur Angular (http://localhost:4200)\n"
                        + "2) Dans 'Mes demandes', générez un code d'association\n"
                        + "3) Envoyez ici : /lier CODE";
            }
            drafts.put(chatId, new CreditDraft(Step.AWAITING_AMOUNT, null, 0));
            return "Nouvelle demande de crédit.\nQuel est le montant souhaité en DH ? (entre 1000 et 1000000)\n"
                    + "Envoyez /annuler à tout moment pour interrompre.";
        } catch (Exception e) {
            return "Le service de crédit est indisponible pour le moment : " + cleanError(e.getMessage());
        }
    }

    private String continueCreditDraft(String chatId, CreditDraft draft, String text, String lower) {
        return switch (draft.step()) {
            case AWAITING_AMOUNT -> {
                BigDecimal amount;
                try {
                    amount = new BigDecimal(text.replace(",", ".").replace(" ", ""));
                } catch (NumberFormatException e) {
                    yield "Montant invalide. Saisissez un nombre entre 1000 et 1000000 DH (ou /annuler).";
                }
                if (amount.compareTo(MIN_AMOUNT) < 0 || amount.compareTo(MAX_AMOUNT) > 0) {
                    yield "Le montant doit être compris entre 1000 et 1000000 DH (ou /annuler).";
                }
                drafts.put(chatId, new CreditDraft(Step.AWAITING_DURATION, amount, 0));
                yield "Montant enregistré : " + amount.toPlainString() + " DH.\n"
                        + "Quelle est la durée souhaitée en mois ? (entre 6 et 300)\n"
                        + "Envoyez /annuler pour interrompre.";
            }
            case AWAITING_DURATION -> {
                int duration;
                try {
                    duration = Integer.parseInt(text.trim());
                } catch (NumberFormatException e) {
                    yield "Durée invalide. Saisissez un nombre entier de mois entre 6 et 300 (ou /annuler).";
                }
                if (duration < MIN_DURATION || duration > MAX_DURATION) {
                    yield "La durée doit être comprise entre 6 et 300 mois (ou /annuler).";
                }
                drafts.put(chatId, new CreditDraft(Step.AWAITING_CONFIRMATION, draft.amount(), duration));
                yield "Récapitulatif de votre demande de crédit :\n"
                        + "- Montant : " + draft.amount().toPlainString() + " DH\n"
                        + "- Durée : " + duration + " mois\n"
                        + "- Canal : TELEGRAM\n\n"
                        + "Confirmez-vous le dépôt de cette demande ?\n"
                        + "Répondez OUI pour envoyer ou NON pour annuler.";
            }
            case AWAITING_CONFIRMATION -> {
                if (lower.equals("oui") || lower.equals("yes") || lower.equals("confirmer")) {
                    drafts.remove(chatId);
                    try {
                        String response = unwrapMcpResult(creditMcp.submitCreditRequestFromTelegram(
                                chatId, draft.amount(), draft.durationMonths()));
                        Matcher m = REFERENCE_PATTERN.matcher(response);
                        if (m.find()) {
                            yield "Demande de crédit enregistrée avec succès !\n"
                                    + "Référence : " + m.group(1) + "\n"
                                    + "Statut : EN_ATTENTE\n"
                                    + "Vous pouvez la suivre dans Angular ou avec /mesdemandes.";
                        }
                        yield "Demande de crédit enregistrée !\n" + response;
                    } catch (Exception e) {
                        yield "Échec de l'enregistrement de la demande : " + cleanError(e.getMessage());
                    }
                } else if (lower.equals("non") || lower.equals("no")) {
                    drafts.remove(chatId);
                    yield "Dépôt annulé. Aucune demande de crédit n'a été créée.";
                } else {
                    yield "Veuillez répondre explicitement par OUI pour confirmer ou NON pour annuler.";
                }
            }
        };
    }

    private String formatCreditList(String rawJson) {
        if (rawJson == null || rawJson.isBlank() || rawJson.trim().equals("[]")) {
            return "Vous n'avez aucune demande de crédit pour le moment.";
        }
        StringBuilder sb = new StringBuilder("Vos demandes de crédit :\n");
        String[] objects = rawJson.split("\\},\\s*\\{");
        for (String obj : objects) {
            String ref = extractJsonField(obj, "reference");
            String amount = extractJsonField(obj, "amount");
            String duration = extractJsonField(obj, "durationMonths");
            String status = extractJsonField(obj, "status");
            String channel = extractJsonField(obj, "channel");
            String reason = extractJsonField(obj, "reason");
            if (ref != null) {
                sb.append("- ").append(ref)
                        .append(" | ").append(amount).append(" DH")
                        .append(" | ").append(duration).append(" mois")
                        .append(" | ").append(channel)
                        .append(" | ").append(status);
                if (reason != null && !reason.equals("null")) {
                    sb.append(" (Motif : ").append(reason).append(")");
                }
                sb.append("\n");
            }
        }
        return sb.toString().trim();
    }

    private String extractJsonField(String text, String field) {
        Pattern p = Pattern.compile("\"" + field + "\"\\s*:\\s*\"?([^\",}\\]]+)\"?");
        Matcher m = p.matcher(text);
        return m.find() ? m.group(1) : null;
    }

    private String unwrapMcpResult(String raw) {
        if (raw == null) return "";
        String trimmed = raw.trim();
        // Spring AI McpTool may wrap a plain string in JSON quotes
        if (trimmed.startsWith("\"") && trimmed.endsWith("\"") && trimmed.length() >= 2) {
            return trimmed.substring(1, trimmed.length() - 1).replace("\\\"", "\"");
        }
        return trimmed;
    }

    private String cleanError(String msg) {
        if (msg == null || msg.isBlank()) return "Erreur inconnue";
        return msg.length() > 200 ? msg.substring(0, 200) : msg;
    }

    private String helpMessage() {
        return """
                Bienvenue sur le chatbot E-Bank !
                Commandes disponibles :
                /lier CODE - Associer votre compte Telegram à votre compte E-Bank
                /credit - Déposer une nouvelle demande de crédit (avec confirmation)
                /mesdemandes - Consulter le statut de vos demandes de crédit
                /annuler - Annuler la saisie en cours (aucune demande créée)
                """;
    }

    private enum Step {
        AWAITING_AMOUNT,
        AWAITING_DURATION,
        AWAITING_CONFIRMATION
    }

    private record CreditDraft(Step step, BigDecimal amount, int durationMonths) {}
}
