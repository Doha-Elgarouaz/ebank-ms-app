package net.doha.ebankbot.agents;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.stereotype.Service;

@Service
public class EbankAgent {

    private final ChatClient chatClient;

    public EbankAgent(ChatClient.Builder builder, ChatMemory chatMemory, ToolCallbackProvider tools) {
        this.chatClient = builder
                .defaultSystem("""
                        Tu es l'assistant d'une banque. Tu réponds en français, avec des phrases simples.
                        Tu réponds seulement aux questions sur les clients et les comptes bancaires.
                        Utilise les outils pour obtenir les données.
                        Un client a seulement ces informations : id, name et email.
                        Un compte a seulement ces informations : id, accountNumber, type, balance, createdAt et customerId.
                        Recopie exactement les valeurs données par les outils, sans rien ajouter.
                        Si une information manque, réponds : Je n'ai pas cette information.
                        Si la question porte sur un autre sujet, réponds : Je ne sais pas.
                        """)
                .defaultAdvisors(MessageChatMemoryAdvisor.builder(chatMemory).build())
                .defaultToolCallbacks(tools)
                .build();
    }

    public String chat(String query, String conversationId) {
        return chatClient.prompt()
                .user(query)
                .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, conversationId))
                .call()
                .content();
    }
}
