# Sprint 47 Status (rolling)

## Planned
- S47.3 Decomposition/hardening (continue)

## Landed
- **S47 plan:** created sprint plan/roadmap entry.
- **S47.1a:** added in-memory operator log and "Operator Log..." dialog/action (records recent actions).
- **S47.1b:** adjust-last paths now also record to operator log (consistency).
- **S47.2a:** outliner root shows scene object/selection counts.
- **S47.3a:** extracted small UI helpers (`openContainingFolder`, `showErrorDialog`) into `UiUtils`.

## Verification
- `./build.sh` green (`ALL SELF-TESTS PASSED`, 470 passed / 0 failed).
