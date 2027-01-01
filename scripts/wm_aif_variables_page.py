#!/usr/bin/env python3
"""Render the pinned AIF variable catalogue as a supplement fragment or a page."""

import argparse
from collections import Counter
from html import escape
import json
from pathlib import Path
import re
from urllib.parse import quote

ROOT = Path(__file__).resolve().parents[1]
DATA = ROOT / "holes/wm-aif-variables.json"
SUPPLEMENT = ROOT / "holes/labs/wm-contract/SUPPLEMENT-wm.md"
BLOB = "https://github.com/tothedarktowercame"
CONTEXTS = {
    "literature": "Literature", "lean": "Lean", "a0": "A0 ants", "a1": "A1 ants",
    "L1": "WM 1 · Mission", "L2": "WM 2 · Plan", "L3": "WM 3 · Hole",
}
# The ant viewer links by its own keys. Its count report covers all five tables.
ANT_KEYS = {
    "Q(s)": "belief", "Q(π)": "policy-posterior", "u": "action",
    "β": "precision", "a": "learning-counts",
}
G_TERMS = {"G.risk", "G.ambiguity", "G.novelty", "G.information"}
STATUS = {
    "implemented": "Code exists for this use.",
    "partial": "Only part of the operation is shown.",
    "designed": "The design describes the operation.",
    "absent": "This context has no such operation.",
    "engine": "The layer uses the shared calculation unchanged.",
    "specialised": "The layer supplies a particular instance.",
    "fixed": "The value is held constant.",
    "zero": "The term is present and always zero here.",
    "learned": "An update uses evidence to change the value.",
}

CSS = """<style id="wm-variables-style">
#wm-variables {
  --ink:#192e3c; --line:#c8d6db; --link:#075a74; --paper:#f4f8fa;
  clear:both; width:92vw; max-width:110rem; color:var(--ink);
  font: 1rem/1.48 system-ui,sans-serif; overflow-wrap:anywhere;
}
#wm-variables *, #wm-variables {box-sizing:border-box}
#wm-variables h2 {margin-top:2rem; border-top:3px solid #166477}
#wm-variables h3 {font-size:1.2rem; margin:.6em 0}
#wm-variables p {margin:.45em 0}
#wm-variables a,.wm-var-back a {color:#075a74; text-decoration:underline; text-underline-offset:.16em}
#wm-variables a:hover,.wm-var-back a:hover {color:#7d3b0d}
#wm-variables :focus-visible {outline:3px solid #135ba4; outline-offset:3px}
#wm-variables [hidden] {display:none!important}
#wm-variables .tabs {display:flex;gap:.4rem;border-bottom:1px solid var(--line);margin:1rem 0}
#wm-variables .tabs button {border-radius:.45rem .45rem 0 0;padding:.65rem 1rem}
#wm-variables .tabs [aria-selected=true] {color:white;background:#114f61;border-color:#114f61}
#wm-variables .ants-mount {margin-top:.6rem}
#wm-variables .heads-up {margin-top:.6rem;padding:.7rem 1rem;border:1px solid var(--line);
  border-radius:.6rem;background:white}
#wm-variables .heads-up .heads-up-nav {display:flex;flex-wrap:wrap;gap:.5rem;
  justify-content:space-between;margin-bottom:.4rem}
#wm-variables .heads-up .turn {margin-top:.4rem}
#wm-variables .turn {display:block;font-size:.8rem;color:#0c5a3c;font-weight:600}
#wm-variables .chips {margin:.1rem 0 .55rem}
#wm-variables .chips > span {display:inline-block;margin:.08em .6em .08em 0}
#wm-variables .chips .ctx-label {font-size:.78rem;color:#465c67;margin-right:.3em}
#wm-variables .where > summary {font-weight:650}
#wm-variables .where .ctx {border-top:1px solid var(--line);padding:.45rem 0 .55rem}
#wm-variables .where .ctx h4 {display:inline;margin:0 .55em 0 0;font-size:1rem}
#wm-variables .literature {font-size:.9rem;color:#465c67}
@media (min-width:74rem) {
  #wm-variables.split {display:grid;grid-template-columns:34rem minmax(0,1fr);gap:0 1.5rem;
    grid-template-areas:"title title" "tabs tabs" "link link" "ant main"}
  #wm-variables.split > h2 {grid-area:title}
  #wm-variables.split > .tabs {grid-area:tabs}
  #wm-variables.split > .ant-link {grid-area:link}
  #wm-variables.split > #ant-panel {grid-area:ant;position:sticky;top:.5rem;align-self:start;
    max-height:calc(100dvh - 1rem);overflow-y:auto}
  #wm-variables.split > .heads-up {grid-area:main;position:sticky;top:.5rem;align-self:start;
    max-height:calc(100dvh - 1rem);overflow-y:auto;margin-top:0}
  /* In heads-up mode the aside is the right column; the full table stays in the
     DOM untouched but off-stage until "Full table" brings it back. */
  #wm-variables.split > #variables-panel {display:none}
  /* The board's own breakpoints read the viewport, not this 34rem column: stack it here. */
  #wm-variables.split .ants-board .field,
  #wm-variables.split .ants-board .var-grid {grid-template-columns:minmax(0,1fr)}
  #wm-variables.split .ants-board .rules {display:none}
}
#wm-variables summary {cursor:pointer; color:var(--ink)}
#wm-variables summary::marker {color:var(--link)}
#wm-variables summary:hover {color:var(--link)}
#wm-variables .intro {max-width:76ch}
#wm-variables .index, #wm-variables .filters {display:flex;flex-wrap:wrap;gap:.35rem;align-items:center}
#wm-variables .index {margin:.9rem 0}
#wm-variables .index a {padding:.25em .48em; border:1px solid var(--line);border-radius:.32em;
  background:var(--paper);text-decoration:none;font-weight:600}
#wm-variables .index a:hover {background:#d9eef4}
#wm-variables .legend {padding:.65rem 1rem;border:1px solid var(--line);background:var(--paper)}
#wm-variables .legend ul {display:grid;grid-template-columns:repeat(auto-fit,minmax(min(100%,19rem),1fr));
  padding:0;gap:.5rem 1rem;list-style:none}
#wm-variables .grid-key {margin:.4rem 0 .6rem;font-size:.88rem;color:#33454f}
#wm-variables .filters {margin:1rem 0}
#wm-variables button {font:inherit; font-size:.92rem;font-weight:600; color:var(--link);background:white;
  border:1px solid #7595a2; border-radius:.4em;padding:.48em .74em;cursor:pointer}
#wm-variables button[aria-pressed=true] {color:white;background:#114f61;border-color:#114f61}
#wm-variables button:hover {box-shadow:inset 0 0 0 1px currentColor}
#wm-variables .chip {display:inline-block;font-size:.81rem;font-weight:650;line-height:1.35;
  border:1px solid transparent;border-radius:1em;padding:.12em .55em; margin:.08em .12em .24em 0}
#wm-variables .implemented,#wm-variables .learned {background:#d9f2e7;color:#125035}
#wm-variables .engine,#wm-variables .specialised {background:#e2eefc;color:#154674}
#wm-variables .designed,#wm-variables .partial {background:#fff0d5;color:#754005}
#wm-variables .fixed,#wm-variables .zero {background:#eee5fc;color:#533280}
#wm-variables .absent {background:#e9edf0;color:#43505b}
#wm-variables .gold {color:#815400;font-weight:700}
#wm-variables .plain {color:#445762;font-weight:600}
#wm-variables .mark {display:inline-block; font-size:.85em}
#wm-variables summary .mark {margin-right:.35em}
#wm-variables .source {overflow-wrap:anywhere}
#wm-variables table {display:table;overflow:visible;border-collapse:separate;border-spacing:0;table-layout:fixed;width:100%;
  margin:0;font: .91rem/1.45 system-ui,sans-serif}
#wm-variables th,#wm-variables td {border:0; border-right:1px solid var(--line);
  border-bottom:1px solid var(--line);vertical-align:top; text-align:left; padding:.65rem .6rem}
#wm-variables th:first-child {border-left:1px solid var(--line);width:46%}
#wm-variables thead th {position:sticky;top:0;z-index:1;background:#173c4d;color:white;
  font-size:.88rem;letter-spacing:.01em}
#wm-variables tbody th {font-weight:400;background:var(--paper)}
#wm-variables tbody tr:nth-child(even) td {background:#fafcfd}
#wm-variables .term {display:block;color:#11596c;font-size:1.33rem;line-height:1.25;font-weight:700}
#wm-variables .name {display:block;font-weight:650; margin:.25em 0}
#wm-variables .card, #wm-variables .alias, #wm-variables .gap {scroll-margin-top:4rem}
#wm-variables .alias {display:block}
#wm-variables .card:target,#wm-variables .card:has(.alias:target),#wm-variables .gap:target {
  outline:2px solid #187288;outline-offset:4px;background:#e5f5f8}
#wm-variables .sub th {border-left:4px solid #3a8192;padding-left:1rem}
#wm-variables .sub .term {font-size:1.12rem}
#wm-variables .sub .term::before {content:"G · ";font-size:.88em;color:#3a6574}
#wm-variables .grid-wrap {overflow-x:auto}
#wm-variables .grid {table-layout:auto;font-size:.8rem}
#wm-variables .grid th,#wm-variables .grid td {padding:.22rem .45rem;vertical-align:middle;text-align:center}
#wm-variables .grid th:first-child {width:auto;text-align:left;white-space:nowrap}
#wm-variables .grid .chip {font-size:.7rem;margin:0;padding:.05em .45em}
#wm-variables .grid tfoot td {background:var(--paper);font-size:.72rem;font-weight:600;color:#43505b;text-align:center}
#wm-variables .grid .sub th a::before {content:"G · ";font-size:.88em;color:#3a6574}
#wm-variables .related {font-size:.87rem; margin-top:.6em}
#wm-variables .lead {display:block;margin:.26em 0}
#wm-variables .detail {margin-top:.55em; border-top:1px solid var(--line);padding-top:.45em}
#wm-variables ul {padding-left:1.12em;margin:.45em 0}
#wm-variables li+li {margin-top:.5em}
#wm-variables .refs {padding:0;list-style:none}
#wm-variables .refs li+li {border-top:1px solid var(--line);padding-top:.5em}
#wm-variables .refs code {font-size:.88em}
#wm-variables .source {display:block;color:#465c67;font-size:.88em}
#wm-variables .gaps {max-width:80ch}
#wm-variables .gap {padding:.7rem 0;border-top:1px solid var(--line)}
#wm-variables .gap ul {margin:0}
.wm-var-back {font: .92rem/1.5 system-ui,sans-serif;overflow-wrap:anywhere}
@media (max-width:74rem) {
  #wm-variables .vars, #wm-variables .vars tbody, #wm-variables .vars tr,
  #wm-variables .vars th:first-child, #wm-variables .vars td {display:block;width:100%}
  #wm-variables .vars thead {position:absolute;width:1px;height:1px;overflow:hidden;clip-path:inset(50%)}
  #wm-variables .vars tr {border:1px solid var(--line);border-radius:.6rem;margin:0 0 1rem;
    background:white;overflow:hidden}
  #wm-variables .vars th:first-child,#wm-variables .vars td {border:0;padding:0 1rem}
  #wm-variables .vars th:first-child {padding:1rem}
  #wm-variables .vars .sub {border-left:4px solid #3a8192}
  #wm-variables .vars .sub th:first-child {padding-left:1.3rem}
  #wm-variables .vars tbody tr:nth-child(even) td {background:white}
  #wm-variables .vars td {border-top:1px solid var(--line)}
  #wm-variables .vars td summary {padding:.65rem 0; min-height:2.8rem}
  #wm-variables .vars .detail {margin:0;padding:0 0 .75rem;border:0}
  #wm-variables .term,#wm-variables .name {display:inline}
  #wm-variables .term {margin-right:.45em}
  #wm-variables .card,#wm-variables .alias,#wm-variables .gap {scroll-margin-top:1rem}
  #wm-variables .legend {padding:.6rem}
}
@media print {
  #wm-variables .tabs,#wm-variables #ant-panel,#wm-variables .heads-up {display:none!important}
  #wm-variables .turn,#wm-variables .ants-mount {display:none!important}
  #wm-variables #variables-panel,#wm-variables #grid-panel {display:block!important}
  #wm-variables {width:100%;max-width:none;color:black;font-size:10pt}
  #wm-variables .filters,#wm-variables .index,#wm-variables .vars thead {display:none!important}
  #wm-variables .vars,#wm-variables .vars tbody,#wm-variables .vars tr,
  #wm-variables .vars th:first-child,
  #wm-variables .vars td,#wm-variables .lead,#wm-variables .vars tr[hidden],
  #wm-variables .vars td[hidden] {
    display:block!important;width:100%;font-size:10pt}
  #wm-variables .vars .detail {break-inside:avoid}
  #wm-variables .wide {display:block}
  #wm-variables details::details-content {content-visibility:visible!important;display:block!important}
  #wm-variables details:not([open]) > :not(summary) {display:block!important}
  #wm-variables summary {list-style:none}
  #wm-variables .chip {background:white;color:black;border:1px solid black;float:none}
  #wm-variables .gold,#wm-variables .plain,#wm-variables a {color:black}
  #wm-variables .vars tr {break-before:page}
  #wm-variables .vars td,#wm-variables .gap {break-inside:avoid}
  #wm-variables .grid {font-size:8pt}
  #wm-variables .grid-wrap {overflow:visible}
}
/* The mounted ant board brings its own tables: the variables table's rules above must not reach them. */
#wm-variables .ants-board.ants-board {overflow-wrap:normal}
#wm-variables .ants-board.ants-board table {display:table;table-layout:auto;border-collapse:collapse;width:100%;font:inherit}
#wm-variables .ants-board.ants-board thead {display:table-header-group;position:static;width:auto;height:auto;clip-path:none}
#wm-variables .ants-board.ants-board tbody {display:table-row-group;width:auto}
#wm-variables .ants-board.ants-board tr {display:table-row;width:auto;border:0;border-radius:0;margin:0;background:transparent}
#wm-variables .ants-board.ants-board tr[aria-current] {background:var(--green)}
#wm-variables .ants-board.ants-board tr > th, #wm-variables .ants-board.ants-board tr > td,
#wm-variables .ants-board.ants-board tr > th:first-child {display:table-cell;width:auto;position:static;
  border:0;border-bottom:1px solid #c8caba;padding:.5rem .3rem;text-align:right;vertical-align:baseline;
  background:transparent;color:inherit;font-size:inherit;letter-spacing:normal;white-space:normal;box-shadow:none}
#wm-variables .ants-board.ants-board tr > th:first-child {text-align:left}
#wm-variables .ants-board.ants-board tbody th {font-weight:500}
</style>"""

GRID_CONTEXTS = ("a0", "a1", "L1", "L2", "L3")
TABS = """<div class="tabs" role="tablist" aria-label="Variable views" hidden="hidden">
<button type="button" id="variables-tab" role="tab" aria-selected="true" aria-controls="variables-panel">Variables</button>
<button type="button" id="grid-tab" role="tab" aria-selected="false" aria-controls="grid-panel" tabindex="-1">Feature grid</button>
<button type="button" id="ant-tab" role="tab" aria-selected="false" aria-controls="ant-panel" tabindex="-1">Ant, live</button>
</div>
<p class="ant-link"><a href="ants/board">Open the live ant board</a></p>
<div id="ant-panel" role="tabpanel" aria-labelledby="ant-tab" hidden="hidden">
<p>Open <a href="ants/board">the live six-ant board</a> in a new page, or follow <a href="ants/">Alice, one ant step by step</a>.</p>
<p>The server runs the engine and checks each move before it is shown.</p>
<div class="ants-mount"></div>
</div>
<aside class="heads-up" id="heads-up" aria-label="Heads-up variable card" hidden="hidden"></aside>"""

SCRIPT = """<script>
(() => {
  const VARIABLE_IDS = __VARIABLE_IDS__;
  const section = document.getElementById('wm-variables');
  const bar = section.querySelector('.filters');
  const tabs = section.querySelector('.tabs');
  const buttons = [...tabs.querySelectorAll('button')];
  const variablesTab = buttons[0];
  const panels = Object.fromEntries(buttons.map(
    button => [button.getAttribute('aria-controls'),
               document.getElementById(button.getAttribute('aria-controls'))]));
  const mountDiv = panels['ant-panel'].querySelector('.ants-mount');
  const headsUp = document.getElementById('heads-up');
  function currentTab() {
    return buttons.find(b => b.getAttribute('aria-selected') === 'true');
  }
  // The heads-up aside shows one variable's card next to the board without
  // disturbing the Variables table. closeHeadsUp restores whatever panel the
  // selected tab implies.
  function closeHeadsUp(scrollBack) {
    if (headsUp.hidden) return;
    headsUp.hidden = true;
    headsUp.replaceChildren();
    section.classList.remove('split');
    panels['ant-panel'].hidden = currentTab() !== buttons[2];
    if (scrollBack) mountDiv.scrollIntoView();
  }
  // Clones carry no ids, except the this-turn line, which applyTurn keeps live
  // under a heads-up id.
  function stripIds(node, keep) {
    if (node !== keep) if (node.removeAttribute) node.removeAttribute('id');
    for (const child of node.querySelectorAll('[id]'))
      if (child !== keep) child.removeAttribute('id');
  }
  function showHeadsUp(key) {
    const card = document.getElementById(key)?.closest('.card');
    if (!card || !panels['variables-panel'].contains(card)) return;
    // The A0 detail block, not the A0 chip in the row's status line.
    const a0 = card.closest('tr').querySelector('.ctx[data-context="a0"]');
    headsUp.replaceChildren();
    const nav = document.createElement('p');
    nav.className = 'heads-up-nav';
    const back = document.createElement('button');
    back.type = 'button';
    back.className = 'heads-up-back';
    back.textContent = '← Back to the ant';
    back.addEventListener('click', () => closeHeadsUp(true));
    const full = document.createElement('button');
    full.type = 'button';
    full.className = 'heads-up-full';
    full.textContent = 'Full table';
    full.addEventListener('click', () => showCard(key));
    nav.append(back, full);
    headsUp.append(nav);
    const cardClone = card.cloneNode(true);
    stripIds(cardClone, null);
    headsUp.append(cardClone);
    if (a0) {
      const a0Clone = a0.cloneNode(true);
      stripIds(a0Clone, null);
      headsUp.append(a0Clone);
    }
    // The this-turn line is built here and kept live by applyTurn under its id.
    const turn = document.createElement('p');
    turn.className = 'turn';
    turn.id = 'turn-hud-' + key;
    const html = hudHtml(key);
    turn.innerHTML = html;
    turn.hidden = !html;
    headsUp.append(turn);
    headsUp.hidden = false;
    section.classList.add('split');
    panels['ant-panel'].hidden = false;
    if (location.hash !== '#' + key) history.pushState(null, '', '#' + key);
    if (!window.matchMedia('(min-width: 74rem)').matches) headsUp.scrollIntoView();
  }
  function loadBoard() {
    if (mountDiv.dataset.loading) return;
    mountDiv.dataset.loading = '1';
    const css = document.createElement('link');
    css.rel = 'stylesheet';
    css.href = 'ants/board.css';
    document.head.append(css);
    const js = document.createElement('script');
    js.src = 'ants/board.js';
    js.addEventListener('load', () => {
      const mount = globalThis.ants?.worker?.board_live?.mount ??
        (typeof globalThis.mount === 'function' ? globalThis.mount : null);
      if (mount) {
        mount(mountDiv, 'ants/');
        return;
      }
      mountDiv.textContent = 'The board script loaded but defined no mount function.';
    });
    js.addEventListener('error', () => {
      mountDiv.textContent = 'Could not load ants/board.js.';
    });
    document.head.append(js);
  }
  function select(tab) {
    for (const button of buttons) {
      const on = button === tab;
      button.setAttribute('aria-selected', String(on));
      button.tabIndex = on ? 0 : -1;
      panels[button.getAttribute('aria-controls')].hidden = !on;
    }
    if (tab.id !== 'variables-tab') closeHeadsUp(false);
    if (tab.id === 'ant-tab') loadBoard();
  }
  tabs.addEventListener('click', event => {
    if (event.target.matches('button')) select(event.target);
  });
  tabs.addEventListener('keydown', event => {
    if (!['ArrowLeft','ArrowRight','Home','End'].includes(event.key)) return;
    event.preventDefault();
    const i = buttons.indexOf(event.target);
    const tab = event.key === 'Home' ? buttons[0] : event.key === 'End' ? buttons[buttons.length - 1] :
      buttons[(i + (event.key === 'ArrowRight' ? 1 : buttons.length - 1)) % buttons.length];
    select(tab);
    tab.focus();
  });
  function filter(key) {
    for (const button of bar.querySelectorAll('button'))
      button.setAttribute('aria-pressed', String(button.dataset.show === key));
    for (const row of section.querySelectorAll('.vars tbody tr'))
      row.hidden = key === 'gaps' ? !row.dataset.gap : false;
    for (const cell of section.querySelectorAll('[data-context]'))
      cell.hidden = ['all','gaps'].includes(key) ? false : cell.dataset.context !== key;
  }
  bar.addEventListener('click', event => {
    const button = event.target.closest('button');
    if (button) filter(button.dataset.show);
  });
  // The full-table route: switch to the Variables tab and scroll the table itself.
  function showCard(key) {
    const card = document.getElementById(key)?.closest('.card');
    if (!card || !panels['variables-panel'].contains(card)) return;
    closeHeadsUp(false);
    select(variablesTab);
    if (card.closest('tr').hidden) filter('all');
    card.closest('tr').querySelector('details.where').open = true;
    if (location.hash !== '#' + key) history.pushState(null, '', '#' + key);
    card.scrollIntoView();
  }
  function followHash() {
    if (location.hash) showCard(decodeURIComponent(location.hash.slice(1)));
  }
  function fmt(n) {
    if (typeof n !== 'number') return String(n);
    if (Number.isInteger(n) ? 1000 > Math.abs(n) : false) return String(n);
    return n.toPrecision(3);
  }
  const AMP = String.fromCharCode(38), LT = String.fromCharCode(60), GT = String.fromCharCode(62);
  function esc(text) {
    return String(text).replaceAll(AMP, AMP + 'amp;')
      .replaceAll(LT, LT + 'lt;').replaceAll(GT, GT + 'gt;');
  }
  function topThree(list) {
    // The three largest entries, so the reader sees where the mass is.
    return [...list].sort((x, y) => y.value - x.value)
      .slice(0, 3).map(e => `${e.name} ${fmt(e.value)}`).join(', ')
      + (list.length > 3 ? ', …' : '');
  }
  function turnValues(vars) {
    const out = new Map();
    if (vars['o']) out.set('o', [[String(vars['o'].name), false]]);
    if (vars['u']) out.set('u', [[String(vars['u']), false]]);
    for (const key of ['Q(s)', 'A', 'C', 'D', 'E'])
      if (Array.isArray(vars[key])) out.set(key, [[topThree(vars[key]), false]]);
    if (Array.isArray(vars['policies'])) {
      for (const pk of ['G', 'F', 'G.risk', 'G.ambiguity', 'G.novelty', 'Q(π)']) {
        const parts = [];
        for (const p of vars['policies']) {
          if (typeof p[pk] !== 'number') continue;
          if (parts.length) parts.push([' · ', false]);
          parts.push([`${p.action} ${fmt(p[pk])}`, p.action === vars['u']]);
        }
        if (parts.length) out.set(pk, parts);
      }
    }
    const betaGamma = [];
    if (typeof vars['β'] === 'number') betaGamma.push([`β ${fmt(vars['β'])}`, false]);
    if (typeof vars['γ'] === 'number') {
      if (betaGamma.length) betaGamma.push([' · ', false]);
      betaGamma.push([`γ ${fmt(vars['γ'])}`, false]);
    }
    if (betaGamma.length) out.set('β', betaGamma);
    const learning = vars['a'];
    if (learning ? Array.isArray(learning.changed) : false) {
      const changed = learning.changed;
      const text = changed.slice(0, 3).map(
        c => `${c.state}/${c.cue} ${fmt(c.before)}→${fmt(c.after)}`).join(', ')
        + (changed.length > 3 ? ', …' : '');
      out.set('a', [[text, false]]);
    }
    // The feed labels counts as [{name, value}]; show only the entries this move changed.
    for (const key of ['c', 'd', 'e']) {
      const counts = vars[key];
      const ok = counts ? Array.isArray(counts.before) ? Array.isArray(counts.after) : false : false;
      if (!ok) continue;
      const changed = counts.before.map((b, i) => [b, counts.after[i]])
        .filter(([b, a]) => a !== undefined ? b.value !== a.value : false)
        .map(([b, a]) => `${b.name} ${fmt(b.value)}→${fmt(a.value)}`);
      out.set(key, [[changed.length ? changed.join(', ') : 'unchanged', false]]);
    }
    for (const [key, fields] of [['η', ['A', 'C', 'E']], ['ω', ['A', 'C', 'D', 'E']]]) {
      const entry = vars[key];
      if (!entry) continue;
      const parts = [];
      for (const field of fields) {
        if (typeof entry[field] !== 'number') continue;
        if (parts.length) parts.push([' · ', false]);
        parts.push([`${field} ${fmt(entry[field])}`, false]);
      }
      if (parts.length) out.set(key, parts);
    }
    return out;
  }
  // The ant's per-turn values live only in the heads-up card's this-turn line.
  let lastTurnValues = null;
  function hudHtml(id) {
    const segments = lastTurnValues ? lastTurnValues.get(id) : null;
    return segments
      ? `${esc(id)}: ` + segments.map(([text, bold]) =>
          bold ? LT + 'b' + GT + esc(text) + LT + '/b' + GT : esc(text)).join('')
      : '';
  }
  function applyTurn(detail) {
    lastTurnValues = turnValues(detail.variables || {});
    for (const id of VARIABLE_IDS) {
      const el = document.getElementById('turn-hud-' + id);
      if (!el) continue;
      const html = hudHtml(id);
      el.innerHTML = html;
      el.hidden = !html;
    }
  }
  mountDiv.addEventListener('ants:variable', event => {
    if (typeof event.detail?.key !== 'string') return;
    event.preventDefault();
    showHeadsUp(event.detail.key);
  });
  mountDiv.addEventListener('ants:turn', event => applyTurn(event.detail || {}));
  panels['grid-panel'].addEventListener('click', event => {
    const link = event.target.closest('a[href^="#"]');
    if (link) showCard(decodeURIComponent(link.getAttribute('href').slice(1)));
  });
  window.addEventListener('hashchange', followHash);
  tabs.hidden = false;
  section.querySelector('.ant-link').hidden = true;
  bar.hidden = false;
  followHash();
  // The script runs while the page is still being parsed, and the supplement
  // above this section grows afterwards, which leaves a deep link (#B) far
  // above its card. Scroll again once the page has loaded.
  if (document.readyState !== 'complete')
    window.addEventListener('load', followHash, {once: true});
})();
</script>"""


def source_link(pins, repo, path, text, line=None):
    url = f"{BLOB}/{repo}/blob/{quote(pins[repo])}/{quote(path)}"
    if line:
        url += f"#L{line}"
    return f'<a href="{escape(url)}"><code>{escape(text)}</code></a>'


def chip(status):
    return f'<span class="chip {escape(status)}">{escape(status)}</span>'


def mark(cites):
    if cites:
        return f'<span class="mark gold" title="Cited in Lean">◆ {escape(cites)}</span>'
    return '<span class="mark plain" title="No citation listed">○</span>'


def declarations(entries, pins):
    items = []
    for entry in entries:
        file = entry["file"]
        link = source_link(pins, "mathlib4", file, entry["decl"])
        items.append(f'<li>{mark(entry.get("cites"))} {link}'
                     f'<span class="source">{escape(Path(file).name)}</span>'
                     f'{escape(entry["what"])}</li>')
    return '<ul class="refs">' + "".join(items) + '</ul>' if items else ""


def ant_summary(ants):
    # The episode table gives a source, function and step before the example.
    fields = ants.split(" · ", 4)
    if len(fields) == 5:
        example, _, note = fields[-1].partition("). ")
        return note or example.split(" (", 1)[0].rstrip(".") + "."
    return ants.removeprefix("futon2a/resources/ants-a0-variables.edn ")


def ant_detail(a0, pins):
    calls = "".join(
        f'<li>{source_link(pins, ref["repo"], ref["file"], ref["fn"], ref["line"])}'
        f'<span class="source">{escape(Path(ref["file"]).name)}:{ref["line"]}</span></li>'
        for ref in a0["clojure"])
    functions = f'<ul class="refs">{calls}</ul>' if calls else ""
    return (f'<p>{escape(a0["ants"])}</p>{functions}'
            f'<p><b>Lean · {escape(a0["lean_link"])}</b> {escape(a0["lean_link_note"])}</p>'
            f'<p><b>Axolotl · {escape(a0["axolotl"])}</b> {escape(a0["axolotl_note"])}</p>')


def detail_block(var, key, pins, sources):
    """One context's detail block, inside the row's 'Where it is implemented'."""
    status = ""
    if key == "literature":
        refs = var[key]
        brief = ", ".join(dict.fromkeys(r["source"] for r in refs))
        body = '<ul class="refs">' + "".join(
            f'<li><b>{escape(r["source"])} · {escape(r["where"])}</b>'
            f'<p>{escape(r["what"])}</p><span class="source">{escape(sources[r["source"]])}</span></li>'
            for r in refs) + '</ul>'
    elif key == "lean":
        refs = var[key]
        status = lean_marks(refs)
        brief = f'{len(refs)} declarations' if len(refs) != 1 else '1 declaration'
        body = declarations(refs, pins)
    else:
        info = var[key] if key in ("a0", "a1") else var["layers"][key]
        status = chip(info["status"])
        if key == "a0":
            brief = ant_summary(info["ants"])
            body = ant_detail(info, pins)
        else:
            brief = info["note"] if key == "a1" else info["says"]
            body = declarations(info["lean"], pins)
            for value in info.get("provisional", []):
                body += f'<p><b>Provisional</b> {escape(value)}</p>'
    if key in ("a1", "L1", "L2", "L3"):
        first, sep, rest = brief.partition(". ")
        if sep:
            brief = first + "."
            body = f'<p class="wide">{escape(rest)}</p>' + body
    return (f'<div class="ctx" data-context="{key}"><h4>{CONTEXTS[key]}</h4>{status}'
            f'<span class="lead">{escape(brief)}</span>'
            f'<div class="detail">{body}</div></div>')


def chip_line(var):
    """The compact status line: Lean citation marks, then one chip per context."""
    # Each chip carries its context's short label, so the line reads on its own.
    parts = [f'<span data-context="lean" title="{CONTEXTS["lean"]}">'
             f'<b class="ctx-label">Lean</b>{lean_marks(var["lean"])}</span>']
    for key in ("a0", "a1", "L1", "L2", "L3"):
        parts.append(f'<span data-context="{key}" title="{CONTEXTS[key]}">'
                     f'<b class="ctx-label">{key.upper()}</b>{chip(var_status(var, key))}</span>')
    return '<p class="chips">' + " ".join(parts) + "</p>"


def variable_row(var, pins, sources, anchors, supplement):
    ident = var["id"]
    name = escape(ident)
    sub = ' class="sub"' if ident in G_TERMS else ""
    alias = f'<span id="{ANT_KEYS[ident]}" class="alias"></span>' if ident in ANT_KEYS else ""
    links = " ".join(
        f'<a href="{supplement}#{escape(anchors[r])}">{escape(r)}</a>' for r in var["r_numbers"])
    if var["gaps"]:
        links += f' · <a href="#gap-{name}">Gaps</a>'
    if ident == "a":
        links += '<p>Learning counts · <a href="#b">b</a> <a href="#c">c</a> <a href="#d">d</a> <a href="#e">e</a></p>'
    more = ""
    if var.get("more"):
        more = "".join(f'<p class="more">{escape(paragraph)}</p>' for paragraph
                       in re.split(r"\n\s*\n", var["more"].strip()))
    literature = ", ".join(dict.fromkeys(r["source"] for r in var["literature"]))
    blocks = "".join(detail_block(var, key, pins, sources) for key in CONTEXTS)
    return (f'<tr id="row-{name}"{sub} data-gap="{len(var["gaps"])}">'
            f'<th scope="row"><div class="card" id="{name}">{alias}'
            f'<span class="term">{escape(var["symbol"])}</span>'
            f'<span class="name">{escape(var["name"])}</span>'
            f'<p>{escape(var["says"])}</p>{more}'
            f'<p class="literature">Literature · {escape(literature)}</p>'
            f'<div class="related">{links}</div>'
            f'</div></th>'
            f'<td>{chip_line(var)}'
            f'<details class="where"><summary>Where it is implemented</summary>'
            f'{blocks}</details></td></tr>')


def var_status(var, key):
    return (var[key] if key in ("a0", "a1") else var["layers"][key])["status"]


GOLD_TITLE = "Lean declarations for this variable that cite a source"
PLAIN_TITLE = "Lean declarations for this variable that cite none"


def lean_marks(entries):
    cited = sum(bool(entry.get("cites")) for entry in entries)
    marks = (f'<span class="mark gold" title="{cited} {GOLD_TITLE}">◆ {cited}</span> '
             if cited else "")
    if cited != len(entries):
        marks += (f'<span class="mark plain" '
                  f'title="{len(entries) - cited} {PLAIN_TITLE}">○ {len(entries) - cited}</span>')
    return marks


def grid_table(variables, base=""):
    """One compact row per variable: symbol, Lean citation counts, status chips.
    The standalone page links each symbol to its card in the supplement (base)."""
    header = ('<tr><th scope="col">Variable</th><th scope="col">Lean</th>'
              + "".join(f'<th scope="col">{CONTEXTS[key]}</th>' for key in GRID_CONTEXTS)
              + '</tr>')
    rows = []
    for var in variables:
        ident = escape(var["id"])
        sub = ' class="sub"' if var["id"] in G_TERMS else ""
        cells = "".join(
            f'<td data-grid-context="{key}">{chip(var_status(var, key))}</td>'
            for key in GRID_CONTEXTS)
        rows.append(f'<tr{sub}><th scope="row"><a href="{base}#{ident}" title="{escape(var["name"])}">'
                    f'{escape(var["symbol"])}</a></th>'
                    f'<td>{lean_marks(var["lean"])}</td>{cells}</tr>')
    totals_gold = sum(bool(e.get("cites")) for v in variables for e in v["lean"])
    totals_plain = sum(not e.get("cites") for v in variables for e in v["lean"])
    footer = ['<td></td>',
              f'<td><span class="mark gold" title="{totals_gold} {GOLD_TITLE}">◆ {totals_gold}</span> '
              f'<span class="mark plain" title="{totals_plain} {PLAIN_TITLE}">○ {totals_plain}</span></td>']
    for key in GRID_CONTEXTS:
        counts = Counter(var_status(var, key) for var in variables)
        text = " · ".join(f'{status} {counts[status]}' for status in STATUS if counts[status])
        footer.append(f'<td class="counts" data-grid-context="{key}">{escape(text)}</td>')
    chips = " ".join(chip(status) for status in STATUS)
    key = (f'<p class="grid-key"><span class="mark gold" title="{GOLD_TITLE}">◆</span> '
           '<i>n</i>: <i>n</i> Lean declarations for this variable cite a source. '
           f'<span class="mark plain" title="{PLAIN_TITLE}">○</span> '
           '<i>m</i>: <i>m</i> declarations cite none. '
           f'Status colours: {chips}</p>')
    return (key + '<div class="grid-wrap"><table class="grid" aria-label="Feature grid of status by context">'
            f'<thead>{header}</thead><tbody>' + "\n".join(rows)
            + '</tbody><tfoot><tr><th scope="row">Count</th>' + "".join(footer)
            + '</tr></tfoot></table></div>')


def legend():
    statuses = "".join(f'<li>{chip(key)} {meaning}</li>' for key, meaning in STATUS.items())
    return ('<details class="legend"><summary>How to read the marks and status words</summary>'
            '<p><span class="gold">◆</span> The Lean file cites the sources named beside the diamond. '
            '<span class="plain">○</span> No citation is listed for this entry. '
            'The counts in the Lean column show how many declarations have each mark.</p>'
            f'<ul>{statuses}</ul></details>')


def filters(count):
    choices = {"all": "Show all", **{k: CONTEXTS[k] for k in ("a0", "a1", "L1", "L2", "L3")},
               "gaps": f"With gaps ({count})"}
    buttons = "".join(f'<button type="button" data-show="{key}" aria-pressed="{"true" if key == "all" else "false"}">'
                      f'{label}</button>' for key, label in choices.items())
    return f'<div class="filters" role="group" aria-label="Show columns or rows" hidden="hidden">{buttons}</div>'


def gaps(variables):
    parts = ['<div class="gaps"><h3 id="wm-variable-gaps">Gaps by variable</h3>']
    for var in variables:
        if var["gaps"]:
            name = escape(var["id"])
            items = "".join(f'<li>{escape(gap)}</li>' for gap in var["gaps"])
            parts.append(f'<div class="gap" id="gap-{name}"><a href="#{name}">'
                         f'{escape(var["symbol"])} · {escape(var["name"])}</a><ul>{items}</ul></div>')
    return "\n".join(parts) + '</div>'


def fragment(data, anchors, supplement=""):
    variables = data["variables"]
    pins = data["pins"]
    sources = {s["key"]: s["cite"] for s in data["sources"]}
    index = "".join(f'<a href="#{escape(v["id"])}" title="{escape(v["name"])}">'
                    f'{escape(v["id"] if v["id"] in G_TERMS else v["symbol"])}</a>' for v in variables)
    rows = "\n".join(variable_row(v, pins, sources, anchors, supplement) for v in variables)
    revisions = " · ".join(source_link(pins, repo, path, f"{repo} {pins[repo][:10]}")
                           for repo, path in (("mathlib4", "DarkTower/AIF"), ("futon2", "generic/src"),
                                              ("futon2a", "resources/ants-a0-variables.edn")))
    return "\n".join([
        CSS, '<section id="wm-variables" aria-labelledby="wm-variables-title">',
        '<h2 id="wm-variables-title">The variables, A to G</h2>',
        TABS, '<div id="variables-panel" role="tabpanel" aria-labelledby="variables-tab">',
        '<p class="intro">Follow a variable from the literature through Lean to the ants and the three War Machine layers. '
        'A0 shows the updated v2 ant. A1 covers the two-level v3 design and its implemented parts. '
        'Each row carries a compact status line; open a row for sources, examples and provisional values.</p>',
        f'<p class="source">{revisions}</p>',
        f'<nav class="index" aria-label="Variables">{index}<a href="#wm-variable-gaps">Gaps</a></nav>',
        legend(), filters(sum(bool(v["gaps"]) for v in variables)),
        '<table class="vars" aria-labelledby="wm-variables-title"><thead><tr><th scope="col">Variable</th>'
        '<th scope="col">Status · where it is implemented</th></tr></thead><tbody>', rows, '</tbody></table>',
        gaps(variables), '</div>',
        '<div id="grid-panel" role="tabpanel" aria-labelledby="grid-tab" hidden="hidden">',
        grid_table(variables), '</div>',
        SCRIPT.replace("__VARIABLE_IDS__",
                       json.dumps([v["id"] for v in variables], ensure_ascii=False)),
        '</section>',
    ])


def backlinks(variables):
    links = {}
    for var in variables:
        label = var["id"] if var["id"] in G_TERMS else var["symbol"]
        link = f'<a href="#{escape(var["id"])}">{escape(label)}</a>'
        for rid in var["r_numbers"]:
            links.setdefault(rid, []).append(link)
    return links


def supplement_section(text, anchors, data):
    """Use the actual pandoc heading ids in both directions."""
    links = backlinks(data["variables"])
    for rid, anchor in anchors.items():
        if not re.fullmatch(r"R\d+", rid):
            continue
        labels = ", ".join(links.get(rid, [])) or "none listed"
        line = f'<p class="wm-var-back"><b>Variables</b> · {labels}</p>'
        heading = re.compile(r'(<h2[^>]*\bid="' + re.escape(anchor) + r'"[^>]*>.*?</h2>)', re.S)
        text = heading.sub(lambda m: m[1] + line, text, count=1)
    marker = '<h2 id="status-by-row">'
    if marker not in text:
        raise ValueError("Missing status-by-row heading after summary")
    return text.replace(marker, fragment(data, anchors) + "\n" + marker, 1)


def standalone_anchors():
    # Pandoc's R headings are plain ASCII. Match the supplement's anchor convention.
    from wm_paper_outline import anchor
    return {rid: anchor(rid, title) for rid, title in
            re.findall(r"^## (R\d+)\. (.+)$", SUPPLEMENT.read_text(), re.M)}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--data", type=Path, default=DATA)
    parser.add_argument("--standalone", action="store_true")
    parser.add_argument("--grid", action="store_true",
                        help="Write just the feature grid as a standalone page.")
    parser.add_argument("-o", "--output", type=Path)
    args = parser.parse_args()
    data = json.loads(args.data.read_text(encoding="utf-8"))
    if args.grid:
        html = ('<!DOCTYPE html><html lang="en"><head><meta charset="utf-8"/>'
                '<meta name="viewport" content="width=device-width, initial-scale=1"/>'
                '<title>Feature grid · The variables, A to G · War Machine</title>'
                '<style>body{margin:0 4% 4rem;background:white}</style></head>'
                '<body><main>' + CSS +
                '<section id="wm-variables" aria-labelledby="wm-variables-title">'
                '<h2 id="wm-variables-title">Feature grid · the variables, A to G</h2>'
                + grid_table(data["variables"], "wm-lean-supplement.html") + '</section></main></body></html>')
    else:
        html = fragment(data, standalone_anchors(), "wm-lean-supplement.html")
        if args.standalone:
            html = ('<!DOCTYPE html><html lang="en"><head><meta charset="utf-8"/>'
                    '<meta name="viewport" content="width=device-width, initial-scale=1"/>'
                    '<title>The variables, A to G · War Machine</title>'
                    '<style>body{margin:0 4% 4rem;background:white}</style></head>'
                    f'<body><main>{html}</main></body></html>')
    if args.output:
        args.output.write_text(html, encoding="utf-8")
    else:
        print(html)


if __name__ == "__main__":
    main()
