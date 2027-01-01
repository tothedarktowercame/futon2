"""Exercise the fragment with a small in-memory fixture and the actual ant keys."""

from collections import Counter
from copy import deepcopy
from html.parser import HTMLParser
import json
from pathlib import Path
import re
import subprocess
import sys
import unittest
from urllib.parse import urlsplit
from xml.etree import ElementTree as ET

import wm_aif_variables_page as page


# Test-only data. The build always reads the separate catalogue file.
FIXTURE = {
    "pins": {"mathlib4": "a" * 40, "futon2": "b" * 40, "futon2a": "c" * 40},
    "sources": [{"key": "PPF", "cite": "A & B"}],
    "variables": [{
        "id": "G", "symbol": "G", "name": "Cost", "says": "Compare <two> scores.",
        "literature": [{"source": "PPF", "where": "§1", "what": "The cost."}],
        "lean": [
            {"file": "DarkTower/AIF/One.lean", "decl": "trial", "what": "Score.", "cites": "PPF"},
            {"file": "DarkTower/AIF/Two.lean", "decl": "law", "what": "Law.", "cites": ""},
        ],
        "r_numbers": ["R5"],
        "a0": {"status": "implemented", "ants": "A cue.",
               "clojure": [{"repo": "futon2", "file": "generic/src/one.clj", "fn": "score", "line": 8}],
               "lean_link": "side-by-side", "lean_link_note": "Compare.",
               "axolotl": "refused", "axolotl_note": "First gap."},
        "a1": {"status": "designed", "lean": [], "note": "The design."},
        "layers": {k: {"status": "fixed", "lean": [], "says": "A fixed value.",
                       "provisional": ["1/4"]} for k in ("L1", "L2", "L3")},
        "gaps": ["A gap."],
    }],
}
ANCHORS = {"R5": "r5.-expected-free-energy"}
ANT_TARGETS = {
    "o": "o", "s": "s", "belief": "Q(s)", "A": "A", "B": "B", "C": "C", "D": "D",
    "E": "E", "F": "F", "G": "G", "G.risk": "G.risk", "G.ambiguity": "G.ambiguity",
    "G.novelty": "G.novelty", "policy-posterior": "Q(π)", "action": "u",
    "precision": "β", "learning-counts": "a",
}


def parse_fragment(data, anchors):
    return ET.fromstring("<root>" + page.fragment(data, anchors) + "</root>")


class BuiltPage(HTMLParser):
    def __init__(self, text):
        super().__init__()
        self.ids = Counter()
        self.feed(text)
        self.close()

    def handle_starttag(self, tag, attrs):
        ident = dict(attrs).get("id")
        if ident:
            self.ids[ident] += 1


class VariablesPageTest(unittest.TestCase):
    def test_tab_bar_and_lazy_frame(self):
        if BUILT:
            section = re.search(r'<section id="wm-variables".*?</section>', BUILT.read_text(), re.S)
            self.assertIsNotNone(section)
            root = ET.fromstring(section[0])
        else:
            root = parse_fragment(FIXTURE, ANCHORS)
        tabs = root.find(".//div[@role='tablist']")
        self.assertIsNotNone(tabs)
        self.assertEqual([tab.text for tab in tabs], ["Variables", "Ant, live"])
        self.assertEqual([tab.get("aria-selected") for tab in tabs], ["true", "false"])
        self.assertEqual(root.find(".//p[@class='ant-link']/a").get("href"), "ants/")
        frame = root.find(".//div[@id='ant-panel']/template/iframe")
        self.assertIsNotNone(frame)
        self.assertEqual(frame.get("src"), "ants/")
        # A hidden iframe still loads. Only a template is inert until its content is cloned.
        self.assertEqual(root.findall(".//iframe"), [frame])

        # Run the emitted script with the DOM operations used by the tab controls.
        # Count actual insertions before the first click and on returning to the tab.
        script = root.find(".//script").text
        setup = """
        const assert = require('node:assert/strict');
        const button = () => ({matches: () => true, setAttribute() {}});
        const [variables, live] = [button(), button()];
        const tabs = {querySelectorAll: () => [variables, live],
                      addEventListener(type, fn) { this[type] = fn; }};
        const template = {content: {cloneNode: () => ({src: 'ants/'})}};
        const inserted = [];
        const panel = {querySelector: sel => sel === 'template' ? template : inserted[0],
                       append: item => inserted.push(item)};
        const nodes = {'.tabs': tabs, '#ant-panel': panel, '#variables-panel': {},
                       '.filters': {addEventListener() {}}, '.ant-link': {}};
        const document = {getElementById: () => ({querySelector: sel => nodes[sel]})};
        const window = {addEventListener() {}}, location = {hash: ''};
        """
        checks = """
        assert.equal(inserted.length, 0);
        tabs.click({target: live});
        assert.equal(inserted[0].src, 'ants/');
        tabs.click({target: variables});
        tabs.click({target: live});
        assert.equal(inserted.length, 1);
        """
        subprocess.run(["node", "-e", setup + script + checks], check=True)

    def test_fragment(self):
        data = deepcopy(FIXTURE)
        term = deepcopy(data["variables"][0])
        term.update(id="G.risk", symbol="risk", gaps=[])
        data["variables"].append(term)
        root = parse_fragment(data, ANCHORS)
        for var in data["variables"]:
            key = var["id"]
            self.assertEqual(len(root.findall(f".//tr[@id='row-{key}']")), 1)
            self.assertEqual(len(root.findall(f".//div[@id='{key}']")), 1)
        self.assertEqual(root.find(".//tr[@id='row-G.risk']").get("class"), "sub")
        self.assertEqual(root.find(".//div[@id='gap-G']/ul/li").text, "A gap.")
        self.assertIsNone(root.find(".//div[@id='gap-G.risk']"))
        self.assertIn("Compare <two> scores.", "".join(root.itertext()))
        items = root.findall(".//tr[@id='row-G']/td[@data-context='lean']//li")
        self.assertEqual([x.find("span").get("class") for x in items], ["mark gold", "mark plain"])
        self.assertIn("PPF", items[0].find("span").text)
        self.assertNotIn("PPF", items[1].find("span").text)
        self.assertEqual(root.find(".//div[@class='filters']").get("hidden"), "hidden")

    def test_all_sources_and_ant_targets(self):
        data = json.loads(page.DATA.read_text())
        root = parse_fragment(data, page.standalone_anchors())
        ids = Counter(node.get("id") for node in root.iter() if node.get("id"))
        self.assertTrue(all(n == 1 for n in ids.values()))
        for key, target in ANT_TARGETS.items():
            card = root.find(f".//div[@id='{target}']")
            self.assertIsNotNone(card, key)
            self.assertIn(key, {node.get("id") for node in card.iter()})
        for var in data["variables"]:
            row = root.find(f".//tr[@id='row-{var['id']}']")
            self.assertIsNotNone(row)
            self.assertEqual(ids[var["id"]], 1)
            for key, entries in [("lean", var["lean"]), ("a1", var["a1"]["lean"]),
                                 *((k, v["lean"]) for k, v in var["layers"].items())]:
                items = row.findall(f"./td[@data-context='{key}']//li")
                self.assertEqual(len(items), len(entries))
                for item, entry in zip(items, entries):
                    link = item.find("a")
                    self.assertEqual(link.find("code").text, entry["decl"])
                    self.assertEqual(link.get("href"), page.BLOB + "/mathlib4/blob/"
                                     + data["pins"]["mathlib4"] + "/" + entry["file"])
                    self.assertEqual(item.find("span").get("class"),
                                     "mark gold" if entry.get("cites") else "mark plain")
            self.assertEqual([li.text for li in root.findall(f".//div[@id='gap-{var['id']}']/ul/li")],
                             var["gaps"])
        for node in root.iter():
            if node.tag == "iframe":
                self.assertEqual(node.get("src"), "ants/")
            else:
                self.assertNotIn("src", node.attrib)
            if href := node.get("href"):
                url = urlsplit(href)
                if url.netloc or url.scheme:
                    self.assertEqual(url.scheme, "https")
                    self.assertEqual(url.netloc, "github.com")
                    self.assertRegex(url.path, r"^/tothedarktowercame/(mathlib4|futon2a?)/blob/[a-f0-9]{40}/")

    def test_supplement_links(self):
        original = '<h2 id="summary">Summary</h2><h2 id="status-by-row">Status</h2>'
        original += '<h2 id="r5.-expected-free-energy">R5. Expected free energy</h2>'
        result = page.supplement_section(original, ANCHORS, FIXTURE)
        self.assertIn('href="#r5.-expected-free-energy">R5</a>', result)
        self.assertIn('<p class="wm-var-back"><b>Variables</b> · <a href="#G">G</a>', result)
        self.assertLess(result.index('id="summary"'), result.index('id="wm-variables"'))
        self.assertLess(result.index('id="wm-variables"'), result.index('id="status-by-row"'))

    def test_built_page(self):
        html = BUILT.read_text() if BUILT else page.fragment(
            json.loads(page.DATA.read_text()), page.standalone_anchors())
        ids = BuiltPage(html).ids
        for key in ANT_TARGETS:
            self.assertEqual(ids[key], 1, key)
        if BUILT:
            self.assertEqual(html.count('<p class="wm-var-back">'), 20)
            for anchor in page.standalone_anchors().values():
                self.assertEqual(ids[anchor], 1, anchor)


BUILT = None
if __name__ == "__main__":
    if "--built" in sys.argv:
        index = sys.argv.index("--built")
        BUILT = Path(sys.argv[index + 1])
        del sys.argv[index:index + 2]
    unittest.main()
