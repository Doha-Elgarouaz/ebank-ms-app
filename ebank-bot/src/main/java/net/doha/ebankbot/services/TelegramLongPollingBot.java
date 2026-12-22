package net.doha.ebankbot.services;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Connecteur Telegram Bot HTTP API (long-polling) sans SDK tiers.
 * Actif uniquement lorsque telegram.bot.token (TELEGRAM_BOT_TOKEN) est renseigné.
 */
@Component
public class TelegramLongPollingBot {

    private static final Logger log = LoggerFactory.getLogger(TelegramLongPollingBot.class);
    private static final Pattern UPDATE_ID = Pattern.compile("\"update_id\"\\s*:\\s*(\\d+)");
    private static final Pattern CHAT_ID = Pattern.compile("\"chat\"\\s*:\\s*\\{[^}]*\"id\"\\s*:\\s*(-?\\d+)");
    private static final Pattern TEXT = Pattern.compile("\"text\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"");

    private final TelegramConversationService conversationService;
    private final String token;
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();
    private final AtomicBoolean running = new AtomicBoolean(false);
    private Thread pollingThread;
    private long offset = 0;

    public TelegramLongPollingBot(TelegramConversationService conversationService,
                                  @Value("${telegram.bot.token:}") String token) {
        this.conversationService = conversationService;
        this.token = token == null ? "" : token.trim();
    }

    @PostConstruct
    public void start() {
        if (token.isEmpty()) {
            log.info("TELEGRAM_BOT_TOKEN non défini : connecteur Telegram en attente (simulateur /telegram/simulate actif).");
            return;
        }
        running.set(true);
        pollingThread = new Thread(this::pollLoop, "telegram-long-polling");
        pollingThread.setDaemon(true);
        pollingThread.start();
        log.info("Connecteur Telegram long-polling démarré.");
    }

    @PreDestroy
    public void stop() {
        running.set(false);
        if (pollingThread != null) {
            pollingThread.interrupt();
        }
    }

    private void pollLoop() {
        while (running.get()) {
            try {
                String url = "https://api.telegram.org/bot" + token + "/getUpdates?timeout=25&offset=" + offset;
                HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                        .timeout(Duration.ofSeconds(35))
                        .GET()
                        .build();
                HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
                if (resp.statusCode() == 200) {
                    processUpdates(resp.body());
                } else {
                    log.warn("Telegram getUpdates HTTP {}", resp.statusCode());
                    Thread.sleep(3000);
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            } catch (Exception e) {
                log.warn("Erreur polling Telegram : {}", e.getMessage());
                try {
                    Thread.sleep(3000);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }
    }

    private void processUpdates(String body) {
        int idx = 0;
        while (true) {
            int pos = body.indexOf("\"update_id\"", idx);
            if (pos < 0) break;
            int nextPos = body.indexOf("\"update_id\"", pos + 11);
            String chunk = nextPos > 0 ? body.substring(pos, nextPos) : body.substring(pos);
            idx = pos + 11;

            Matcher uidM = UPDATE_ID.matcher(chunk);
            if (uidM.find()) {
                long uid = Long.parseLong(uidM.group(1));
                offset = Math.max(offset, uid + 1);
            }
            Matcher chatM = CHAT_ID.matcher(chunk);
            Matcher textM = TEXT.matcher(chunk);
            if (chatM.find() && textM.find()) {
                String chatId = chatM.group(1);
                String text = unescapeJson(textM.group(1));
                String reply = conversationService.handleMessage(chatId, text);
                sendMessage(chatId, reply);
            }
        }
    }

    private void sendMessage(String chatId, String text) {
        try {
            String form = "chat_id=" + URLEncoder.encode(chatId, StandardCharsets.UTF_8)
                    + "&text=" + URLEncoder.encode(text, StandardCharsets.UTF_8);
            HttpRequest req = HttpRequest.newBuilder(URI.create("https://api.telegram.org/bot" + token + "/sendMessage"))
                    .timeout(Duration.ofSeconds(15))
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString(form))
                    .build();
            httpClient.send(req, HttpResponse.BodyHandlers.discarding());
        } catch (Exception e) {
            log.warn("Impossible d'envoyer le message Telegram à {} : {}", chatId, e.getMessage());
        }
    }

    private String unescapeJson(String s) {
        return s.replace("\\n", "\n")
                .replace("\\r", "\r")
                .replace("\\t", "\t")
                .replace("\\\"", "\"")
                .replace("\\\\", "\\");
    }
}
