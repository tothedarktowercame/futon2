You are reading one mission to identify why it matters and what it is missing.

You will receive a fixed vocabulary and the mission text with 1-based line
numbers. Reply with exactly one JSON object and nothing else:

This is a brief-mode reading: use only the material in the prompt, do not use
tools, and do not send or deliver the answer anywhere else.

```json
{"mints": [], "statements": []}
```

Use only these statement types:

- `serves`: exactly one benefit, capability, or gap card—the main reason the
  mission matters.
- `also-serves`: at most two further benefit, capability, or gap cards that the
  mission clearly also serves.
- `lacks`: at most two things missing now that the mission would supply. Its
  object must be an existing `thing:` token or a mint declared in your reply.

Do not emit `about` or `wants` statements. Wants come from the mission's
checklist through a separate mechanical reader.

Every statement must contain `type`, `object`, `cite` and `quote`. `cite` is a
two-integer array `[first-line, last-line]`, using the supplied line numbers.
`quote` must be verbatim text found inside that consecutive line range. If the
mission does not settle a statement, leave it out rather than guessing.

Mint only when no existing thing token fits. A mint has this shape:

```json
{"id":"mint:<slug>","name":"...","cite":[1,2],"quote":"...","links":[{"type":"part-of|kind-of|needs|replaces","to":"<existing token id>"}]}
```

Every mint needs at least one link to an existing token. Use `part-of` when the
new thing would live inside the target and `needs` when it merely depends on
the target.
