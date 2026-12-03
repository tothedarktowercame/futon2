#!/usr/bin/env python3
"""Saved-file acceptance test for general-run prompt splitting; sends nothing."""
import importlib.util
import json
import os
import re
import shutil
import subprocess
import tempfile
from pathlib import Path

HERE = Path(__file__).resolve().parent
PILOT = Path("/tmp/c27/general/pilot")
LARGE = "M-apm-capability-ratchet"
SMALL = "M-pheromone-field"

spec = importlib.util.spec_from_file_location("general_run", HERE / "run.py")
driver = importlib.util.module_from_spec(spec)
spec.loader.exec_module(driver)

def parsed(path):
    text = Path(path).read_text()
    try: return json.loads(text)
    except json.JSONDecodeError: return json.loads(text[text.index("{"):text.rindex("}") + 1])

def prompt_rows(path, marker):
    text = Path(path).read_text().split(marker, 1)[1]
    starts = [i for i in (text.find("["), text.find("{")) if i >= 0]
    value, _ = json.JSONDecoder().raw_decode(text[min(starts):])
    wants = value.get("wants", []) if isinstance(value, dict) else value
    return [w.get("line", w.get("row")) for w in wants]

def run_clj(work, phase):
    env = dict(os.environ, WORK=str(work), PHASE=phase, CHUNK="8",
               LIBRARY_COMMIT="saved-test")
    subprocess.run(["clojure", "-M", str(HERE / "general.clj")], check=True,
                   cwd=HERE.parents[3], env=env, capture_output=True, text=True)

def write_chunks(work, target, n, original):
    rows_by_chunk = []
    marker = "OPEN ACCEPTANCE ROWS (JSON):" if n == 1 else "RECRUITMENT INPUTS (JSON):"
    for prompt in sorted((work / target).glob(f"prompt{n}-*.md"),
                         key=lambda p: int(p.stem.rsplit("-", 1)[1])):
        rows = prompt_rows(prompt, marker)
        rows_by_chunk.append(rows)
        wants = [w for w in original["wants"] if w["row"] in set(rows)]
        k = prompt.stem.rsplit("-", 1)[1]
        (work / target / f"raw{n}-{k}.txt").write_text(json.dumps({"wants": wants}))
    return rows_by_chunk

def main():
    with tempfile.TemporaryDirectory(prefix="general-split-") as tmp:
        work = Path(tmp) / "pilot"
        shutil.copytree(PILOT, work)
        original1 = parsed(work / LARGE / "raw1.txt")
        original2 = parsed(work / LARGE / "raw2.txt")

        run_clj(work, "prompts1")
        p1 = sorted((work / LARGE).glob("prompt1-*.md"))
        rows1 = [prompt_rows(p, "OPEN ACCEPTANCE ROWS (JSON):") for p in p1]
        assert len(p1) == 4 and [len(x) for x in rows1] == [8, 8, 8, 3]
        assert sorted(r for rows in rows1 for r in rows) == sorted(w["row"] for w in original1["wants"])
        assert (work / SMALL / "prompt1.md").exists()
        assert not list((work / SMALL).glob("prompt1-*.md"))
        print("prompts1: large=4 chunks [8,8,8,3], small=single")

        write_chunks(work, LARGE, 1, original1)
        assert driver.merge_chunk_replies(str(work), LARGE, 1)
        assert [w["row"] for w in parsed(work / LARGE / "raw1.txt")["wants"]] == [w["row"] for w in original1["wants"]]
        missing = work / LARGE / "raw1-4.txt"
        saved = missing.read_text(); missing.unlink()
        assert not driver.merge_chunk_replies(str(work), LARGE, 1)
        assert not (work / LARGE / "raw1.txt").exists()
        assert parsed(work / LARGE / "fail1.json")["missing-chunks"] == [4]
        missing.write_text(saved)
        assert driver.merge_chunk_replies(str(work), LARGE, 1)
        print("merge1: order preserved; missing chunk 4 refused and named")

        run_clj(work, "prompts2")
        p2 = sorted((work / LARGE).glob("prompt2-*.md"))
        rows2 = [prompt_rows(p, "RECRUITMENT INPUTS (JSON):") for p in p2]
        assert len(p2) == 4 and rows2 == rows1
        print("prompts2: 4 prompts, each contains only its own rows")

        write_chunks(work, LARGE, 2, original2)
        assert driver.merge_chunk_replies(str(work), LARGE, 2)
        assert [w["row"] for w in parsed(work / LARGE / "raw2.txt")["wants"]] == [w["row"] for w in original2["wants"]]
        missing = work / LARGE / "raw2-2.txt"
        missing.unlink()
        assert not driver.merge_chunk_replies(str(work), LARGE, 2)
        assert not (work / LARGE / "raw2.txt").exists()
        assert parsed(work / LARGE / "fail2.json")["missing-chunks"] == [2]
        print("merge2: order preserved; missing chunk 2 refused and named")

if __name__ == "__main__":
    main()
