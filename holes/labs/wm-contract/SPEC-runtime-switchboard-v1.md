# Canonical runtime switchboard v1

Status: installed code with prospective live evidence pending.

## Preserved boundary

The unit crossing from the aligned design into the canonical click is one
runtime-alignment receipt. Agreement holds when the same click identity shows:

1. self-heal disabled;
2. the aligned shadow hook invoked, with absent input reported rather than
   replaced by fixture data; and
3. the incident-report hook installed, with every refusal producing a pinned
   report and receipt.

`futon2.aif.runtime-alignment/assess` computes this comparison. The receipt
does not claim that a legacy click supplied a complete kinds record or passed
the aligned record checker. It proves only that the new seam ran and that old
self-heal did not displace ordinary selection.

## Transition model

`wm-runtime-switchboard-v1.hz` models the installed transition and three
single-defect falsifiers. The wanted transition is accepted only when all
three controls agree. Enabling self-heal, omitting the aligned hook, or
omitting the incident hook independently makes alignment false.

## Runtime evidence rule

Unit tests justify attempting a click. They do not satisfy the manifest's
prospective runtime gates. The next click must retain its
`:runtime-alignment`, `:aligned-runtime`, and (on refusal) `:incident-report`
references. Only those serving-JVM artifacts may promote the two missing
runtime gates.

## Admission invariants learned from the first two clicks

The model initially described only the desired runtime branch. It therefore
could not reject failures in the evidence machinery surrounding that branch.
The qualified-click admission boundary now also requires:

1. the durable outer state is pinned to the current makeup bytes;
2. each evidence sidecar has one unambiguous artifact role;
3. generated Lean certificates carry an explicit bounded reduction budget;
4. runtime alignment is retained in the durable completion receipt, rather
   than existing only in the serving JVM's return value.

The Hazel room contains one single-defect falsifier for each requirement.
The first is checked before both `--preflight` and `--run`; the other three
are checked by their producer/consumer boundaries. These additions explain
why the earlier model did not catch the glitches: they were outside the
three-variable switchboard it represented, not counterexamples to it.

Artifact identity is structural: ownership fields are read from the top-level
EDN map. A retained nested historical `:run/id` is evidence carried by the
record, not the identity of the record that carries it. Textual first-match
extraction is therefore outside the admitted producer/consumer boundary.
