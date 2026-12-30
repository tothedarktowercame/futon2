import json
import os
from pathlib import Path
import subprocess


SCRIPT = Path(__file__).resolve().parents[2] / "scripts" / "wm_click.sh"


def test_task_is_an_unknown_option():
    result = subprocess.run(
        ["bash", str(SCRIPT), "--task", "T-example"],
        capture_output=True, text=True, timeout=5,
    )
    assert result.returncode == 2
    assert result.stderr == "wm_click: unknown argument --task\n"


def test_payload_omits_task_and_preserves_revision_order():
    # Execute just the production assignment, stopping before any transport.
    source = SCRIPT.read_text(encoding="utf-8")
    start = source.index("  payload=$(python3 - ")
    end = source.index("\nPYJSON\n)", start) + len("\nPYJSON\n)")
    result = subprocess.run(
        ["bash", "-eu", "-c", source[start:end] + '\nprintf "%s\\n" "$payload"'],
        env={
            "PATH": os.environ["PATH"],
            "RUNID": "run-example",
            "AUTHOR": "author",
            "REVIEWER": "reviewer",
            "REPAIR": "repair",
            "ISSUING_CALLER": "caller",
            "TASK": "T-example",
            "G_LAW": "canonical-coapply",
            "ASK_SEATS": "a,b",
            "WM_ALIGNED_LEAN_REVISION": "lean",
            "WM_ALIGNED_HAZEL_ENGINE_REVISION": "engine",
            "WM_ALIGNED_HAZEL_ROOMS_REVISION": "rooms",
        },
        capture_output=True, text=True, check=True, timeout=5,
    )
    payload = json.loads(result.stdout)
    assert "task" not in payload
    assert payload["g-law"] == "canonical-coapply"
    assert payload["interpretation-seats"] == ["a", "b"]
    assert payload["aligned-authority"] == {
        "lean-revision": "lean",
        "hazel-engine-revision": "engine",
        "hazel-rooms-revision": "rooms",
    }
