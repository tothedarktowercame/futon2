# War Machine join-room demo

This room is grounded in the `:precision` registry row at
`futon2/holes/labs/wm-contract/aif-equations.edn:146`. The row's `:lean` field
names `Proof2.ChannelPrecisionAtMachine.machineChannelPrecision`, whose body
applies the underlying equation binding `ChannelPrecision.channelPrecision` to
a window of machine state-prediction errors.

The contract makes the grain reduction explicit. A module import is not enough
for a declaration-grain pass: the receiving declaration must consume the term.
The room includes a negative control where the module imports successfully but
the declaration does not consume the term; that check must evaluate to false.
`brief-required-before-ruling` is retained as a typed unresolved state rather
than being treated as a failed or successful join.

Run `LOOK` and a lossless snapshot in one retained session:

```sh
OPAMSWITCH=hazel-5.2 opam exec -- ./hazel headless-session \
  demo/wm-precision-join-room.hz demo/wm-precision-join-look.ndjson
```

To construct the room from the current registry and Lean files instead of the
checked-in fixture, pipe the read-only Clojure observer into Hazel:

```sh
clojure -M demo/wm_join_room_observe.clj 2> /tmp/wm-join-certificate.edn | \
  OPAMSWITCH=hazel-5.2 opam exec -- ./hazel headless-session \
  - demo/wm-precision-join-look.ndjson
```

The EDN certificate records labelled observations, `checked-at`, and SHA-256
content hashes for both inputs. Its declared grain is
`textual-declaration-body`: it verifies the registry pointer, declaration
presence, and a direct textual use of `ChannelPrecision.channelPrecision` in
the declaration body. It does **not** elaborate Lean or check the cited paper.

Expected value:

```text
(true, true, true, false, "brief-required-before-ruling")
```

The four Boolean positions mean: registry pointer present; Lean declaration
present; the actual fixture passes at declaration grain; and the transitive-
import negative control is correctly rejected. This is a room contract, not a
fresh proof of the underlying Lean theorem or literature alignment.
