"""R14 piece 5g part 2: the supervisor's class for each trial click outcome.

The runtime mints these :outcome keywords (full_loop_runtime.clj, 5g part 2);
runner_service/result-summary passes them through, and the loop classifies the
string. A trial outcome missing from all three sets is not ignored: it falls
through to the repair dispatch as an apparatus failure, which is the bad case
this file pins for an unmapped one.
"""
import importlib.util
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]

import wm_click_hermetic  # noqa: E402


def load_loop():
    path = ROOT / "scripts" / "wm_click_repair_loop.py"
    spec = importlib.util.spec_from_file_location("wm_click_repair_loop_trial_outcomes", path)
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return wm_click_hermetic.harden(module)


EXPECTED = {
    "trial-stopped": "DECIDED",
    "trial-awaiting-ending": "WAIT",
    "trial-ending-unrecoverable": "DEBUG",
    "trial-ending-defect": "DEBUG",
    "trial-choice-tie": "DEBUG",
    "trial-complete-unclosed": "DEBUG",
    "trial-open-at-click-1-write": "DEBUG",
    "trial-scoring-inputs-absent": "DEBUG",
    "trial-g-absent": "DEBUG",
    # D5: an outer refusal outside the trial set (claude-8, c8/rehearsal-fixes)
    "outer-selection-refused": "DEBUG",
}


def classes_of(loop, outcome):
    return [name for name in ("DECIDED", "WAIT", "DEBUG") if outcome in getattr(loop, name)]


class TrialOutcomeClassTest(unittest.TestCase):
    def setUp(self):
        self.loop = load_loop()

    def test_each_trial_outcome_has_exactly_its_class(self):
        for outcome, cls in EXPECTED.items():
            with self.subTest(outcome=outcome):
                self.assertEqual([cls], classes_of(self.loop, outcome))

    def test_an_unmapped_trial_outcome_falls_through_to_repair(self):
        self.assertEqual([], classes_of(self.loop, "trial-something-new"))


class TrialDebuggerPageTest(unittest.TestCase):
    def setUp(self):
        import tempfile
        self.loop = load_loop()
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.loop.DEBUGGER = Path(self.temp.name) / "debugger"
        self.loop.note_own_write = lambda path: None

    def page(self, outcome):
        last = {"outcome": outcome, "absent": "trial-choice-tie", "trial-id": "run-1", "epoch": 2}
        c = {"click-id": "c-1", "outcome": outcome, "log": "l", "run-id": None,
             "last-result": last}
        return self.loop.debugger_page(c, None)

    def test_a_trial_page_shows_what_the_click_returned(self):
        path, summary = self.page("trial-choice-tie")
        text = path.read_text()
        self.assertIn("## Trial click (R14)", text)
        self.assertIn('"trial-id": "run-1"', text)
        self.assertEqual("trial-choice-tie", summary["signature"]["trial-outcome"])

    def test_a_different_trial_defect_counts_as_moved(self):
        _, a = self.page("trial-choice-tie")
        _, b = self.page("trial-g-absent")
        self.assertTrue(self.loop.moved(a["signature"], b["signature"]))
        _, c = self.page("trial-g-absent")
        self.assertFalse(self.loop.moved(b["signature"], c["signature"]))

    def refused(self, reason):
        last = {"outcome": "outer-selection-refused",
                "runtime-disposition": {"status": "refused", "reason": reason}}
        c = {"click-id": "c-1", "outcome": "outer-selection-refused", "log": "l",
             "run-id": None, "last-result": last}
        return self.loop.debugger_page(c, None)

    def test_an_outer_refusal_page_names_its_reason(self):
        path, a = self.refused("pending-steps-unrecoverable")
        self.assertIn("pending-steps-unrecoverable", path.read_text())
        self.assertEqual("outer-selection-refused:pending-steps-unrecoverable",
                         a["signature"]["trial-outcome"])

    def test_a_different_outer_refusal_reason_counts_as_moved(self):
        _, a = self.refused("pending-steps-unrecoverable")
        _, b = self.refused("enactment-pin-invalid")
        self.assertTrue(self.loop.moved(a["signature"], b["signature"]))
        _, c = self.refused("enactment-pin-invalid")
        self.assertFalse(self.loop.moved(b["signature"], c["signature"]))


if __name__ == "__main__":
    unittest.main()
