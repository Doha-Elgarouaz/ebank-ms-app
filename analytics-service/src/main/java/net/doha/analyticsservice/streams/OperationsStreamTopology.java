package net.doha.analyticsservice.streams;

import org.apache.kafka.common.serialization.Serdes;
import org.apache.kafka.common.utils.Bytes;
import org.apache.kafka.streams.KeyValue;
import org.apache.kafka.streams.StreamsBuilder;
import org.apache.kafka.streams.kstream.*;
import org.apache.kafka.streams.state.WindowStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Configuration
public class OperationsStreamTopology {

    public static final String STORE_NAME = "account-analytics-store";

    private static final Pattern ACCOUNT_PATTERN = Pattern.compile("\"accountNumber\"\\s*:\\s*\"([^\"]+)\"");
    private static final Pattern TYPE_PATTERN = Pattern.compile("\"type\"\\s*:\\s*\"([^\"]+)\"");
    private static final Pattern AMOUNT_PATTERN = Pattern.compile("\"amount\"\\s*:\\s*([0-9]+(?:\\.[0-9]+)?)");

    private final String inputTopic;
    private final String outputTopic;
    private final int windowSeconds;

    public OperationsStreamTopology(
            @Value("${app.kafka.topic.operations:bank-operations}") String inputTopic,
            @Value("${app.kafka.topic.analytics:bank-operations-analytics}") String outputTopic,
            @Value("${app.analytics.window-seconds:60}") int windowSeconds) {
        this.inputTopic = inputTopic;
        this.outputTopic = outputTopic;
        this.windowSeconds = windowSeconds;
    }

    @Bean
    public KStream<String, String> operationsKStream(StreamsBuilder builder) {
        KStream<String, String> stream = builder.stream(
                inputTopic,
                Consumed.with(Serdes.String(), Serdes.String())
        );

        KTable<Windowed<String>, String> aggregated = stream
                .filter((k, v) -> v != null && extract(TYPE_PATTERN, v) != null && extract(AMOUNT_PATTERN, v) != null)
                .selectKey((k, v) -> {
                    String acc = extract(ACCOUNT_PATTERN, v);
                    return acc != null ? acc : (k != null ? k : "UNKNOWN");
                })
                .groupByKey(Grouped.with(Serdes.String(), Serdes.String()))
                .windowedBy(TimeWindows.ofSizeWithNoGrace(Duration.ofSeconds(windowSeconds)))
                .aggregate(
                        () -> "0|0.00|0.00",
                        (accountNumber, eventJson, current) -> {
                            String[] parts = current.split("\\|");
                            long count = Long.parseLong(parts[0]) + 1;
                            double totalCredit = Double.parseDouble(parts[1]);
                            double totalDebit = Double.parseDouble(parts[2]);

                            String type = extract(TYPE_PATTERN, eventJson);
                            double amount = Double.parseDouble(extract(AMOUNT_PATTERN, eventJson));
                            if ("CREDIT".equalsIgnoreCase(type)) {
                                totalCredit += amount;
                            } else if ("DEBIT".equalsIgnoreCase(type)) {
                                totalDebit += amount;
                            }
                            return String.format(Locale.ROOT, "%d|%.2f|%.2f", count, totalCredit, totalDebit);
                        },
                        Materialized.<String, String, WindowStore<Bytes, byte[]>>as(STORE_NAME)
                                .withKeySerde(Serdes.String())
                                .withValueSerde(Serdes.String())
                );

        aggregated.toStream()
                .map((windowedKey, agg) -> {
                    String[] parts = agg.split("\\|");
                    long count = Long.parseLong(parts[0]);
                    double credit = Double.parseDouble(parts[1]);
                    double debit = Double.parseDouble(parts[2]);
                    String json = String.format(Locale.ROOT,
                            "{\"accountNumber\":\"%s\",\"windowStart\":\"%s\",\"windowEnd\":\"%s\",\"operationCount\":%d,\"totalCredit\":%.2f,\"totalDebit\":%.2f,\"netAmount\":%.2f}",
                            windowedKey.key(),
                            windowedKey.window().startTime(),
                            windowedKey.window().endTime(),
                            count, credit, debit, (credit - debit));
                    return KeyValue.pair(windowedKey.key(), json);
                })
                .to(outputTopic, Produced.with(Serdes.String(), Serdes.String()));

        return stream;
    }

    private String extract(Pattern pattern, String json) {
        Matcher m = pattern.matcher(json);
        return m.find() ? m.group(1) : null;
    }
}
