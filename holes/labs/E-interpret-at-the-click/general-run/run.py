#!/usr/bin/env python3
"""Drive the recruiting step over a sample of missions. Stages are resumable:
a target whose raw reply is on disk is not sent again.
  run.py WORK statements|search|judgement   (prompts and final are general.clj phases)"""
import json, os, subprocess, sys, time, urllib.request, concurrent.futures as cf, threading, queue
WORK, STAGE = sys.argv[1], sys.argv[2]
SEATS = os.environ.get("SEATS", "zai-1,zai-2,zai-3,zai-17,zai-21,zai-22").split(",")
# The driver polls each job itself. Sending as the owner's own id makes Agency
# bell the owner back once per job (hundreds of turns on a full run), so the
# default sender is a caller id that is not on the roster.
SENDER = os.environ.get("SENDER", "claude-27-general-run")
MAXP = int(os.environ.get("MAX_PROMPT_BYTES", "400000"))
sample = json.load(open(f"{WORK}/sample.json"))
RETRIES = int(os.environ.get("RETRIES", "3"))
seats = queue.Queue(); [seats.put(s) for s in SEATS]
def job(jid):
    return json.load(urllib.request.urlopen(f"http://localhost:7070/api/alpha/invoke/jobs/{jid}", timeout=30))["job"]
def answers_prompt(reply, prompt_path):
    """True unless the reply's quotes are mostly absent from the prompt it was sent for."""
    import re
    quotes = [json.loads('"' + q + '"') for q in re.findall(r'"quote"\s*:\s*"((?:[^"\\]|\\.)*)"', reply)]
    if not quotes: return True
    norm = lambda t: " ".join(t.split())
    text = norm(re.sub(r"(?m)^\d+: ?", "", open(prompt_path).read()))  # the prompt numbers the mission's lines
    return sum(norm(q) in text for q in quotes) * 2 >= len(quotes)
def send(target, n):
    d = f"{WORK}/{target}"; prompt, raw, meta = f"{d}/prompt{n}.md", f"{d}/raw{n}.txt", f"{d}/job{n}.json"
    if os.path.exists(raw): return target, "have"
    if not os.path.exists(prompt): return target, "no-prompt"
    size = os.path.getsize(prompt)
    if size > MAXP:
        json.dump({"skipped": "prompt-too-large", "bytes": size}, open(f"{d}/skip{n}.json", "w")); return target, "too-large"
    seat = seats.get()
    try:
        for attempt in range(RETRIES + 1):
            if attempt: time.sleep(90 * attempt)
            out = subprocess.run(["python3", "scripts/agency_send.py", "--from", SENDER, "--to", seat, "--kind", "bell", "--mode", "brief"],
                                 stdin=open(prompt), capture_output=True, text=True, cwd=os.path.expanduser("~/code/futon3c"))
            line = [l for l in out.stdout.splitlines() if '"job-id"' in l]
            if not line:
                json.dump({"seat": seat, "error": (out.stdout + out.stderr)[-400:]}, open(f"{d}/fail{n}.json", "w")); return target, "send-failed"
            jid = json.loads(line[-1])["job-id"]; t0 = time.time()
            while time.time() - t0 < 1500:
                time.sleep(15)
                try: j = job(jid)
                except Exception: continue
                if j.get("state") in ("done", "failed", "error", "cancelled"):
                    json.dump({"seat": seat, "job-id": jid, "state": j.get("state"), "seconds": round(time.time() - t0)}, open(meta, "w"))
                    if j.get("state") == "done" and isinstance(j.get("result"), str):
                        if n == 1 and not answers_prompt(j["result"], prompt):
                            # A seat can answer an earlier prompt left in its session by a failed job.
                            open(f"{d}/raw{n}-mismatch-{attempt}.txt", "w").write(j["result"]); last = "reply-for-another-prompt"; break
                        open(raw, "w").write(j["result"]); return target, "done"
                    last = "job-" + str(j.get("state")); break
            else:
                json.dump({"seat": seat, "job-id": jid, "state": "timeout"}, open(meta, "w")); return target, "timeout"
        return target, last
    finally:
        seats.put(seat)
if STAGE in ("statements", "judgement"):
    n = 1 if STAGE == "statements" else 2
    with cf.ThreadPoolExecutor(len(SEATS)) as ex:
        res = list(ex.map(lambda m: send(m["target"], n), sample))
    from collections import Counter; print(STAGE, dict(Counter(r for _, r in res)))
elif STAGE == "search":
    top = int(os.environ.get("TOP", "5")); allq = []; per = {}
    for m in sample:
        p = f"{WORK}/{m['target']}/raw1.txt"
        if not os.path.exists(p): continue
        s = open(p).read()
        try: d = json.loads(s[s.index("{"): s.rindex("}") + 1])
        except Exception: continue
        qs = []
        for w in d.get("wants", []) if isinstance(d, dict) else []:
            for k in ("why-open", "why-close"):
                st = w.get(k) if isinstance(w, dict) else None
                if isinstance(st, dict):
                    qs += [st[f] for f in ("text", "general") if isinstance(st.get(f), str) and st[f].strip()]
        per[m["target"]] = list(dict.fromkeys(qs)); allq += per[m["target"]]
    allq = list(dict.fromkeys(allq))
    out = subprocess.run([os.path.expanduser("~/code/futon3a/.venv/bin/python3"), "scripts/because_search.py", "--library", os.path.expanduser("~/code/futon3/library"),
                          "--proposals", os.path.expanduser("~/.emacs-graph/session-turn-analysis"), "--proposals", os.path.expanduser("~/storage/wm-proposals"),
                          "--cache", os.path.expanduser("~/storage/wm-because-index")],
                         input=json.dumps({"queries": allq, "top": top, "per-pool": True}), capture_output=True, text=True, cwd=os.path.expanduser("~/code/futon2"))
    r = json.loads(out.stdout); by = dict(zip(allq, r["results"]))
    for t, qs in per.items():
        json.dump({"queries": qs}, open(f"{WORK}/{t}/req.json", "w"), ensure_ascii=False)
        json.dump({"results": [by[q] for q in qs]}, open(f"{WORK}/{t}/res.json", "w"), ensure_ascii=False)
    print("search", len(per), "missions", len(allq), "queries", r["pools"])
