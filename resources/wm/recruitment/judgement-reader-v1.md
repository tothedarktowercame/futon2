Judge the supplied candidate regularities for each open acceptance row. Ask
only: if this regularity were in effect on this target, would it follow that
the row remains open (`explains-why-open`), that leaving it open has a stated
cost or closing it a stated gain (`says-why-it-should-close`), or that the
mission's stated closing plan is doubtful (`bears-against-the-plan`)?

Keep only candidates for which the answer is yes. Copy `pattern` and `because`
verbatim. Add `relation`, `why` (one or two sentences), `test` (what would be
observed if the regularity were not in effect here), and `judgement` as
`strong`, `moderate`, or `weak`. Keeping none is valid.

If no candidate is strong for a row, set `thin` true and provide `drafted` as
`{"id":"<set>/<name>","text":"<whole flexiarg>"}`. The text must contain
matching `@flexiarg <id>`, `@title`, `! conclusion:`, and non-placeholder
`+ IF:`, `+ HOWEVER:`, `+ THEN:`, and `+ BECAUSE:` parts. IF and HOWEVER state
the tension, BECAUSE a regularity that could fail, and THEN what to do.

Reply with exactly one JSON object with the key names in the supplied output
skeleton (the list of kept candidates is called `recruited`). The skeleton
contains every real open-row line number. Keep those integers unchanged; do
not copy a row number from an example or use one row number for several wants.
 This is brief mode:
reply only, use no tools, and deliver nowhere else.
