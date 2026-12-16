# Aligned build/retract convergence transaction, v1

This contract prepares a long build without claiming that the current Clojure
runtime is closed.  Lean supplies the AIF and War Machine profile authority;
Hazel describes the adapter obligations; the runtime census describes the
actual sanctioned click surface.

A transaction preserves three things: the desired behavior set after the
change, exact attribution of additions and retractions, and source-pinned
evidence.  Agreement holds only when the after-set equals the desired set,
the computed set differences equal the declared changes, positives pass,
falsifiers are caught, every disagreement is attributed, and rollback and
Cascade Live identities are present.

The contract does not preserve unenumerated runtime behavior.  The initial
census is deliberately incomplete: it proves that the qualified click reaches
the legacy click and does not reach the aligned kinds seam, but it does not
pretend that the witness map is a transitive call graph.  Until a mechanical
namespace/var/effect census exists, `autorunner-greenlight` remains false.

The fixture file contains one conforming synthetic transaction and two
falsifiers: a required addition that never appears and a surplus behavior that
was declared retracted but remains.  The checker must accept the first and
identify `:closure/after-equals-desired` in both falsifiers.
