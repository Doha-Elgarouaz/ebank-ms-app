package net.doha.analyticsservice.controllers;

import net.doha.analyticsservice.model.AccountAnalytics;
import net.doha.analyticsservice.streams.OperationsStreamTopology;
import org.apache.kafka.streams.KafkaStreams;
import org.apache.kafka.streams.KeyValue;
import org.apache.kafka.streams.StoreQueryParameters;
import org.apache.kafka.streams.kstream.Windowed;
import org.apache.kafka.streams.state.KeyValueIterator;
import org.apache.kafka.streams.state.QueryableStoreTypes;
import org.apache.kafka.streams.state.ReadOnlyWindowStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.kafka.config.StreamsBuilderFactoryBean;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

@RestController
@RequestMapping("/analytics")
public class AnalyticsRestController {

    private final StreamsBuilderFactoryBean streamsFactory;
    private final int defaultLookbackMinutes;
    private final ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(2);

    public AnalyticsRestController(StreamsBuilderFactoryBean streamsFactory,
                                   @Value("${app.analytics.lookback-minutes:60}") int defaultLookbackMinutes) {
        this.streamsFactory = streamsFactory;
        this.defaultLookbackMinutes = defaultLookbackMinutes;
    }

    @GetMapping
    public List<AccountAnalytics> getAnalytics(
            @RequestParam(required = false) Integer minutes) {
        int lookback = (minutes != null && minutes > 0) ? minutes : defaultLookbackMinutes;
        return queryStore(lookback);
    }

    @GetMapping(path = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(@RequestParam(required = false) Integer minutes) {
        int lookback = (minutes != null && minutes > 0) ? minutes : defaultLookbackMinutes;
        SseEmitter emitter = new SseEmitter(0L);
        var task = scheduler.scheduleAtFixedRate(() -> {
            try {
                emitter.send(queryStore(lookback));
            } catch (Exception e) {
                emitter.complete();
            }
        }, 0, 2, TimeUnit.SECONDS);

        emitter.onCompletion(() -> task.cancel(true));
        emitter.onTimeout(() -> {
            task.cancel(true);
            emitter.complete();
        });
        emitter.onError(ex -> task.cancel(true));
        return emitter;
    }

    private List<AccountAnalytics> queryStore(int lookbackMinutes) {
        List<AccountAnalytics> result = new ArrayList<>();
        KafkaStreams streams = streamsFactory.getKafkaStreams();
        if (streams == null || streams.state() != KafkaStreams.State.RUNNING) {
            return result;
        }
        try {
            ReadOnlyWindowStore<String, String> store = streams.store(
                    StoreQueryParameters.fromNameAndType(
                            OperationsStreamTopology.STORE_NAME,
                            QueryableStoreTypes.windowStore()));
            Instant now = Instant.now();
            Instant from = now.minusSeconds(lookbackMinutes * 60L);
            try (KeyValueIterator<Windowed<String>, String> it = store.fetchAll(from, now.plusSeconds(60))) {
                while (it.hasNext()) {
                    KeyValue<Windowed<String>, String> next = it.next();
                    String[] parts = next.value.split("\\|");
                    long count = Long.parseLong(parts[0]);
                    double credit = Double.parseDouble(parts[1]);
                    double debit = Double.parseDouble(parts[2]);
                    result.add(new AccountAnalytics(
                            next.key.key(),
                            next.key.window().startTime(),
                            next.key.window().endTime(),
                            count,
                            credit,
                            debit,
                            credit - debit
                    ));
                }
            }
        } catch (Exception ignored) {
            // State store warming up or rebalancing
        }
        result.sort(Comparator.comparing(AccountAnalytics::windowStart).reversed()
                .thenComparing(AccountAnalytics::accountNumber));
        return result;
    }
}
