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
spread = (Q(1, 2), Q(1, 2))
spread_lik = math.sqrt(float(az[0] * az[1]))
spread_term = sum((t - v) * l for t, v, l in zip(az, spread, log_a))
prior_point_term = sum((t - v) * l for t, v, l in zip(az, point, log_a))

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
    ("spread-likelihood", q4(spread_lik)),
    ("spread-log-evidence", q4(math.log(spread_lik))),
    ("spread-F0", q4(-math.log(spread_lik))),
    ("spread-F1", q4(-math.log(spread_lik) - log_evidence)),
    ("spread-settled-rate", Q(2) + spread_term + prior_point_term),
):
    print(f"{name}: {value}")


# P6g: a tight record.  Both likelihood rows are uniform, the unmuted
# exponent is one, and its received vector is the same uniform row.  Hence
# the settled rate contribution is exactly zero and rate0 = rate = zeta = 1.
# LogCert needs more terms, rather than a loose final tolerance, to certify
# ln(1/2).
tight_delta = Q(1, 200)
tight_delta_log = Q(1, 2000)
tight_epsilon = Q(1, 20)
tight_terms = 4096
tight_log_half = Q(-6931, 10000)
tight_rate_slack = 8 * tight_delta * (abs(tight_log_half) + tight_delta_log)

for name, value in (
    ("tight-delta", tight_delta),
    ("tight-delta-log", tight_delta_log),
    ("tight-epsilon", tight_epsilon),
    ("tight-terms", tight_terms),
    ("tight-log-half", tight_log_half),
    ("tight-rate-slack", tight_rate_slack),
    ("tight-F0", -tight_log_half),
    ("tight-F1", -2 * tight_log_half),
    ("tight-ambiguity", -2 * tight_log_half),
    ("wrong-settled-exponent", Q(11, 10)),
    ("wrong-settled-weight", Q(46652, 100000)),
):
    print(f"{name}: {value}")
