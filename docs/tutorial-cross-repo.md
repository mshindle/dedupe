# Cross-Repo Dissonance and Intent Propagation

Linked-Intent Development (LID) is extremely powerful within a single repository, but modern microservice architectures rarely exist in isolation. In this tutorial, we will explore how LID and BMAD handle **Cross-Repo Dissonance**—when a requirement change in a downstream service is blocked by an upstream dependency.

## The Architecture
We have three microservices hooked together in a stream processing pipeline:
1. `dedupe`: Consumes raw events, deduplicates them, and emits to `cleaned`.
2. `dedup-consumer-1`: Consumes from `cleaned` and forwards 1:1 to `consumer-1-out`.
3. `dedup-consumer-1-1`: Consumes from `consumer-1-out` and processes the final event.

To ensure consistency across the enterprise, all three repositories share an identical `AGENTS.md` file that governs the LID workflow.

## The Shared Rule
Inside our global `AGENTS.md`, we have established the following mandatory rule for the BMAD Ideation phase:
> **Cross-Repo Intent Pipeline (MANDATORY)**
> If you detect an intent-gap or requirement change during Ideation (BMAD) that is blocked by an upstream dependency:
> - You must NOT silently work around it.
> - You must file an Issue in the upstream repository's issue tracker demanding the supporting change.
> - You must link that upstream issue in the downstream PRD/HLD as a blocker.

## The Scenario
The Product Manager for `dedup-consumer-1-1` updates their PRD to demand a new feature: **Token Enrichment**. The new requirement states that the service must extract a `user_id` field from the incoming payload and perform a database lookup.

### 1. BMAD Ideation Runs in `dedup-consumer-1-1`
Before any code is written, the BMAD agents run the Ideation Phase on the updated PRD. 
The Edge-Case Hunter agent traces the data lineage and realizes:
- *Wait, the upstream `dedup-consumer-1` service strips all metadata headers and only forwards the raw token string. The `user_id` field is dropped before it ever reaches `dedup-consumer-1-1`!*

### 2. Detecting the Upstream Blocker
Without LID and BMAD, an engineer might try to hack around this by writing a fragile regex to guess the user ID, or the feature would simply fail in production.

Instead, the BMAD agent references the `AGENTS.md` rule. It recognizes that fulfilling the new requirement is impossible without upstream support.

### 3. Propagating the Intent Gap
Following the mandatory rule, the BMAD agent takes the following actions:
1. **Lodges an Upstream Issue**: It automatically opens a GitHub Issue in the `dedup-consumer-1` repository: *"Feature Request: Forward `user_id` metadata in payload to support downstream Token Enrichment in `dedup-consumer-1-1`."*
2. **Blocks the Downstream Arrow**: In `dedup-consumer-1-1`'s HLD and EARS specs, the agent formally documents the blockage. It adds an explicit constraint: *"Blocked by upstream dependency: drobertsslowerai/dedup-consumer-1#42"*.

## Conclusion
By enforcing cross-repo rules in `AGENTS.md`, LID transforms localized requirement changes into an **automated, organization-wide dependency graph**. Downstream requirements safely propagate up the chain as actionable engineering tickets, ensuring intent remains perfectly aligned across the entire microservice ecosystem.
