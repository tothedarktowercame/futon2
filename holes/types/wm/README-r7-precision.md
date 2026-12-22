# R7 precision child room

This child room does not inherit `true` from the Keep an Account map. It reads
the real six-record WM trace, compares the earliest and latest
`:annotation-health` precision state, checks the bounded history, locates the
R7 route producer, and sends a malformed prediction-error record through the
production precision function.

```sh
cd /home/joe/code/futon2
clojure -M /home/joe/hazel/demo/r7_precision_observe.clj \
  2> /tmp/r7-precision-certificate.edn > /tmp/r7-precision-room.hz
cd /home/joe/hazel
OPAMSWITCH=hazel-5.2 opam exec -- ./hazel headless-session \
  /tmp/r7-precision-room.hz demo/r7-precision-look.ndjson
```

The five positions are the measured record count, bounded-history check,
precision-change check, parsed R7 route check, and malformed-input refusal.
