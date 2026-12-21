package net.doha.ebankbot.controllers;

import net.doha.ebankbot.agents.EbankAgent;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ChatController {

    private final EbankAgent ebankAgent;

    public ChatController(EbankAgent ebankAgent) {
        this.ebankAgent = ebankAgent;
    }

    @GetMapping("/chat")
    public String chat(@RequestParam(defaultValue = "Bonjour") String query,
                       @RequestParam(defaultValue = "web") String conversationId) {
        return ebankAgent.chat(query, conversationId);
    }
}