# Deduplication Processor LLD

## Overview
The `DedupeProcessor` is a Kafka Streams `FixedKeyProcessor` responsible for tracking recently seen values and filtering out duplicates.

## State Management
- **State Store**: `envelope-store` (`KeyValueStore<String, Long>`) maps record values to their last seen stream timestamp.
- **Retention Window**: The processor is configured to maintain entries for 5 minutes.
- **Expiration Mechanism**: A punctuator runs every 1 minute using `PunctuationType.WALL_CLOCK_TIME`. It iterates over the `envelope-store` and deletes any entries where the current stream time minus the recorded timestamp exceeds the 5-minute window.

## Processing Logic
1. Extract the `value` from the incoming `FixedKeyRecord`.
2. Look up the `value` in the `envelope-store`.
3. If an entry exists, the record is a duplicate and is discarded.
4. If no entry exists, the record's value and current timestamp are stored, and the record is forwarded downstream.

## Specifications
See [dedupe-specs.md](dedupe-specs.md) for detailed requirements.
