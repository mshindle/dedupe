package ai.slower.kafka.dedupe;

import org.apache.kafka.common.serialization.Serdes;
import org.apache.kafka.streams.StreamsBuilder;
import org.apache.kafka.streams.StreamsConfig;
import org.apache.kafka.streams.TestInputTopic;
import org.apache.kafka.streams.TestOutputTopic;
import org.apache.kafka.streams.Topology;
import org.apache.kafka.streams.TopologyTestDriver;
import org.apache.kafka.streams.kstream.KStream;
import org.apache.kafka.streams.state.Stores;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;

class DedupeProcessorTest {
    private static final String ENVELOPE_STORE = "envelope-store";

    @TempDir
    private Path stateDir;

    private TopologyTestDriver testDriver;
    private TestInputTopic<String, String> inputTopic;
    private TestOutputTopic<String, String> outputTopic;

    @BeforeEach
    void setUp() {
        StreamsBuilder builder = new StreamsBuilder();
        builder.addStateStore(Stores.keyValueStoreBuilder(
                Stores.persistentKeyValueStore(ENVELOPE_STORE),
                Serdes.String(),
                Serdes.Long()
        ));
        KStream<String, String> input = builder.stream("source");
        input.processValues(() -> new DedupeProcessor(ENVELOPE_STORE), ENVELOPE_STORE)
                .to("cleaned");

        Properties props = new Properties();
        props.put(StreamsConfig.APPLICATION_ID_CONFIG, "dedupe-test");
        props.put(StreamsConfig.BOOTSTRAP_SERVERS_CONFIG, "localhost:9092");
        props.put(StreamsConfig.STATE_DIR_CONFIG, stateDir.toString());
        props.put(StreamsConfig.DEFAULT_KEY_SERDE_CLASS_CONFIG, Serdes.String().getClass());
        props.put(StreamsConfig.DEFAULT_VALUE_SERDE_CLASS_CONFIG, Serdes.String().getClass());

        testDriver = new TopologyTestDriver(builder.build(), props);
        inputTopic = testDriver.createInputTopic("source", Serdes.String().serializer(), Serdes.String().serializer());
        outputTopic = testDriver.createOutputTopic("cleaned", Serdes.String().deserializer(), Serdes.String().deserializer());
    }

    @AfterEach
    void tearDown() {
        testDriver.close();
    }

    @Test
    // @spec DEDUPE-001
    void uniqueValueIsForwarded() {
        inputTopic.pipeInput("k1", "event-1");

        assertThat(outputTopic.readValue()).isEqualTo("event-1");
        assertThat(outputTopic.isEmpty()).isTrue();
    }

    @Test
    // @spec DEDUPE-002
    void duplicateValueIsDiscarded() {
        inputTopic.pipeInput("k1", "event-1");
        inputTopic.pipeInput("k2", "event-1"); // same value, different key

        assertThat(outputTopic.readValue()).isEqualTo("event-1");
        assertThat(outputTopic.isEmpty()).isTrue();
    }

    @Test
    // @spec DEDUPE-001
    void distinctValuesAreBothForwarded() {
        inputTopic.pipeInput("k1", "event-1");
        inputTopic.pipeInput("k2", "event-2");

        assertThat(outputTopic.readValue()).isEqualTo("event-1");
        assertThat(outputTopic.readValue()).isEqualTo("event-2");
        assertThat(outputTopic.isEmpty()).isTrue();
    }
}
