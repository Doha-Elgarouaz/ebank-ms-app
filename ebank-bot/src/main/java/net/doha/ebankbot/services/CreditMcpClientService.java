package net.doha.ebankbot.services;

import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.Arrays;

@Service
public class CreditMcpClientService {

    private final ToolCallbackProvider toolCallbackProvider;

    public CreditMcpClientService(ToolCallbackProvider toolCallbackProvider) {
        this.toolCallbackProvider = toolCallbackProvider;
    }

    public String linkTelegramAccount(String code, String chatId) {
        String args = "{\"code\":\"" + escapeJson(code) + "\",\"chatId\":\"" + escapeJson(chatId) + "\"}";
        return invokeTool("linkTelegramAccount", args);
    }

    public String getTelegramLinkStatus(String chatId) {
        String args = "{\"chatId\":\"" + escapeJson(chatId) + "\"}";
        return invokeTool("getTelegramLinkStatus", args);
    }

    public String submitCreditRequestFromTelegram(String chatId, BigDecimal amount, int durationMonths) {
        String args = "{\"chatId\":\"" + escapeJson(chatId)
                + "\",\"amount\":" + amount.toPlainString()
                + ",\"durationMonths\":" + durationMonths + "}";
        return invokeTool("submitCreditRequestFromTelegram", args);
    }

    public String getMyCreditRequestsFromTelegram(String chatId) {
        String args = "{\"chatId\":\"" + escapeJson(chatId) + "\"}";
        return invokeTool("getMyCreditRequestsFromTelegram", args);
    }

    private String invokeTool(String expectedName, String jsonArgs) {
        ToolCallback callback = Arrays.stream(toolCallbackProvider.getToolCallbacks())
                .filter(tc -> {
                    String name = tc.getToolDefinition().name();
                    return name.equals(expectedName) || name.endsWith("_" + expectedName) || name.endsWith("." + expectedName);
                })
                .findFirst()
                .orElseThrow(() -> new IllegalStateException(
                        "Outil MCP introuvable : " + expectedName + ". Vérifiez que credit-service est démarré et enregistré."));
        return callback.call(jsonArgs);
    }

    private String escapeJson(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
