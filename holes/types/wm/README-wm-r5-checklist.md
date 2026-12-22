# R5 checklist room

This room observes checklist row `wm-r/R5` through
`futon2.align.checklist/check-row`. Every value in the generated room is read from that
run; the certificate is computed inside the room as the conjunction of the five
ends and the controls. The row's Hazel end now names this room (hashing the
adapter, not the generated `.hz`). The certificate is refused today because
every recorded Arxana edge of the row is stale.

The room checks that the row's ends resolve. It does not check that the
Clojure conforms to the Lean.

Run:

```sh
cd /home/joe/code/futon2
clojure -M /home/joe/hazel/demo/wm_r5_checklist_observe.clj > /tmp/wm-r5-room.hz 2>/tmp/wm-r5-certificate.edn
cd /home/joe/hazel
OPAMSWITCH=hazel-5.2 opam exec -- ./hazel headless-session /tmp/wm-r5-room.hz demo/wm-r5-checklist-look.ndjson
```

The adapter records one observation per pointer, using names, statuses and unit
hashes only. Negative controls alter one hash, name a missing var, remove an
end, and record a stale Arxana edge. A fully synthetic row over temporary
repository roots exercises all five ends and issues a certificate.
