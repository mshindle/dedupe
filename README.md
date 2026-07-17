# dedupe

A kafka stream that de-duplicates the input stream and writes to the output stream. The K/V is assumed to be strings for both, but it can be easily modified. Uses a kafka state store to determine what has already been processed.

Worth flagging: the dedupe logic keys on the message value, not the record key — a duplicate value under a different key still gets filtered. That's original 2020 behavior, unchanged by this upgrade, but easy to assume otherwise.

## How I tested it (no Python needed)

Since the broker is running as the apache/kafka:latest Docker container (kafka), it already ships the Kafka CLI tools at /opt/kafka/bin/ — no local install required:

### consume cleaned topic (run first, in background)
docker exec kafka /opt/kafka/bin/kafka-console-consumer.sh \
--bootstrap-server localhost:9092 --topic cleaned --from-beginning \
--property print.key=true --property key.separator=:

### produce to source: key:value per line, piped in via stdin
printf 'k1:event-A\nk2:event-A\nk3:event-B\nk1:event-A\n' | \
docker exec -i kafka /opt/kafka/bin/kafka-console-producer.sh \
--bootstrap-server localhost:9092 --topic source \
--property parse.key=true --property key.separator=:

Reusable if you want to re-run it later — just rebuild (./gradlew bootJar), run the jar, then repeat the producer/consumer commands above.