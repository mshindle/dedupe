package ai.slower.kafka.dedupe;

import org.apache.kafka.streams.KeyValue;
import org.apache.kafka.streams.processor.PunctuationType;
import org.apache.kafka.streams.processor.api.FixedKeyProcessor;
import org.apache.kafka.streams.processor.api.FixedKeyProcessorContext;
import org.apache.kafka.streams.processor.api.FixedKeyRecord;
import org.apache.kafka.streams.state.KeyValueIterator;
import org.apache.kafka.streams.state.KeyValueStore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;

public class DedupeProcessor implements FixedKeyProcessor<String, String, String> {
    private static final Logger logger = LoggerFactory.getLogger(DedupeProcessor.class);
    private final Duration maintain;
    private FixedKeyProcessorContext<String, String> context;
    private KeyValueStore<String, Long> eventIdStore; // UUID, last seen (timestamp)
    private final String storeName;

    DedupeProcessor(String storeName) {
        this.storeName = storeName;
        maintain = Duration.ofMinutes(5);
    }

    @Override
    public void init(FixedKeyProcessorContext<String, String> context) {
        this.context = context;
        eventIdStore = context.getStateStore(storeName);
        this.context.schedule(
                Duration.ofMinutes(1),
                PunctuationType.WALL_CLOCK_TIME,
                currentStreamTimeMs -> {
                    logger.info("Punctuating");
                    try (final KeyValueIterator<String, Long> iterator = eventIdStore.all()) {
                        while (iterator.hasNext()) {
                            final KeyValue<String, Long> entry = iterator.next();
                            final long eventTimestamp = entry.value;
                            if (hasExpired(eventTimestamp, currentStreamTimeMs)) {
                                logger.info("Expiring key {}", entry.key);
                                // @spec DEDUPE-003
                                eventIdStore.delete(entry.key);
                            }
                        }
                    }
                }
        );
    }

    private boolean hasExpired(final long eventTimestamp, final long currentStreamTimeMs) {
        Duration elapsed = Duration.ofMillis(currentStreamTimeMs - eventTimestamp);
        return maintain.compareTo(elapsed) < 0;
    }

    @Override
    public void process(FixedKeyRecord<String, String> record) {
        String value = record.value();
        // @spec DEDUPE-002
        if (eventIdStore.get(value) != null) {
            // duplicate; discard the record
            return;
        }
        // @spec DEDUPE-001
        eventIdStore.put(value, record.timestamp());
        context.forward(record);
    }
}
