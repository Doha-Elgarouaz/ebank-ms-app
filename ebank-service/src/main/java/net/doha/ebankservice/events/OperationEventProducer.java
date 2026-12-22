package net.doha.ebankservice.events;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

import java.util.Locale;

@Service
public class OperationEventProducer {

    private static final Logger log = LoggerFactory.getLogger(OperationEventProducer.class);

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final String topic;

    public OperationEventProducer(KafkaTemplate<String, String> kafkaTemplate,
                                  @Value("${app.kafka.topic.operations:bank-operations}") String topic) {
        this.kafkaTemplate = kafkaTemplate;
        this.topic = topic;
    }

    public void publish(OperationEvent event) {
        String payload = String.format(Locale.ROOT,
                "{\"operationId\":%d,\"accountId\":%d,\"accountNumber\":\"%s\",\"type\":\"%s\",\"amount\":%.2f,\"description\":\"%s\",\"operationDate\":\"%s\"}",
                event.operationId(),
                event.accountId(),
                escape(event.accountNumber()),
                event.type(),
                event.amount(),
                escape(event.description()),
                event.operationDate().toString());
        try {
            kafkaTemplate.send(topic, event.accountNumber(), payload)
                    .whenComplete((res, ex) -> {
                        if (ex != null) {
                            log.warn("Échec publication Kafka sur {} : {}", topic, ex.getMessage());
                        } else {
                            log.info("Événement publié sur {} (key={}): {}", topic, event.accountNumber(), payload);
                        }
                    });
        } catch (Exception e) {
            log.warn("Broker Kafka indisponible — opération {} enregistrée en base mais non publiée : {}",
                    event.operationId(), e.getMessage());
        }
    }

    private String escape(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
