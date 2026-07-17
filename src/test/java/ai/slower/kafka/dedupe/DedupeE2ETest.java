package ai.slower.kafka.dedupe;

import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.apache.kafka.clients.producer.Producer;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.kafka.test.utils.KafkaTestUtils;
import org.springframework.test.annotation.DirtiesContext;

import java.time.Duration;
import java.util.Collections;
import java.util.Map;
import java.util.concurrent.ExecutionException;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = {
        "spring.cloud.stream.kafka.binder.brokers=${spring.embedded.kafka.brokers}",
        "spring.cloud.stream.kafka.streams.binder.brokers=${spring.embedded.kafka.brokers}",
        "spring.cloud.stream.kafka.streams.binder.application-id=dedupe-e2e-test",
        "spring.cloud.stream.bindings.dedupe-in-0.destination=source",
        "spring.cloud.stream.bindings.dedupe-out-0.destination=cleaned",
        "spring.cloud.stream.kafka.binder.auto-create-topics=true"
})
@EmbeddedKafka(partitions = 1, topics = {"source", "cleaned"})
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
public class DedupeE2ETest {

    @Autowired
    private EmbeddedKafkaBroker embeddedKafkaBroker;

    private Producer<String, String> producer;
    private Consumer<String, String> consumer;

    @BeforeEach
    void setUp() {
        Map<String, Object> producerProps = KafkaTestUtils.producerProps(embeddedKafkaBroker);
        producer = new DefaultKafkaProducerFactory<>(producerProps, new StringSerializer(), new StringSerializer()).createProducer();

        Map<String, Object> consumerProps = KafkaTestUtils.consumerProps("testGroup", "true", embeddedKafkaBroker);
        consumerProps.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        consumer = new DefaultKafkaConsumerFactory<>(consumerProps, new StringDeserializer(), new StringDeserializer()).createConsumer();
        consumer.subscribe(Collections.singletonList("cleaned"));
    }

    @AfterEach
    void tearDown() {
        producer.close();
        consumer.close();
    }

    @Test
    // @spec DEDUPE-001, DEDUPE-002
    void testEndToEndDeduplication() throws ExecutionException, InterruptedException {
        // Send duplicate messages to the 'source' topic
        producer.send(new ProducerRecord<>("source", "key1", "event-A")).get();
        producer.send(new ProducerRecord<>("source", "key2", "event-A")).get(); // duplicate value
        producer.send(new ProducerRecord<>("source", "key3", "event-B")).get(); // unique value

        // Consume from the 'cleaned' topic
        ConsumerRecords<String, String> records = KafkaTestUtils.getRecords(consumer, Duration.ofSeconds(10), 2);
        
        // We expect only 2 records: event-A and event-B. The duplicate event-A is discarded.
        assertThat(records.count()).isEqualTo(2);
        
        boolean foundA = false;
        boolean foundB = false;
        for (org.apache.kafka.clients.consumer.ConsumerRecord<String, String> record : records) {
            if ("event-A".equals(record.value())) foundA = true;
            if ("event-B".equals(record.value())) foundB = true;
        }
        
        assertThat(foundA).isTrue();
        assertThat(foundB).isTrue();
    }
}
