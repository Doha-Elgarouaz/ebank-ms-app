package net.doha.ebankbot.controllers;

import net.doha.ebankbot.services.TelegramConversationService;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/telegram")
@CrossOrigin(origins = "http://localhost:4200")
public class TelegramSimulatorController {

    private final TelegramConversationService conversationService;

    public TelegramSimulatorController(TelegramConversationService conversationService) {
        this.conversationService = conversationService;
    }

    @PostMapping("/simulate")
    public BotReply simulate(@RequestBody BotMessage message) {
        String reply = conversationService.handleMessage(message.chatId(), message.text());
        return new BotReply(message.chatId(), reply);
    }

    public record BotMessage(String chatId, String text) {}
    public record BotReply(String chatId, String reply) {}
}
