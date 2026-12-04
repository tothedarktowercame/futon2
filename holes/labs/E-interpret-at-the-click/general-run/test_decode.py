"""The driver decodes replies with the War Machine's decoder. python3 test_decode.py"""
import importlib.util, os, sys
os.environ.setdefault("WORK", "/tmp")
spec = importlib.util.spec_from_file_location("driver", os.path.join(os.path.dirname(os.path.abspath(__file__)), "run.py"))
driver = importlib.util.module_from_spec(spec); sys.argv = ["run.py", "/tmp", "none"]; spec.loader.exec_module(driver)
ok = lambda t, k="wants": driver.wm_decode(t, k)
assert ok('{"wants": [{"row": 1}]}')[0] == {"wants": [{"row": 1}]}
assert ok('Done. Here it is:\n{"wants": []}\nThanks.')[0] == {"wants": []}                 # prose around one object
assert ok('Reply:\n```json\n{"wants": [1]}\n```\nwritten.')[0] == {"wants": [1]}            # one fence
v, e = ok('{"wants": [{"row": 12, "why-open": {"text": "x"}]}')                            # the brace-short reply of 2026-12-03
assert v is None and e and "did not run" not in e, e
assert ok('{"wants": []} and also {"wants": [1]}')[0] is None                              # two objects: not guessed between
assert ok('Delivered. The answer was belled to claude-27.')[0] is None                     # prose alone
assert ok('{"tests": []}')[1] == 'the JSON object has no "wants" array'
assert ok('{"tests": []}', "tests")[0] == {"tests": []}
assert ok('{"statements": []}', "statements")[0] == {"statements": []}
fenced_quote = '{"wants": [\n{"row": 1, "quote": "```\\nGiven:"},\n{"row": 2, "quote": "x\\n```"}]}'  # fence marks inside two quotes
assert ok(fenced_quote)[0]["wants"][1]["row"] == 2, ok(fenced_quote)
import tempfile
with tempfile.NamedTemporaryFile("w", suffix=".md") as prompt:
    prompt.write('MISSION TEXT (1-BASED LINE NUMBERS):\n12: the quoted concern evidence')
    prompt.flush()
    assert driver.answers_prompt('{"statements":[{"quote":"the quoted concern evidence"}]}', prompt.name)
print("decoder: object, prose-wrapped, fenced accepted; brace-short, two objects, prose, wrong key refused with an error")
