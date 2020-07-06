package ai.slower.kafka.dedupe;

import org.apache.kafka.streams.KeyValue;
import org.apache.kafka.streams.kstream.ValueTransformer;
import org.apache.kafka.streams.processor.ProcessorContext;
import org.apache.kafka.streams.processor.PunctuationType;
import org.apache.kafka.streams.processor.Punctuator;
import org.apache.kafka.streams.state.KeyValueIterator;
import org.apache.kafka.streams.state.KeyValueStore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;

public class Transformer implements ValueTransformer<String, String> {
    private static final Logger logger = LoggerFactory.getLogger(Transformer.class);
    private final Duration maintain;
    private ProcessorContext context;
    private KeyValueStore<String, Long> eventIdStore; // UUID, last seen (timestamp)
    private final String storeName;

    Transformer(String storeName) {
        this.storeName = storeName;
        maintain = Duration.ofMinutes(5);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    @Override
    public void init(ProcessorContext context) {
        this.context = context;
        eventIdStore = (KeyValueStore<String, Long>) context.getStateStore(storeName);
        this.context.schedule(
                Duration.ofMinutes(1),
                PunctuationType.WALL_CLOCK_TIME,
                new Punctuator() {
                    @Override
                    public void punctuate(long currentStreamTimeMs) {
                        logger.info("Punctuating");
                        try (final KeyValueIterator<String, Long> iterator = eventIdStore.all()) {
                            while (iterator.hasNext()) {
                                final KeyValue<String, Long> entry = iterator.next();
                                final long eventTimestamp = entry.value;
                                if (hasExpired(eventTimestamp, currentStreamTimeMs)) {
                                    logger.info("Expiring key {}", entry.key);
                                    eventIdStore.delete(entry.key);
                                }
                            }
                        }
                    }

                    private boolean hasExpired(final long eventTimestamp, final long currentStreamTimeMs) {
                        Duration elapsed = Duration.ofMillis(currentStreamTimeMs - eventTimestamp);
                        return maintain.compareTo(elapsed) < 0;
                    }
                }
        );
    }

    @Override
    public String transform(String value) {
        if (eventIdStore.get(value) != null) {
            // duplicate
            return null; //discard the record
        } else {
            eventIdStore.put(value, context.timestamp());
            return value;
        }
    }

    @Override
    public void close() {
        if (eventIdStore != null) {
            eventIdStore.close();
        }
    }
}
