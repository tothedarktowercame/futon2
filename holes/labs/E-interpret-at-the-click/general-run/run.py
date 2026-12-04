#!/usr/bin/env python3
"""Drive the recruiting step over a sample of missions. Stages are resumable:
a target whose raw reply is on disk is not sent again.
  run.py WORK concern|statements|search|judgement|tests   (prompts and final are general.clj phases)"""
import json, os, subprocess, sys, time, urllib.request, concurrent.futures as cf, queue, glob, re
WORK = STAGE = None
SEATS = os.environ.get("SEATS", "zai-1,zai-2,zai-3,zai-17,zai-21,zai-22").split(",")
# The driver polls each job itself. Sending as the owner's own id makes Agency
# bell the owner back once per job (hundreds of turns on a full run), so the
# default sender is a caller id that is not on the roster.
SENDER = os.environ.get("SENDER", "claude-27-general-run")
MAXP = int(os.environ.get("MAX_PROMPT_BYTES", "400000"))
sample = []
RETRIES = int(os.environ.get("RETRIES", "3"))
READINGS = int(os.environ.get("READINGS", "1"))
MODE = "brief"
seats = queue.Queue(); [seats.put(s) for s in SEATS]
def job(jid):
    return json.load(urllib.request.urlopen(f"http://localhost:7070/api/alpha/invoke/jobs/{jid}", timeout=30))["job"]
def answers_prompt(reply, prompt_path):
    """True unless none of the reply's quotes is in the prompt it was sent for. A reply for
    another mission matches none; a reply for this one with careless quoting matches some
    (M-peeragogy-rewrite, 5 of 12, was refused four times under the earlier half-way bar),
    and the statement check drops its non-verbatim statements later."""
    import re
    def unescape(q):
        # a reply quoting LaTeX may carry a bare backslash (\R, \frac) that is not a JSON
        # escape; that is the decoder's business to refuse, not a reason to crash here
        try: return json.loads('"' + q + '"')
        except ValueError: return q
    quotes = [unescape(q) for q in re.findall(r'"quote"\s*:\s*"((?:[^"\\]|\\.)*)"', reply)]
    if not quotes: return True
    norm = lambda t: " ".join(t.split())
    prompt = open(prompt_path).read()
    by_file = re.search(r"(?m)^MISSION FILE \(READ IT YOURSELF\): (.+)$", prompt)
    if by_file: prompt = open(by_file.group(1).strip()).read()   # the seat read the mission from disk
    text = norm(re.sub(r"(?m)^\d+: ?", "", prompt))  # the prompt numbers the mission's lines
    return any(norm(q) in text for q in quotes)
def wm_decode(text, key):
    """(object, None) when TEXT holds one JSON object with a list under KEY, else (None, error).
    The decoding is futon2.aif.handoff-contract/response-json-object, the rule the War Machine
    click uses for every seat reply, run through babashka; the error is what the one
    format-correction round quotes back to the seat."""
    # A reply that is one JSON object from first character to last is taken as it stands.
    # The War Machine's rule looks for Markdown fences first, and a quote of mission text that
    # itself holds two fence marks is read as a fence (M-pattern-inference-engine, 2026-12-03:
    # a valid object was refused twice, "Expected exactly one JSON object").
    try:
        whole = json.loads(text.strip())
        if isinstance(whole, dict):
            if not isinstance(whole.get(key), list): return None, f'the JSON object has no "{key}" array'
            return whole, None
    except ValueError: pass
    here = os.path.dirname(os.path.abspath(__file__))
    out = subprocess.run(["bb", "-cp", os.path.expanduser("~/code/futon2/src"), os.path.join(here, "decode.clj")],
                         input=text, capture_output=True, text=True)
    try: r = json.loads(out.stdout)
    except ValueError: return None, "decoder did not run: " + (out.stderr or out.stdout)[-200:]
    if not r.get("ok"): return None, r.get("error") or "not one JSON object"
    v = r["object"]
    if not isinstance(v.get(key), list): return None, f'the JSON object has no "{key}" array'
    return v, None

def has_tests(text):
    return wm_decode(text, "tests")[0] is not None

def chunk_paths(target, n):
    """Numbered prompts in numeric order; empty means the legacy single prompt."""
    paths = glob.glob(f"{WORK}/{target}/prompt{n}-*.md")
    return sorted(paths, key=lambda p: int(re.search(r"-(\d+)\.md$", p).group(1)))

def parse_reply(path):
    value, error = wm_decode(open(path).read(), "wants")
    if value is None:
        raise ValueError(error)
    return value

def stage_stem(n, reading=""):
    return f"{n}{reading}"

def choose_seat(seat_queue, excluded=None, configured=None, wait=5):
    """Take a seat other than EXCLUDED, waiting for one to come free. None only when no
    configured seat differs from EXCLUDED. A first version looked once at the seats free at
    that moment, so a second reading failed whenever the only free seat was the first
    reader's and the others were busy."""
    configured = SEATS if configured is None else configured
    if excluded is not None and not any(s != excluded for s in configured):
        return None
    while True:
        seat = seat_queue.get()
        if seat != excluded:
            return seat
        seat_queue.put(seat); time.sleep(wait)

def merge_chunk_replies(work, target, n, reading=""):
    """All-or-nothing merge for one numbered prompt family; never sends jobs."""
    global WORK
    old_work, WORK = WORK, work
    try:
        prompts = chunk_paths(target, n)
        if not prompts:
            return True
        d = f"{work}/{target}"
        missing, bad, wants = [], [], []
        for prompt in prompts:
            k = int(re.search(r"-(\d+)\.md$", prompt).group(1))
            raw = f"{d}/raw{stage_stem(n, reading)}-{k}.txt"
            if not os.path.exists(raw):
                missing.append(k); continue
            try: wants.extend(parse_reply(raw)["wants"])
            except (ValueError, json.JSONDecodeError) as e:
                bad.append({"chunk": k, "error": str(e)})
        stem = stage_stem(n, reading)
        merged, fail = f"{d}/raw{stem}.txt", f"{d}/fail{stem}.json"
        if missing or bad:
            if os.path.exists(merged): os.unlink(merged)
            json.dump({"reason": "chunk-merge-incomplete", "missing-chunks": missing,
                       "unparseable-chunks": bad}, open(fail, "w"))
            return False
        wants.sort(key=lambda want: want.get("row", -1))
        json.dump({"wants": wants}, open(merged, "w"), ensure_ascii=False)
        if os.path.exists(fail): os.unlink(fail)
        return True
    finally:
        WORK = old_work

def send(target, n, k=None, reading=""):
    d = f"{WORK}/{target}"; suffix = f"-{k}" if k is not None else ""
    stem = stage_stem(n, reading)
    prompt, raw, meta = (f"{d}/prompt{n}{suffix}.md", f"{d}/raw{stem}{suffix}.txt",
                         f"{d}/job{stem}{suffix}.json")
    if os.path.exists(raw): return target, "have"
    if not os.path.exists(prompt): return target, "no-prompt"
    size = os.path.getsize(prompt)
    if size > MAXP:
        json.dump({"skipped": "prompt-too-large", "bytes": size}, open(f"{d}/skip{stem}{suffix}.json", "w")); return target, "too-large"
    first_meta = f"{d}/job{n}{suffix}.json"
    excluded = None
    if reading == "b" and os.path.exists(first_meta):
        excluded = json.load(open(first_meta)).get("seat")
    seat = choose_seat(seats, excluded)
    if seat is None:
        json.dump({"reason": "no-distinct-reader", "first-seat": excluded},
                  open(f"{d}/fail{stem}{suffix}.json", "w"))
        return target, "no-distinct-reader"
    try:
        # Two budgets, as in handoff/contact-with-format-correction: a reply that completes
        # but does not decode gets ONE format correction, sent to the same seat with the parser
        # error; transport failures (rate limit, failed job) have their own retries.
        attempt, pending, corrected, last = -1, None, False, "no-attempt"
        while True:
            if pending is None: attempt += 1
            if attempt > RETRIES: break
            fix, pending = pending, None
            if attempt and fix is None: time.sleep(90 * attempt)
            body = open(prompt).read()
            if fix is not None:
                body += ("\n\nFORMAT CORRECTION (one round only): the previous response did not parse: "
                         + fix + ". Return one valid JSON object with the same content, as the whole of your reply.\n")
            answer = f"{d}/answer{stem}{suffix}.json"
            by_file = "\nMISSION FILE (READ IT YOURSELF): " in body
            mode = "work" if by_file else MODE
            if by_file:
                body += (f"\n\nDELIVERY: write the JSON object, and nothing else, to the file {answer} . "
                         "Do not bell or whistle anyone with it. Your reply to this job can be one line saying the file is written.\n")
            if n == 3:
                # Work-mode seats have answered by belling the owner and leaving a prose
                # summary as the job result, so the answer is asked for as a file.
                body += (f"\n\nDELIVERY: write the JSON object, and nothing else, to the file {answer} . "
                         "Do not bell or whistle anyone with it. Your reply to this job can be one line saying the file is written.\n")
            out = subprocess.run(["python3", "scripts/agency_send.py", "--from", SENDER, "--to", seat, "--kind", "bell", "--mode", mode],
                                 input=body, capture_output=True, text=True, cwd=os.path.expanduser("~/code/futon3c"))
            line = [l for l in out.stdout.splitlines() if '"job-id"' in l]
            if not line:
                json.dump({"seat": seat, "error": (out.stdout + out.stderr)[-400:]}, open(f"{d}/fail{stem}{suffix}.json", "w")); return target, "send-failed"
            jid = json.loads(line[-1])["job-id"]; t0 = time.time()
            while time.time() - t0 < 1500:
                time.sleep(15)
                try: j = job(jid)
                except Exception: continue
                if j.get("state") in ("done", "failed", "error", "cancelled"):
                    json.dump({"seat": seat, "job-id": jid, "state": j.get("state"), "seconds": round(time.time() - t0)}, open(meta, "w"))
                    if j.get("state") == "done" and isinstance(j.get("result"), str):
                        if n in (1, "C") and not answers_prompt(open(answer).read() if by_file and os.path.exists(answer) else j["result"], prompt):
                            # A seat can answer an earlier prompt left in its session by a failed job.
                            open(f"{d}/raw{stem}{suffix}-mismatch-{attempt}.txt", "w").write(j["result"]); last = "reply-for-another-prompt"; break
                        if n == 3:
                            text = open(answer).read() if os.path.exists(answer) else j["result"]
                            error = wm_decode(text, "tests")[1]
                            if error:
                                open(f"{d}/raw{stem}{suffix}-noparse-{attempt}{'c' if fix is not None else ''}.txt", "w").write(j["result"])
                                if corrected: return target, "no-parseable-answer"
                                pending, corrected, last = error, True, "no-parseable-answer"; break
                            open(raw, "w").write(text); return target, "done"
                        result = open(answer).read() if by_file and os.path.exists(answer) else j["result"]
                        if n in (1, 2) and '"wants"' not in result:
                            # A seat whose reply was too long for the job result has saved the JSON
                            # to a file and named it in the reply; read that file.
                            for named in re.findall(r"(/[\w./-]+\.json)", result):
                                if os.path.exists(named) and '"wants"' in open(named).read():
                                    result = open(named).read(); break
                        if n in (1, 2, "C"):
                            # Seats have also belled the JSON to the owner and left prose as the job result.
                            error = wm_decode(result, "statements" if n == "C" else "wants")[1]
                            if error:
                                open(f"{d}/raw{stem}{suffix}-noparse-{attempt}{'c' if fix is not None else ''}.txt", "w").write(result)
                                if corrected: return target, "no-parseable-answer"
                                pending, corrected, last = error, True, "no-parseable-answer"; break
                        open(raw, "w").write(result); return target, "done"
                    last = "job-" + str(j.get("state")); break
            else:
                json.dump({"seat": seat, "job-id": jid, "state": "timeout"}, open(meta, "w")); return target, "timeout"
        return target, last
    finally:
        seats.put(seat)
def main():
 global WORK, STAGE, sample
 WORK, STAGE = sys.argv[1], sys.argv[2]
 sample = json.load(open(f"{WORK}/sample.json"))
 if STAGE in ("concern", "statements", "judgement", "tests"):
    global MODE
    n = {"concern": "C", "statements": 1, "judgement": 2, "tests": 3}[STAGE]
    if n == 3: MODE = "work"   # the test reader has to open files in the repositories
    tasks = []
    for m in sample:
        prompts = chunk_paths(m["target"], n)
        if prompts:
            tasks.extend((m["target"], n, int(re.search(r"-(\d+)\.md$", p).group(1)))
                         for p in prompts)
        else: tasks.append((m["target"], n, None))
    with cf.ThreadPoolExecutor(len(SEATS)) as ex:
        res = list(ex.map(lambda args: send(*args), tasks))
    if READINGS == 2 and n in (1, 2):
        with cf.ThreadPoolExecutor(len(SEATS)) as ex:
            res.extend(ex.map(lambda args: send(*args, reading="b"), tasks))
    for m in sample:
        # test replies are checked one cascade at a time; there is nothing to merge
        if n != 3 and chunk_paths(m["target"], n):
            if not merge_chunk_replies(WORK, m["target"], n):
                res.append((m["target"], "merge-failed"))
            if READINGS == 2 and not merge_chunk_replies(WORK, m["target"], n, "b"):
                res.append((m["target"], "merge-b-failed"))
    from collections import Counter; print(STAGE, dict(Counter(r for _, r in res)))
 elif STAGE == "search":
    top = int(os.environ.get("TOP", "5")); allq = []; per = {}
    for m in sample:
        paths = [f"{WORK}/{m['target']}/raw1.txt"]
        if READINGS == 2: paths.append(f"{WORK}/{m['target']}/raw1b.txt")
        if not all(os.path.exists(p) for p in paths): continue
        readings = []
        try:
            for p in paths:
                s = open(p).read(); readings.append(json.loads(s[s.index("{"): s.rindex("}") + 1]))
        except Exception: continue
        qs = []
        for d in readings:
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

if __name__ == "__main__":
    main()
