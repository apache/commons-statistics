/*
 * Licensed to the Apache Software Foundation (ASF) under one or more
 * contributor license agreements.  See the NOTICE file distributed with
 * this work for additional information regarding copyright ownership.
 * The ASF licenses this file to You under the Apache License, Version 2.0
 * (the "License"); you may not use this file except in compliance with
 * the License.  You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.apache.commons.statistics.distribution;

/**
 * Utility class used by various distributions to accurately compute their
 * respective probability mass functions. The implementation for this class is
 * based on Catherine Loader's
 * <a href="https://www.r-project.org/doc/reports/CLoader-dbinom-2002.pdf">dbinom</a> routines.
 *
 * <p>This class is not intended to be called directly.
 *
 * <h2>Implementation notes</h2>
 *
 * <p>The saddle point expansion computes the binomial probability as:
 * <pre>
 * p(x; n, p) = sqrt(n / (2 pi x (n - x))) exp(d(n) - d(x) - d(n - x) - D(x; n, p))
 * </pre>
 *
 * <p>where {@code d(n) = log(n!) - log(sqrt(2 pi n) (n/e)^n)} is the Stirling error and
 * {@code D(x; n, p) = D0(x, np) + D0(n - x, nq)} is the deviance with
 * {@code D0(x, M) = x log(x / M) + M - x}. The implementation differs from the
 * reference code in the paper:
 *
 * <ul>
 * <li>The logarithm of the probability is computed. The terms are summed in order of
 * magnitude, and the factor {@code 2 pi} is applied after the exact integer product
 * {@code x (n - x)}. The result is unchanged when the arguments are reflected:
 * {@code f(x; n, p, q) = f(n - x; n, q, p)}. The reference computes {@code 2 pi x (n - x)}
 * from left to right which is not symmetric.
 * <li>The Stirling error is tabulated for {@code n <= 30} (the reference uses
 * {@code n <= 15}). Larger {@code n} use 5 terms of the series (the reference uses
 * fewer terms above 35, 80 and 500). The series truncated at 5 terms converges in double
 * precision from {@code n = 28}. For {@code n < 28} the truncated series is increasingly
 * less accurate as an approximation of the Stirling error, reaching 124 ULP difference at
 * {@code n = 16}; the absolute error is small and has limited effect on the result.
 * <li>The deviance part {@code D0(x, M)} uses the series expansion for
 * {@code |v| < 0.5}, where {@code v = (x - M) / (x + M)} (the reference uses
 * {@code |v| < 0.1}). The direct formula has cancellation close to the threshold.
 * <li>The special cases {@code x = 0} and {@code x = n} compute {@code n log(q)} and
 * {@code n log(p)} using {@code log1p} of the smaller of {@code p} and {@code q}. This
 * avoids the logarithm of a rounded value close to 1. The reference computes
 * {@code n log(1 - p)} and {@code n log(p)}.
 * <li>For the binomial distribution the means {@code np} and {@code n(1 - p)} can be
 * supplied as double-double numbers. This avoids rounding of {@code np} and of
 * {@code q = 1 - p}. The probability of failure {@code q} is then not required.
 * <li>A bimodal distribution is not detected. The reference does not detect a bimodal
 * distribution. The caller is responsible for equality at the two modes if required.
 * </ul>
 */
final class SaddlePointExpansionUtils {
    /** 2 &pi;. */
    private static final double TWO_PI = 2 * Math.PI;
    /** Reciprocals {@code 1 / (2j + 1)} for the series expansion of the deviance part.
     * The series for {@code |v| < 0.5} converges in double precision before term 32. */
    private static final double[] RECIPROCAL_2J1 = new double[32];

    static {
        for (int j = 0; j < RECIPROCAL_2J1.length; j++) {
            RECIPROCAL_2J1[j] = 1.0 / (2 * j + 1);
        }
    }

    /**
     * Exact Stirling expansion error for integers:
     * {@code d(n) = log(n!) - log(sqrt(2 pi n) (n/e)^n)}.
     *
     * <p>The Stirling series to approximate n! is:
     * <pre>
     * n! ~ sqrt(2pi*n) (n/e)^n (1 + 1/(12n) + 1/(288n^2) - 139/(51840n^3) ...)
     * </pre>
     *
     * <p>This tabulates the natural logarithm of the correction factor (1 + 1/(12n) + ...).
     *
     * <p>At large n the correction factor is approximated using the Euler-Maclaurin
     * approximation to the logarithm truncated at 5 terms.
     */
    private static final double[] EXACT_STIRLING_ERRORS = {
        0.0, // 0
        0.0810614667953272582196702, // 1
        0.0413406959554092940938221, // 2
        0.02767792568499833914878929, // 3
        0.02079067210376509311152277, // 4
        0.01664469118982119216319487, // 5
        0.01387612882307074799874573, // 6
        0.01189670994589177009505572, // 7
        0.010411265261972096497478567, // 8
        0.009255462182712732917728637, // 9
        0.008330563433362871256469318, // 10
        0.007573675487951840794972024, // 11
        0.006942840107209529865664152, // 12
        0.006408994188004207068439631, // 13
        0.005951370112758847735624416, // 14
        0.005554733551962801371038690, // 15
        0.005207655919609640440717997, // 16
        0.004901395948434737860716818, // 17
        0.004629153749334028592427213, // 18
        0.004385560249232324268287736, // 19
        0.004166319691996922457462923, // 20
        0.003967954218640859617287637, // 21
        0.003787618068444434577866677, // 22
        0.003622960224683094707381198, // 23
        0.003472021382978766962945115, // 24
        0.003333155636728092875807019, // 25
        0.003204970228055038011184157, // 26
        0.003086278682608777063256241, // 27
        0.002976063983550408826021163, // 28
        0.002873449362352466387552351, // 29
        0.002777674929752693603594904, // 30
    };

    /**
     * Forbid construction.
     */
    private SaddlePointExpansionUtils() {}

    /**
     * Compute the error of Stirling's series at the given value.
     * <p>
     * References:
     * <ol>
     * <li>Eric W. Weisstein. "Stirling's Series." From MathWorld--A Wolfram Web
     * Resource. <a target="_blank"
     * href="https://mathworld.wolfram.com/StirlingsSeries.html">
     * https://mathworld.wolfram.com/StirlingsSeries.html</a></li>
     * </ol>
     *
     * <p>Note: This function has been modified for integer {@code z}.</p>
     *
     * @param z Value at which the function is evaluated.
     * @return the Stirling's series error.
     */
    static double getStirlingError(int z) {
        if (z < EXACT_STIRLING_ERRORS.length) {
            return EXACT_STIRLING_ERRORS[z];
        }
        // The table is used for n <= 30.
        // At large n the correction is computed using the Euler-Maclaurin approximation.
        // The series converges in double precision using 5 terms from n = 28.
        // 1/(12n) - 1/(360n^3) + 1/(1260n^5) - 1/(1680n^7) + 1/(1188n^9).
        // Each coefficient ck for ck * n^-{2k-1} is B_{2k} / (2k(2k-1)) where B_{2k}
        // is a Bernoulli number.
        final double z2 = (double) z * z;
        return (0.083333333333333333333 -
                   (0.00277777777777777777778 -
                       (0.00079365079365079365079365 -
                           (0.000595238095238095238095238 -
                               0.0008417508417508417508417508 /
                               z2) / z2) / z2) / z2) / z;
    }

    /**
     * A part of the deviance portion of the saddle point approximation.
     * <p>
     * References:
     * <ol>
     * <li>Catherine Loader (2000). "Fast and Accurate Computation of Binomial
     * Probabilities.". <a target="_blank"
     * href="https://www.r-project.org/doc/reports/CLoader-dbinom-2002.pdf">
     * https://www.r-project.org/doc/reports/CLoader-dbinom-2002.pdf</a></li>
     * <li>Martin Mächler (2021). "log1pmx(), bd0(), stirlerr() - Computing Poisson,
     * Binomial, Gamma Probabilities in R". <a target="_blank"
     * href="https://cran.r-project.org/web/packages/DPQ/vignettes/log1pmx-etc.pdf">
     * https://cran.r-project.org/web/packages/DPQ/vignettes/log1pmx-etc.pdf</a></li>
     * </ol>
     *
     * <p>Note: This function has been modified for integer {@code x}.</p>
     *
     * <p>The deviance part {@code x log(x / mu) + mu - x} is computed using a series
     * expansion in {@code v = (x - mu) / (x + mu)} when {@code |v| < 0.5}; otherwise
     * it is computed directly. The original algorithm used the series for
     * {@code |v| < 0.1}. The direct formula has cancellation close to this
     * threshold which is avoided using the series over a wider range.</p>
     *
     * <p>The same issue was addressed in R by rewriting the direct formula using
     * {@code t = (x - mu) / mu} as {@code mu * (log1pmx(t) + t * log1p(t))}, where
     * {@code log1pmx(t) = log(1 + t) - t} (see Mächler 2021). The solution here is
     * effectively the same: the series is the expansion of
     * {@code log1p(t) = 2 atanh(t / (2 + t))} with {@code v = t / (2 + t)}, which is
     * used over a wider range.</p>
     *
     * @param x Value at which the function is evaluated.
     * @param mu Average.
     * @return a part of the deviance.
     */
    static double getDeviancePart(int x, double mu) {
        // Series for |v| < 0.5. Terms decrease by at least a factor v^2 < 1/4.
        // Term j relative to the sum is below 4 * (1/4)^j: this is below 2^-53 for
        // j >= 28. The loop limit on j is a safeguard for the size of the table.
        if (Math.abs(x - mu) < 0.5 * (x + mu)) {
            final double d = x - mu;
            double v = d / (x + mu);
            double s1 = v * d;
            double s = Double.NaN;
            double ej = 2.0 * x * v;
            v *= v;
            int j = 1;
            while (s1 != s && j < RECIPROCAL_2J1.length) {
                s = s1;
                ej *= v;
                // ej / ((j * 2) + 1)
                s1 = s + ej * RECIPROCAL_2J1[j];
                ++j;
            }
            return s1;
        } else if (x == 0) {
            return mu;
        }
        final double ratio = x / mu;
        // Avoid overflow of the ratio when mu is sub-normal
        final double logRatio = ratio == Double.POSITIVE_INFINITY ?
            Math.log(x) - Math.log(mu) :
            Math.log(ratio);
        return x * logRatio + mu - x;
    }

    /**
     * A part of the deviance portion of the saddle point approximation using a
     * double-double mean {@code mu + muLo} where {@code muLo = r * mu}.
     *
     * <p>The deviance part {@code D(x, mu) = x log(x / mu) + mu - x} is computed at the
     * high part of the mean and corrected to first order for the low part:
     * <pre>
     * D(x, mu + muLo) ~ D(x, mu) + muLo * (1 - x / mu)
     *                 = D(x, mu) + r * (mu - x)
     * </pre>
     *
     * <p>The omitted second order term is {@code x r^2 / 2} with {@code |r| <= 2^-53},
     * and is not significant.
     *
     * @param x Value at which the function is evaluated.
     * @param mu Average (high part).
     * @param r Low part of the average relative to the high part.
     * @return a part of the deviance.
     * @see #getDeviancePart(int, double)
     */
    private static double getDeviancePart(int x, double mu, double r) {
        return getDeviancePart(x, mu) + r * (mu - x);
    }

    /**
     * Compute the logarithm of the PMF for a binomial distribution
     * using the saddle point expansion.
     *
     * <p>The special cases {@code x = 0} and {@code x = n} are mirror images
     * in {@code p} and {@code q}. This supports exact symmetry when the arguments
     * are reflected: {@code f(x; n, p, q) = f(n - x; n, q, p)}.
     *
     * <p>Note: A bimodal distribution is not detected. The two modes may not compute
     * the same value. The caller is responsible for equality at the modes if required.
     * Detection of a bimodal distribution using {@code (n + 1) * p} and evaluation of one
     * mode is not symmetric when the arguments are reflected.
     *
     * @param x Value at which the probability is evaluated.
     * @param n Number of trials.
     * @param p Probability of success.
     * @param q Probability of failure (1 - p).
     * @return log(p(x)).
     */
    static double logBinomialProbability(int x, int n, double p, double q) {
        // Handle special cases x=0, x=n.
        // Otherwise log(x * (n-x) * 2pi) = -infinity.
        if (x == 0 || x == n) {
            return logBinomialProbabilityEnd(x, n, p, q);
        }
        return logBinomialProbabilityInterior(x, n,
            getDeviancePart(x, n * p), getDeviancePart(n - x, n * q));
    }

    /**
     * Compute the logarithm of the PMF for a binomial distribution
     * using the saddle point expansion.
     *
     * <p>The mean number of successes {@code mu1 = n * p} and failures
     * {@code mu2 = n * (1 - p)} are provided as double-double numbers. The high part of
     * {@code mu1} must be {@code n * p}. The low part of each mean is provided relative to
     * the high part: {@code r = lo / hi} (zero if the high part is zero). Use of the exact
     * means avoids error from rounding {@code n * p}, and from rounding {@code q = 1 - p},
     * when computing the deviance.
     * The special cases {@code x = 0} and {@code x = n} use {@code q = 1 - p} only
     * when it is exact ({@code p >= 0.5}).
     *
     * <p>Note: A bimodal distribution is not detected. The two modes may not compute
     * the same value. The caller is responsible for equality at the modes if required.
     *
     * @param x Value at which the probability is evaluated.
     * @param n Number of trials.
     * @param p Probability of success.
     * @param r1 Relative low part of the mean number of successes (n * p).
     * @param mu2 High part of the mean number of failures (n * (1 - p)).
     * @param r2 Relative low part of the mean number of failures (n * (1 - p)).
     * @return log(p(x)).
     */
    static double logBinomialProbability(int x, int n, double p,
                                         double r1, double mu2, double r2) {
        // Handle special cases x=0, x=n.
        // Otherwise log(x * (n-x) * 2pi) = -infinity.
        if (x == 0 || x == n) {
            // q = 1 - p is rounded for p < 0.5 but is then not used as p < q.
            return logBinomialProbabilityEnd(x, n, p, 1 - p);
        }
        return logBinomialProbabilityInterior(x, n,
            getDeviancePart(x, n * p, r1), getDeviancePart(n - x, mu2, r2));
    }

    /**
     * Compute the logarithm of the PMF for a binomial distribution
     * for the special cases {@code x = 0} and {@code x = n}:
     * {@code n log(q)} and {@code n log(p)}.
     *
     * <p>The logarithm is computed using {@code log1p} of the smaller of {@code p}
     * and {@code q}. This avoids the logarithm of a rounded value close to 1.
     * The two cases are mirror images in {@code p} and {@code q}. This supports exact
     * symmetry when the arguments are reflected: {@code f(x; n, p, q) = f(n - x; n, q, p)}.
     *
     * @param x Value at which the probability is evaluated ({@code 0} or {@code n}).
     * @param n Number of trials.
     * @param p Probability of success.
     * @param q Probability of failure (1 - p).
     * @return log(p(x)).
     */
    private static double logBinomialProbabilityEnd(int x, int n, double p, double q) {
        if (n == 0) {
            // Avoid 0 * log(0) = NaN
            return 0;
        }
        // Add to 0 avoids returning -0.0 for p=0.0 or p=1.0
        if (x == 0) {
            return 0.0 + n * (p <= q ? Math.log1p(-p) : Math.log(q));
        }
        return 0.0 + n * (q <= p ? Math.log1p(-q) : Math.log(p));
    }

    /**
     * Compute the logarithm of the PMF for a binomial distribution
     * using the saddle point expansion for {@code 0 < x < n}.
     *
     * <p>The deviance parts are computed by the caller.
     *
     * @param x Value at which the probability is evaluated.
     * @param n Number of trials.
     * @param d1 Deviance part for the successes: {@code D0(x, n * p)}.
     * @param d2 Deviance part for the failures: {@code D0(n - x, n * q)}.
     * @return log(p(x)).
     */
    private static double logBinomialProbabilityInterior(int x, int n, double d1, double d2) {
        // Sum terms in magnitude order. All are positive.
        // This will respect symmetry in the binomial distribution.
        // Larger n has a smaller Stirling error.
        double ret = getStirlingError(n);
        final double t1 = getStirlingError(x);
        final double t2 = getStirlingError(n - x);
        // This uses conditional load statements rather than explicit branches
        ret -= t1 < t2 ? t1 : t2;
        ret -= t1 < t2 ? t2 : t1;

        // Multiply x * (n - x) first to respect symmetry
        // Smallest when x = 1 = log(2pi * (n-1) / n) / 2 ~ log(2pi) / 2 ~ 0.91
        // Largest when x = n-x = n/2 ~ log(2pi * n/4) / 2 ~ log(pi * n/2)
        // This can be smaller or larger than the deviance parts
        final double f = ((double) x * (n - x) * TWO_PI) / n;
        final double t5 = 0.5 * Math.log(f);

        // Sum remaining terms in magnitude order
        final double t3 = d1 < d2 ? d1 : d2;
        final double t4 = d1 < d2 ? d2 : d1;
        if (t5 < t4) {
            if (t5 < t3) {
                return ret - t5 - t3 - t4;
            }
            return ret - t3 - t5 - t4;
        }
        return ret - t3 - t4 - t5;
    }
}
