package ai.slower.kafka.dedupe;

import org.apache.kafka.common.serialization.Serdes;
import org.apache.kafka.streams.kstream.KStream;
import org.apache.kafka.streams.state.KeyValueStore;
import org.apache.kafka.streams.state.StoreBuilder;
import org.apache.kafka.streams.state.Stores;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

import java.util.function.Consumer;
import java.util.function.Function;

@SpringBootApplication
public class Application {
    private static final String ENVELOPE_STORE = "envelope-store";

    static void main(String[] args) {
        SpringApplication.run(Application.class, args);
    }

    @Bean
    public Consumer<KStream<String, String>> process() {
        return input ->
                input.foreach((key, value) -> {
                    System.out.println("Key: " + key + " Value: " + value.toString());
                });
    }

    @Bean
    public StoreBuilder<KeyValueStore<String, Long>> envelopeStore() {
        return Stores.keyValueStoreBuilder(
                Stores.persistentKeyValueStore(ENVELOPE_STORE),
                Serdes.String(),
                Serdes.Long()
        );
    }

    @Bean
    public Function<KStream<String, String>, KStream<String, String>> dedupe() {
        return input -> input
                .processValues(() -> new DedupeProcessor(ENVELOPE_STORE), ENVELOPE_STORE);
    }
}
