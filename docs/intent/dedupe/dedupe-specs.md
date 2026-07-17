# Dedupe Specifications

- [x] **DEDUPE-001**: While processing, if a record's value is not in the state store, the system shall forward the record and save its timestamp in the state store.
- [x] **DEDUPE-002**: While processing, if a record's value is already in the state store, the system shall discard the record.
- [x] **DEDUPE-003**: Every 1 minute, the system shall expire and delete state store entries older than 5 minutes.
