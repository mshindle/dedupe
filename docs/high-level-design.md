# High-Level Design: Kafka Deduplication Application

## Overview
The Dedupe application is a Spring Cloud Stream microservice designed to consume messages from a Kafka topic, discard duplicates within a moving window, and forward unique messages to a downstream topic.

## Architecture
The application leverages the Kafka Streams binder for stateful stream processing.

1. **Source Topic (`source`)**: The input stream of events.
2. **Dedupe Processor**: A custom Kafka Streams `FixedKeyProcessor` that maintains an `envelope-store` state store containing the timestamps of recently seen values.
3. **Cleaned Topic (`cleaned`)**: The output stream containing only deduplicated events.
4. **Process Consumer**: A secondary component that consumes from the `cleaned` topic for logging/validation purposes.

## Components
- **`ai.slower.kafka.dedupe.Application`**: The Spring Boot application entry point, containing the stream topology definitions.
- **`ai.slower.kafka.dedupe.DedupeProcessor`**: The core logic component that evaluates each record against the state store.

## Design Details
Detailed design and specifications for the deduplication logic reside in [dedupe-lld.md](intent/dedupe/dedupe-lld.md).
