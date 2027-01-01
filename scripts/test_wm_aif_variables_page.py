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


FIXTURE_TURNS = json.loads(
    (Path(__file__).parent / "fixtures/wm-ants-turn.json").read_text())
# One row of the real board feed (provenance inside), so the page is driven by the
# shapes the feed sends, not only by a hand-made fixture.
LIVE_TURN = json.loads(
    (Path(__file__).parent / "fixtures/wm-ants-turn-live.json").read_text())


def node_harness(variable_ids):
    """Stub DOM for driving the page script under node.

    Elements live in a registry keyed by id; the mount div and tabs record
    listeners so tests can fire synthetic clicks and CustomEvents."""
    return """
const assert = require('node:assert/strict');
const registry = {};
const scrolls = [];
let cloneCount = 0;
function mkEl(id) {
  const classSet = new Set();
  const el = {id, hidden: false, innerHTML: '', textContent: '', dataset: {},
    listeners: {}, tabIndex: 0, attrs: {},
    addEventListener(type, fn) { (this.listeners[type] = this.listeners[type] || []).push(fn); },
    fire(type, event) { for (const fn of this.listeners[type] || []) fn(event); },
    matches() { return true; },
    setAttribute(k, v) { this.attrs[k] = v; },
    getAttribute(k) { return this.attrs[k]; },
    removeAttribute(k) { delete this.attrs[k]; },
    append(...nodes) { (this.children = this.children || []).push(...nodes); },
    replaceChildren() { this.children = []; },
    classList: {add: c => classSet.add(c), remove: c => classSet.delete(c),
      toggle: (c, on) => { if (on) classSet.add(c); else classSet.delete(c); },
      contains: c => classSet.has(c)},
    closest() { return null; },
    querySelector() { return null; },
    querySelectorAll() { return []; },
    scrollIntoView() { scrolls.push(this.id); }};
  registry[id] = el;
  return el;
}
// A shallow stand-in for a deep DOM clone: copies text and traces its source.
function mkClone(source) {
  const clone = mkEl('clone-' + (cloneCount++));
  clone.textContent = source.textContent;
  clone.innerHTML = source.innerHTML;
  clone.cloneSource = source.id;
  return clone;
}
const buttons = ['variables-tab', 'grid-tab', 'ant-tab'].map(id => {
  const b = mkEl(id);
  b.attrs = {'aria-controls': id.replace('-tab', '-panel')};
  return b;
});
const tabs = mkEl('tabs-bar');
tabs.querySelectorAll = () => buttons;
const mountDiv = mkEl('mount');
const antPanel = mkEl('ant-panel');
antPanel.querySelector = sel => sel === '.ants-mount' ? mountDiv : null;
const variablesPanel = mkEl('variables-panel');
variablesPanel.contains = () => true;
const gridPanel = mkEl('grid-panel');
const heading = mkEl('turn-heading');
heading.hidden = true;
const IDS = """ + json.dumps(variable_ids, ensure_ascii=False) + """;
for (const id of IDS) {
  mkEl('turn-a0-' + id); mkEl('turn-grid-' + id);
  mkEl('row-' + id); mkEl('grow-' + id);
}
const headsUp = mkEl('heads-up');
headsUp.hidden = true;
// Cards for the two variables the heads-up tests click. Each card sits in a row
// with an A0 details cell holding a this-turn line, like the real table.
function mkCard(id, text) {
  const row = registry['row-' + id] || mkEl('row-' + id);
  const details = mkEl('a0-details-' + id);
  const card = mkEl(id);
  card.textContent = text;
  card.closest = sel => sel === '.card' ? card : row;
  row.querySelector = sel => sel.includes('details') ? details : null;
  card.cloneNode = () => mkClone(card);
  const turn = mkEl('a0-turn-' + id);
  details.querySelector = sel => sel === '.turn' ? turn : null;
  details.cloneNode = () => {
    const clone = mkClone(details);
    const turnClone = mkClone(turn);
    clone.querySelector = sel => sel === '.turn' ? turnClone : null;
    return clone;
  };
  mkEl('turn-hud-' + id);
  return {card, row, details, turn};
}
const {card: cardG, row: cardRowG, details: a0details} =
  mkCard('G', 'G Cost Compare <two> scores.');
mkCard('β', 'β Precision Precision weight.');
const filters = mkEl('filters');
const antLink = mkEl('ant-link');
const nodes = {'.tabs': tabs, '.filters': filters, '.ant-link': antLink};
const section = mkEl('wm-variables');
section.querySelector = sel => nodes[sel];
const document = {
  getElementById: id => registry[id],
  createElement: tag => mkEl('created-' + tag + '-' + document.head.appended.length),
  head: {appended: [], append(el) { this.appended.push(el); }},
};
const window = {addEventListener() {}, matchMedia: () => ({matches: false})};
const location = {hash: ''};
const history = {pushState() {}};
"""


def run_node(setup, script, checks):
    subprocess.run(["node", "-e", setup + script + checks], check=True)


class VariablesPageTest(unittest.TestCase):
    def test_tab_bar_and_board_mount(self):
        if BUILT:
            section = re.search(r'<section id="wm-variables".*?</section>', BUILT.read_text(), re.S)
            self.assertIsNotNone(section)
            root = ET.fromstring(section[0])
        else:
            root = parse_fragment(FIXTURE, ANCHORS)
        tabs = root.find(".//div[@role='tablist']")
        self.assertIsNotNone(tabs)
        self.assertEqual([tab.text for tab in tabs], ["Variables", "Feature grid", "Ant, live"])
        self.assertEqual([tab.get("aria-selected") for tab in tabs], ["true", "false", "false"])
        self.assertEqual(root.find(".//p[@class='ant-link']/a").get("href"), "ants/board")
        # The board mounts in the page: an empty mount div, no iframe anywhere.
        self.assertIsNotNone(root.find(".//div[@id='ant-panel']/div[@class='ants-mount']"))
        self.assertEqual(root.findall(".//iframe"), [])
        self.assertEqual(root.findall(".//template"), [])

        # Drive the emitted script: the first selection loads the assets once,
        # mounts the board, and repeated selections do not load again.
        script = root.find(".//script").text
        setup = node_harness(["G"])
        checks = """
assert.equal(document.head.appended.length, 0);
tabs.fire('click', {target: buttons[2]});
assert.equal(document.head.appended.length, 2);
const [css, js] = document.head.appended;
assert.equal(css.rel, 'stylesheet');
assert.equal(css.href, 'ants/board.css');
assert.equal(js.src, 'ants/board.js');
let mounted = null;
globalThis.ants = {worker: {board_live: {mount: (root, base) => { mounted = [root.id, base]; }}}};
js.fire('load');
assert.deepEqual(mounted, ['mount', 'ants/']);
tabs.fire('click', {target: buttons[0]});
tabs.fire('click', {target: buttons[2]});
assert.equal(document.head.appended.length, 2);
"""
        run_node(setup, script, checks)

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
                self.assertEqual(node.get("src"), "ants/board")
            else:
                self.assertNotIn("src", node.attrib)
            if href := node.get("href"):
                url = urlsplit(href)
                if url.netloc or url.scheme:
                    self.assertEqual(url.scheme, "https")
                    self.assertEqual(url.netloc, "github.com")
                    self.assertRegex(url.path, r"^/tothedarktowercame/(mathlib4|futon2a?)/blob/[a-f0-9]{40}/")

    def test_ant_live_board(self):
        root = parse_fragment(FIXTURE, ANCHORS)
        panel = root.find(".//div[@id='ant-panel']")
        self.assertIsNotNone(panel)
        self.assertIsNotNone(panel.find("./div[@class='ants-mount']"))
        self.assertIsNone(panel.find(".//iframe"))
        text = "".join(panel.itertext())
        self.assertNotIn("password", text)
        self.assertIn("checks each move", text)
        links = [a.get("href") for a in panel.findall("./p/a")]
        self.assertIn("ants/board", links)
        self.assertIn("ants/", links)

    def turn_checks(self):
        """JS assertions shared by the good turn test and the bad-routing case."""
        return """
const turn1 = TURNS.turn1, turn2 = TURNS.turn2;
mountDiv.fire('ants:turn', {detail: turn1});
const cell = id => registry['turn-a0-' + id];
assert.equal(cell('o').innerHTML, 'o: cargo-cue');
assert.equal(cell('u').innerHTML, 'u: return');
assert.ok(cell('Q(s)').innerHTML.includes('home 0.986'));
assert.ok(cell('Q(s)').innerHTML.includes('…'));
assert.ok(cell('A').innerHTML.includes('blank 0.0833'));
assert.ok(!cell('A').innerHTML.includes('danger'));
assert.ok(cell('C').innerHTML.includes('home 0.235'));
assert.ok(cell('D').innerHTML.includes('home 0.906'));
assert.ok(cell('E').innerHTML.includes('explore 3'));
assert.ok(cell('G').innerHTML.includes('<b>return 1.72</b>'));
assert.ok(cell('G').innerHTML.includes('exploit 1.95'));
assert.ok(cell('F').innerHTML.includes('<b>return 0.480</b>'));
assert.ok(cell('G.risk').innerHTML.includes('<b>return 1.10</b>'));
assert.ok(cell('G.risk').innerHTML.includes('exploit 1.22'));
assert.ok(cell('G.ambiguity').innerHTML.includes('follow 1.31'));
assert.ok(cell('G.novelty').innerHTML.includes('exploit 0.367'));
assert.ok(cell('Q(π)').innerHTML.includes('explore 0.887'));
assert.equal(cell('β').innerHTML, 'β: β 0.894 · γ 1.12');
assert.equal(cell('a').innerHTML, 'a: home/food 3→3.19');
assert.equal(cell('c').innerHTML, 'c: home 3→4');
assert.equal(cell('d').innerHTML, 'd: food-tile 1→2');
assert.equal(cell('e').innerHTML, 'e: explore 3→3.19');
assert.equal(cell('η').innerHTML, 'η: A 0.500 · C 0.250 · E 0.125');
assert.equal(cell('ω').innerHTML, 'ω: A 0.400 · C 0.300 · D 0.200 · E 0.100');
assert.equal(registry['turn-grid-G'].innerHTML, cell('G').innerHTML);
assert.equal(registry['turn-heading'].textContent, 'Alice, round 7');
assert.equal(registry['turn-heading'].hidden, false);
assert.ok(registry['row-G'].classList.contains('has-turn'));
assert.ok(registry['grow-G'].classList.contains('has-turn'));
assert.ok(!registry['row-π'].classList.contains('has-turn'));
// A later turn without a key clears its value and its row mark.
mountDiv.fire('ants:turn', {detail: turn2});
assert.equal(cell('G').innerHTML, '');
assert.equal(cell('G').hidden, true);
assert.ok(!registry['row-G'].classList.contains('has-turn'));
assert.equal(registry['turn-grid-β'].innerHTML, '');
assert.equal(cell('o').innerHTML, 'o: blank-cue');
assert.ok(registry['row-o'].classList.contains('has-turn'));
assert.equal(registry['turn-heading'].textContent, 'Alice, round 8');
"""

    def test_ant_turn_fills_rows(self):
        data = json.loads(page.DATA.read_text())
        root = parse_fragment(data, page.standalone_anchors())
        script = root.find(".//script").text
        ids = [var["id"] for var in data["variables"]]
        setup = node_harness(ids) + "const TURNS = " + json.dumps(FIXTURE_TURNS, ensure_ascii=False) + ";\n"
        run_node(setup, script, self.turn_checks())
        # Clicking a variable in the board cancels navigation and opens the heads-up.
        run_node(setup, script, """
let prevented = false;
mountDiv.fire('ants:variable', {detail: {key: 'G'}, preventDefault() { prevented = true; }});
assert.ok(prevented);
assert.equal(registry['heads-up'].hidden, false);
assert.equal(registry['variables-panel'].hidden, false);
assert.ok(!scrolls.some(id => id.startsWith('row-')), scrolls);
""")

    def test_ant_turn_live_feed_row(self):
        data = json.loads(page.DATA.read_text())
        root = parse_fragment(data, page.standalone_anchors())
        script = root.find(".//script").text
        ids = [var["id"] for var in data["variables"]]
        setup = node_harness(ids) + "const LIVE = " + json.dumps(LIVE_TURN, ensure_ascii=False) + ";\n"
        run_node(setup, script, """
mountDiv.fire('ants:turn', {detail: LIVE});
const keys = ['o', 'u', 'Q(s)', 'A', 'C', 'D', 'E', 'G', 'F', 'G.risk', 'G.ambiguity',
              'G.novelty', 'Q(π)', 'β', 'a', 'c', 'd', 'e', 'η', 'ω'];
for (const key of keys) {
  const html = registry['turn-a0-' + key].innerHTML;
  assert.ok(html.length > key.length + 2, key + ' is empty');
  for (const bad of ['[object', 'NaN', 'undefined', 'null'])
    assert.ok(!html.includes(bad), key + ' shows ' + bad + ': ' + html);
}
const v = LIVE.variables;
assert.equal(registry['turn-a0-o'].innerHTML, 'o: ' + v.o.name);
const top = [...v['Q(s)']].sort((x, y) => y.value - x.value)[0];
assert.ok(registry['turn-a0-Q(s)'].innerHTML.startsWith('Q(s): ' + top.name + ' '));
assert.ok(registry['turn-a0-G'].innerHTML.includes('<b>' + v.u + ' '));
""")

    def heads_up_checks(self):
        return """
let prevented = false;
mountDiv.fire('ants:variable', {detail: {key: 'G'}, preventDefault() { prevented = true; }});
assert.ok(prevented);
const hud = registry['heads-up'];
assert.equal(hud.hidden, false);
// The aside holds the nav, the cloned card and the cloned A0 cell.
assert.equal(hud.children.length, 3);
const [nav, cardClone, a0Clone] = hud.children;
assert.ok(cardClone.textContent.includes('Cost'));
assert.ok(cardClone.textContent.includes('Compare'));
assert.equal(cardClone.cloneSource, 'G');
// The cloned A0 cell carries the this-turn line under the heads-up id.
assert.equal(a0Clone.querySelector('.turn').id, 'turn-hud-G');
// The table was not hidden, moved or scrolled; the board shows beside the aside.
assert.equal(registry['variables-panel'].hidden, false);
assert.equal(registry['row-G'].hidden, false);
assert.ok(!scrolls.some(id => id.startsWith('row-')), 'scrolled a table row: ' + scrolls);
assert.ok(!scrolls.includes('G'), 'scrolled the table card: ' + scrolls);
assert.deepEqual(scrolls, ['heads-up']);
assert.ok(registry['wm-variables'].classList.contains('split'));
assert.equal(registry['ant-panel'].hidden, false);
// A second variable replaces the aside's card.
scrolls.length = 0;
mountDiv.fire('ants:variable', {detail: {key: 'β'}, preventDefault() {}});
assert.equal(hud.children.length, 3);
assert.ok(hud.children[1].textContent.includes('Precision'));
assert.equal(hud.children[2].querySelector('.turn').id, 'turn-hud-β');
assert.deepEqual(scrolls, ['heads-up']);
// An ant turn updates the aside's this-turn line through the heads-up id.
mountDiv.fire('ants:turn', {detail: LIVE});
assert.ok(registry['turn-hud-β'].innerHTML.startsWith('β: β '),
          registry['turn-hud-β'].innerHTML);
// "Back to the ant" closes the aside and scrolls back to the board.
scrolls.length = 0;
hud.children[0].children[0].fire('click', {});
assert.equal(hud.hidden, true);
assert.ok(!registry['wm-variables'].classList.contains('split'));
assert.deepEqual(scrolls, ['mount']);
// "Full table" selects the Variables tab and scrolls the real card.
mountDiv.fire('ants:variable', {detail: {key: 'G'}, preventDefault() {}});
scrolls.length = 0;
registry['heads-up'].children[0].children[1].fire('click', {});
assert.equal(registry['variables-tab'].getAttribute('aria-selected'), 'true');
assert.equal(registry['variables-panel'].hidden, false);
assert.ok(scrolls.includes('G'), scrolls);
assert.equal(registry['heads-up'].hidden, true);
"""

    def test_heads_up_from_board(self):
        data = json.loads(page.DATA.read_text())
        root = parse_fragment(data, page.standalone_anchors())
        script = root.find(".//script").text
        ids = [var["id"] for var in data["variables"]]
        setup = (node_harness(ids)
                 + "const LIVE = " + json.dumps(LIVE_TURN, ensure_ascii=False) + ";\n")
        run_node(setup, script, self.heads_up_checks())

    def test_heads_up_bad_scrolling_fails(self):
        # A copy whose handler still scrolls the table row must fail the checks.
        data = json.loads(page.DATA.read_text())
        root = parse_fragment(data, page.standalone_anchors())
        script = root.find(".//script").text
        bad = script.replace("headsUp.scrollIntoView()",
                             "registry['row-G'].scrollIntoView()")
        self.assertNotEqual(bad, script)
        ids = [var["id"] for var in data["variables"]]
        setup = (node_harness(ids)
                 + "const LIVE = " + json.dumps(LIVE_TURN, ensure_ascii=False) + ";\n")
        with self.assertRaises(subprocess.CalledProcessError):
            run_node(setup, bad, self.heads_up_checks())

    def test_grid_key(self):
        data = json.loads(page.DATA.read_text())
        root = parse_fragment(data, page.standalone_anchors())
        panel = root.find(".//div[@id='grid-panel']")
        children = list(panel)
        # The key sits directly above the grid table.
        self.assertEqual(children[0].tag, "p")
        self.assertEqual(children[0].get("class"), "grid-key")
        self.assertEqual(children[1].get("class"), "grid-wrap")
        key = children[0]
        text = "".join(key.itertext())
        self.assertIn("◆", text)
        self.assertIn("cite a source", text)
        self.assertIn("○", text)
        self.assertIn("cite none", text)
        chips = [s for s in key.findall("span")
                 if s.get("class", "").startswith("chip")]
        self.assertEqual(len(chips), len(page.STATUS))
        # Every ◆/○ mark in the grid explains itself in a title.
        marks = [s for s in panel.findall(".//table[@class='grid']//span")
                 if "mark" in s.get("class", "")]
        self.assertTrue(marks)
        for mark in marks:
            self.assertTrue(mark.get("title"), ET.tostring(mark))

    def test_ant_turn_bad_routing_fails(self):
        # Route G.risk into the G row in a copy of the script: the checks must fail.
        data = json.loads(page.DATA.read_text())
        root = parse_fragment(data, page.standalone_anchors())
        script = root.find(".//script").text
        bad = script.replace("'G.risk', 'G.ambiguity'", "'G', 'G.ambiguity'")
        self.assertNotEqual(bad, script)
        ids = [var["id"] for var in data["variables"]]
        setup = node_harness(ids) + "const TURNS = " + json.dumps(FIXTURE_TURNS, ensure_ascii=False) + ";\n"
        with self.assertRaises(subprocess.CalledProcessError):
            run_node(setup, bad, self.turn_checks())

    def grid_statuses(self, root):
        """Statuses shown in the rendered grid, keyed by variable id and context."""
        grid = root.find(".//div[@id='grid-panel']//table[@class='grid']")
        self.assertIsNotNone(grid)
        shown = {}
        for row in grid.findall("./tbody/tr"):
            ident = row.find("./th/a").get("href").removeprefix("#")
            for cell in row.findall("./td[@data-grid-context]"):
                chip = cell.find("span")
                self.assertEqual(chip.get("class").split()[0], "chip")
                shown[(ident, cell.get("data-grid-context"))] = chip.text
        footer = {}
        for cell in grid.findall("./tfoot/tr/td[@data-grid-context]"):
            footer[cell.get("data-grid-context")] = "".join(cell.itertext())
        return shown, footer

    def expected_footer(self, variables, key):
        counts = Counter(page.var_status(var, key) for var in variables)
        return " · ".join(f"{status} {counts[status]}" for status in page.STATUS
                          if counts[status])

    def test_grid_matches_data(self):
        data = json.loads(page.DATA.read_text())
        root = parse_fragment(data, page.standalone_anchors())
        shown, footer = self.grid_statuses(root)
        rows = root.findall(".//div[@id='grid-panel']//table/tbody/tr")
        self.assertEqual(len(rows), len(data["variables"]))
        for row, var in zip(rows, data["variables"]):
            for key in page.GRID_CONTEXTS:
                self.assertEqual(shown[(var["id"], key)], page.var_status(var, key))
            if var["id"] in page.G_TERMS:
                self.assertEqual(row.get("class"), "sub")
        for key in page.GRID_CONTEXTS:
            self.assertEqual(footer[key], self.expected_footer(data["variables"], key))

    def test_grid_detects_bad_data(self):
        # A mutated copy of the data must disagree with the grid rendered from the original.
        data = json.loads(page.DATA.read_text())
        bad = deepcopy(data)
        victim = next(var for var in bad["variables"]
                      if page.var_status(var, "a0") == "implemented")
        victim["a0"]["status"] = "absent"
        root = parse_fragment(data, page.standalone_anchors())
        shown, footer = self.grid_statuses(root)
        self.assertNotEqual(shown[(victim["id"], "a0")], page.var_status(victim, "a0"))
        self.assertNotEqual(footer["a0"], self.expected_footer(bad["variables"], "a0"))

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
