#!/usr/bin/env python3
"""Exact rational numbers for RationalCheckKinds' precision example."""

from fractions import Fraction

log_a0 = Fraction(-109861, 100000)  # stored ln(1/3)
log_a1 = Fraction(-40547, 100000)   # stored ln(2/3)
settled = (Fraction(1, 5), Fraction(4, 5))
received = (Fraction(0), Fraction(1))
target_rate = Fraction(1, 2)

settled_term = sum((t - v) * l for t, v, l in
                   zip(settled, received, (log_a0, log_a1)))
rate0 = target_rate - settled_term

prior = (Fraction(1, 3), Fraction(2, 3))
prior_term = sum((t - v) * l for t, v, l in
                 zip(prior, received, (log_a0, log_a1)))

print(f"settled-term {settled_term}")
print(f"rate0 {rate0}")
print(f"settled-rate {rate0 + settled_term}")
print(f"prior-tempered-rate {rate0 + prior_term}")
print(f"omitted-term-rate {rate0}")
