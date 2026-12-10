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


if __name__ == "__main__":
    unittest.main()
