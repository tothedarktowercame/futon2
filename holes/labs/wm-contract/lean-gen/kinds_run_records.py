#!/usr/bin/env python3
"""Compute the rational data used by RationalCheckKindsExample."""

from fractions import Fraction as Q
import math


def q4(x: float) -> Q:
    return Q(round(10000 * x), 10000)


az = (Q(365, 1000), Q(635, 1000))
whole = (az[0] / 2, az[0] / 2, az[1] / 2, az[1] / 2)
pref = (Q(1, 4),) * 4
risk = sum(float(p) * math.log(float(p / c)) for p, c in zip(whole, pref))
ambiguity = -sum(float(p) * math.log(float(p)) for p in whole)
log_evidence = math.log(float(az[1]))
log_a = (Q(-13862, 10000), Q(-2877, 10000))
settled = (Q(1, 4), Q(3, 4))
point = (Q(0), Q(1))
rate_term = sum((t - v) * l for t, v, l in zip(settled, point, log_a))

for name, value in (
    ("A-low", whole[0]),
    ("A-high", whole[2]),
    ("log-A-low", q4(math.log(float(whole[0])))),
    ("log-A-high", q4(math.log(float(whole[2])))),
    ("risk", q4(risk)),
    ("ambiguity", q4(ambiguity)),
    ("G", q4(risk + ambiguity)),
    ("log-evidence", q4(log_evidence)),
    ("F0", q4(-log_evidence)),
    ("F1", q4(-2 * log_evidence)),
    ("settled-rate-term", rate_term),
    ("settled-rate", Q(2) + 2 * rate_term),
):
    print(f"{name}: {value}")
