"""Fits the CoolSpot microclimate offset model and writes its coefficients into Microclimate.kt.

The model predicts how much hotter or cooler a spot on campus feels than the single
campus-wide reading Open-Meteo gives us, from two things we already know on the phone:
how shaded the spot is, and the time of day (plus the UV index).

There is no field data yet, so we train on SYNTHETIC CALIBRATION DATA: for a set of
environment types with plausible shade factors, we simulate the local temperature offset
across the day with a simple physical story plus noise. The generator is deliberately a bit
richer (and noisier) than the linear model, so the fit is a genuine approximation, not an
echo of a lookup table. Treat the result as a calibration prior to be replaced the moment
real thermometer walks or sensor logs exist -- the fitting code stays the same.

Usage: python build_microclimate.py ../app/src/main/java/com/um/coolspot/data/Microclimate.kt
Map data assumptions are ours; weather at run time is from Open-Meteo.
"""
import math
import random
import sys

# Environment types around campus and how much sun each blocks (0 = full open sky, 1 = full shade).
ENVIRONMENTS = {
    "open plaza": 0.05,
    "road / car park": 0.08,
    "exposed footpath": 0.25,
    "building shadow": 0.60,
    "tree-lined path": 0.65,
    "dense tree cover": 0.78,
    "covered walkway": 0.90,
}

# Coefficients of the synthetic generator (the "true" physics we pretend to measure).
SUN_HEATS_OPEN_GROUND = 6.2   # deg C an open spot gains in full midday sun
UV_ADDS_ON_OPEN = 1.4         # extra deg C per unit of normalised UV, on open ground
SHADE_COOLS_IN_DAY = 2.6      # deg C that shade actively shaves off during the day
OPEN_COOLS_AT_NIGHT = -0.9    # open spots radiate heat away after dark (slightly cooler)
NOISE_C = 0.45                # sensor-like scatter


def solar_load(hour):
    """Daytime solar-load factor in [0, 1]: 0 before dawn / after dusk, peak near 13:00."""
    return max(0.0, math.sin(math.pi * (hour - 6.0) / 12.0))


def synthetic_delta(shade, hour, uv, rng):
    openness = 1.0 - shade
    solar = solar_load(hour)
    uv_norm = uv / 11.0
    night = 1.0 - solar
    delta = (
        SUN_HEATS_OPEN_GROUND * openness * solar
        + UV_ADDS_ON_OPEN * uv_norm * openness
        - SHADE_COOLS_IN_DAY * shade * solar
        + OPEN_COOLS_AT_NIGHT * openness * night
    )
    return delta + rng.gauss(0.0, NOISE_C)


def features(shade, hour, uv):
    openness = 1.0 - shade
    solar = solar_load(hour)
    return [1.0, openness, solar, openness * solar, uv / 11.0]


def fit(rows):
    """Ordinary least squares via the normal equations (keeps this dependency-free)."""
    cols = len(rows[0][0])
    ata = [[0.0] * cols for _ in range(cols)]
    atb = [0.0] * cols
    for x, y in rows:
        for i in range(cols):
            atb[i] += x[i] * y
            for j in range(cols):
                ata[i][j] += x[i] * x[j]
    return solve(ata, atb)


def solve(a, b):
    n = len(b)
    m = [row[:] + [b[i]] for i, row in enumerate(a)]
    for col in range(n):
        pivot = max(range(col, n), key=lambda r: abs(m[r][col]))
        m[col], m[pivot] = m[pivot], m[col]
        p = m[col][col]
        m[col] = [v / p for v in m[col]]
        for r in range(n):
            if r != col:
                f = m[r][col]
                m[r] = [v - f * m[col][k] for k, v in enumerate(m[r])]
    return [m[i][n] for i in range(n)]


def main(target):
    rng = random.Random(7)
    rows = []
    for shade in ENVIRONMENTS.values():
        for _ in range(60):                      # replicate for noise
            hour = rng.uniform(0, 24)
            uv = max(0.0, solar_load(hour) * 11.0 + rng.gauss(0, 1.2))
            x = features(shade, hour, uv)
            y = synthetic_delta(shade, hour, uv, rng)
            rows.append((x, y))

    coef = fit(rows)
    mean_y = sum(y for _, y in rows) / len(rows)
    ss_tot = sum((y - mean_y) ** 2 for _, y in rows)
    ss_res = sum((y - sum(c * xi for c, xi in zip(coef, x))) ** 2 for x, y in rows)
    r2 = 1 - ss_res / ss_tot
    names = ["intercept", "openness", "solar", "openness*solar", "uv_norm"]
    print(f"Fitted on {len(rows)} synthetic samples, R^2 = {r2:.3f}")
    for n, c in zip(names, coef):
        print(f"  {n:16s} {c:+.4f}")

    kt = '''package com.um.coolspot.data

import kotlin.math.PI
import kotlin.math.max
import kotlin.math.sin

/**
 * Predicts how much hotter or cooler a spot feels than the campus-wide weather reading, from how
 * shaded it is and the time of day. Used to bias cool routes towards cover and to tint the map.
 *
 * Coefficients are a LINEAR REGRESSION fitted offline by tools/build_microclimate.py on synthetic
 * calibration data (R^2 = @R2@ there). They are calibration priors, not field measurements;
 * re-run that script on real thermometer or sensor data to replace them without touching this file's
 * shape. Everything here runs on the phone with no network.
 */
object Microclimate {

    // delta_C = INTERCEPT + W_OPENNESS*openness + W_SOLAR*solar + W_OPEN_SOLAR*openness*solar + W_UV*uvNorm
    private const val INTERCEPT = @C0@
    private const val W_OPENNESS = @C1@
    private const val W_SOLAR = @C2@
    private const val W_OPEN_SOLAR = @C3@
    private const val W_UV = @C4@

    /** How shaded each walkway surface is, 0 = open to the sky, 1 = fully under cover. */
    fun shadeFactor(kind: WalkKind): Double = when (kind) {
        WalkKind.COVERED -> 0.90
        WalkKind.PATH -> 0.25
        WalkKind.STEPS -> 0.20
        WalkKind.ROAD -> 0.08
    }

    /** Daytime solar-load factor in [0, 1]: 0 before dawn and after dusk, peak near 13:00. */
    fun solarLoad(hour: Int): Double = max(0.0, sin(PI * (hour - 6.0) / 12.0))

    /** Predicted local temperature offset in degrees C above (or below) the campus-wide reading. */
    fun deltaC(shade: Double, hour: Int, uvIndex: Double): Double {
        val openness = 1.0 - shade
        val solar = solarLoad(hour)
        return INTERCEPT + W_OPENNESS * openness + W_SOLAR * solar +
            W_OPEN_SOLAR * openness * solar + W_UV * (uvIndex / 11.0)
    }

    /** How many degrees hotter this surface is than being under cover right now (never negative). */
    fun extraHeatC(kind: WalkKind, hour: Int, uvIndex: Double): Double =
        max(0.0, deltaC(shadeFactor(kind), hour, uvIndex) - deltaC(shadeFactor(WalkKind.COVERED), hour, uvIndex))
}
'''
    kt = (kt.replace("@R2@", f"{r2:.2f}")
            .replace("@C0@", f"{coef[0]:.5f}").replace("@C1@", f"{coef[1]:.5f}")
            .replace("@C2@", f"{coef[2]:.5f}").replace("@C3@", f"{coef[3]:.5f}")
            .replace("@C4@", f"{coef[4]:.5f}"))
    with open(target, "w", encoding="utf8", newline="\n") as f:
        f.write(kt)
    print(f"Wrote {target}")


if __name__ == "__main__":
    main(sys.argv[1])
