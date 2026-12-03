#!/usr/bin/env python3
"""Saved-pilot acceptance checks for READINGS=2; sends no Agency jobs."""
import importlib.util, json, os, shutil, subprocess, tempfile
from pathlib import Path

HERE = Path(__file__).resolve().parent
PILOT = Path("/tmp/c27/general/pilot")
TARGETS = ["M-inbox-zero-claim-lifecycle", "M-pheromone-field"]

spec = importlib.util.spec_from_file_location("driver", HERE / "run.py")
driver = importlib.util.module_from_spec(spec); spec.loader.exec_module(driver)
split_spec = importlib.util.spec_from_file_location("split_test", HERE / "test_split.py")
split_test = importlib.util.module_from_spec(split_spec); split_spec.loader.exec_module(split_test)

def run_clj(work, phase, readings):
    env = dict(os.environ, WORK=str(work), PHASE=phase, CHUNK="8", READINGS=str(readings),
               LIBRARY_COMMIT="saved-test", MANIFEST_DIR=str(work / "manifests"),
               PROPOSALS_DIR=str(work / "proposals"))
    subprocess.run(["clojure", "-M", str(HERE / "general.clj")], cwd=HERE.parents[3],
                   env=env, check=True, capture_output=True, text=True)

def parsed(path): return split_test.parsed(path)
def edn(path):
    code = "(require '[clojure.edn :as e] '[cheshire.core :as j]) (print (j/generate-string (e/read-string (slurp %s))))" % json.dumps(str(path))
    out = subprocess.run(["clojure", "-M", "-e", code], cwd=HERE.parents[3],
                         check=True, capture_output=True, text=True)
    return json.loads(out.stdout)

def fabricate_stage(work, target, n, original):
    prompts = list((work / target).glob(f"prompt{n}-*.md"))
    if prompts:
        split_test.write_chunks(work, target, n, original)
        for p in prompts:
            k = p.stem.rsplit("-", 1)[1]
            shutil.copyfile(work / target / f"raw{n}-{k}.txt", work / target / f"raw{n}b-{k}.txt")
            source_job = work / target / f"job{n}.json"
            shutil.copyfile(source_job, work / target / f"job{n}-{k}.json")
            shutil.copyfile(source_job, work / target / f"job{n}b-{k}.json")
        assert driver.merge_chunk_replies(str(work), target, n)
        assert driver.merge_chunk_replies(str(work), target, n, "b")
    else:
        shutil.copyfile(work / target / f"raw{n}.txt", work / target / f"raw{n}b.txt")
        shutil.copyfile(work / target / f"job{n}.json", work / target / f"job{n}b.json")

def main():
  with tempfile.TemporaryDirectory(prefix="two-readers-") as tmp:
    work = Path(tmp) / "pilot"; work.mkdir()
    sample = [m for m in json.load(open(PILOT / "sample.json")) if m["target"] in TARGETS]
    (work / "sample.json").write_text(json.dumps(sample))
    originals = {}
    for target in TARGETS:
        shutil.copytree(PILOT / target, work / target)
        originals[target] = {n: parsed(work / target / f"raw{n}.txt") for n in (1, 2)}

    run_clj(work, "prompts1", 2)
    for target in TARGETS: fabricate_stage(work, target, 1, originals[target][1])
    run_clj(work, "prompts2", 2)
    for target in TARGETS: fabricate_stage(work, target, 2, originals[target][2])
    run_clj(work, "final", 2)
    agreements = {t: edn(work / t / "agreement.edn") for t in TARGETS}
    assert all(r["a"] == r["b"] for a in agreements.values() for r in a["recruits"])
    assert all(r["thin-a"] == r["thin-b"] for a in agreements.values() for r in a["rows"])
    print("identical readings: recruits and thin flags agree (chunked + unchunked)")

    target = next(t for t in TARGETS if originals[t][2]["wants"] and originals[t][2]["wants"][0].get("recruited"))
    changed = json.loads(json.dumps(originals[target][2])); recruit = changed["wants"][0]["recruited"][0]
    recruit["judgement"] = "weak" if recruit.get("judgement") != "weak" else "strong"
    (work / target / "raw2b.txt").write_text(json.dumps(changed)); run_clj(work, "final", 2)
    changed_agreement = edn(work / target / "agreement.edn")
    assert sum(r["a"] != r["b"] for r in changed_agreement["recruits"]) == 1
    print("strength mutation: exactly one recruit differs")

    removed = json.loads(json.dumps(originals[target][2])); gone = removed["wants"][0]["recruited"].pop(0)
    (work / target / "raw2b.txt").write_text(json.dumps(removed)); run_clj(work, "final", 2)
    removed_agreement = edn(work / target / "agreement.edn")
    assert any(r["pattern"] == gone["pattern"] and r["b"] is None for r in removed_agreement["recruits"])
    print("removed recruit: retained in comparison with b=nil")

    import queue
    q = queue.Queue(); q.put("X"); q.put("Y")
    chosen = driver.choose_seat(q, "X", ["X", "Y"]); assert chosen == "Y"; q.put(chosen)
    one = queue.Queue(); one.put("X"); assert driver.choose_seat(one, "X", ["X"]) is None
    # Y is busy when the second reading asks and comes free a moment later: wait, do not fail.
    import threading
    busy = queue.Queue(); busy.put("X")
    threading.Timer(0.3, lambda: busy.put("Y")).start()
    assert driver.choose_seat(busy, "X", ["X", "Y"], wait=0.1) == "Y"
    assert busy.get_nowait() == "X"
    print("seat choice: excludes X, chooses Y; waits for a busy Y; one-seat case refuses")

    # READINGS=1 executes the original branch only: no agreement artifacts are produced.
    one_work = Path(tmp) / "one"; shutil.copytree(PILOT, one_work)
    (one_work / "sample.json").write_text(json.dumps(sample))
    run_clj(one_work, "final", 1)
    assert not any((one_work / t / "agreement.edn").exists() for t in TARGETS)
    print("READINGS=1: original final path only (byte comparison is timestamp-nondeterministic)")

if __name__ == "__main__": main()
