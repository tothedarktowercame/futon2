# Incident: deferred self-heal displaced ordinary selection

Station: selection.
Cause: the canonical click used the legacy full-loop entrypoint, which entered deferred self-heal before ordinary task selection.
Needed outside: keep self-heal disabled, repair the live alignment boundary, and require prospective installation and incident-report witnesses before greenlight.
Run record: `data/wm-runs/selection-record-2026-12-15-wm-click-a646c7d6-f6de-4cd1-8a0e-5c4371055fb3.edn` (`86d54cb4d86c9944072fa1bd2a3281a47efe1772160ba459ecafd717ad353b14`).
Full causes: `/home/joe/storage/wm-evidence/runs/20261215T074057-a03818/transcript.log` (`e046a2f1a8ca555a79d37ea334981a7323da7661cd88c309be049579a8a02508`).
Correction: commit `79dce6181ba102f5a402e806b7596b8354a38a9b` defaults self-heal off; this retrospective report does not satisfy the prospective runtime incident-report gate.
