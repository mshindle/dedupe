# Product Requirements Document (PRD): Event Deduplication Service

## 1. Introduction & Background
As our system processes an increasing volume of event-driven messages, we are observing upstream sources occasionally emitting duplicate events. These duplicates can trigger redundant processing downstream, resulting in wasted compute resources and potential data inconsistencies. We need a fast, reliable, and lightweight stream-processing service to sit between the event source and downstream consumers to filter out these duplicate messages.

## 2. Objective
Build a microservice that consumes a stream of incoming events, identifies and discards duplicate events within a specific time window, and forwards only unique events to downstream consumers.

## 3. Scope
**In Scope:**
- Consumption of events from an upstream source topic.
- A configurable moving window for duplicate detection.
- Emitting unique events to a cleaned output topic.
- Automatic expiration of old events from the deduplication state to prevent unbounded memory growth.

**Out of Scope:**
- Deduplication across multiple geographic regions or data centers (active-active state sharing).
- Infinite retention of deduplication history.

## 4. Functional Requirements
- **F-1: Stream Consumption**: The service must continuously consume messages from a designated input topic (e.g., `source`).
- **F-2: Duplicate Detection**: The service must maintain a record of seen messages based on their payload/value. If a newly consumed message matches an already seen message, it must be flagged as a duplicate.
- **F-3: Message Forwarding**: Unique messages that have not been seen within the retention window must be forwarded to a designated output topic (e.g., `cleaned`). Duplicate messages must be discarded and not forwarded.
- **F-4: State Retention Window**: The service must remember seen messages for a strict duration of **5 minutes**.
- **F-5: State Cleanup**: The service must periodically clean up its memory, purging records older than the 5-minute retention window to free up resources. This cleanup should occur at least every **1 minute**.

## 5. Non-Functional Requirements
- **NFR-1: Performance**: The deduplication check must add minimal latency to the message processing pipeline.
- **NFR-2: Scalability**: The service must be capable of running in a partitioned manner (e.g., using Kafka consumer groups and partitioned state stores) to scale with high throughput.
- **NFR-3: Fault Tolerance**: The memory of seen messages must survive service restarts to prevent a flood of duplicates if the service crashes and restarts. (Implicitly requiring a persistent or backed-up state store).

## 6. Assumptions & Constraints
- Upstream systems produce duplicate events within short bursts, making a 5-minute window sufficient for the vast majority of cases.
- The service will operate within a Spring Boot / Spring Cloud Stream environment.
- Apache Kafka is the underlying messaging backbone.
