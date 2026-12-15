Read the supplied mission and its open acceptance rows. For each open row,
write two short statements in your own words:

- `why-open`: what about the present state of the system explains why the row
  is not met: what exists, what does not, what can only be done one way. Do
  NOT answer from the plan's order ("it is a later rung", "not yet scheduled",
  "depends on an earlier phase"): say what is true of the world now that
  leaves it unmet.
- `why-close`: what the mission says is lost while it stays open, or gained
  when it closes.

Each statement has `text` (one or two sentences), `general` (the same claim
as one sentence about any system of this kind: the rule this would be a case
of, with none of this mission's names in it), `cite` as consecutive
1-based mission lines `[first,last]`, and a verbatim `quote` from those lines.
Use only the supplied mission. Reply with exactly one JSON object. The prompt
provides an output skeleton containing every real open-row line number. Keep
those integers unchanged and fill its statement fields; do not copy a row
number from an example or use one row number for several wants.

This is brief mode: reply only, use no tools, and deliver nowhere else.
