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
 * based on the Catherine Loader's
 * <a href="https://www.herine.net/stat/software/dbinom.html">dbinom</a> routines.
 *
 * This class is not intended to be called directly.
 */
final class SaddlePointExpansionUtils {
    /** 2 &pi;. */
    private static final double TWO_PI = 2 * Math.PI;
    /** 1/10. */
    private static final double ONE_TENTH = 0.1;

    /** Exact Stirling expansion error for integers. */
    private static final double[] EXACT_STIRLING_ERRORS = {
        0.0, /* 0.0 */
        0.0810614667953272582196702, /* 1.0 */
        0.0413406959554092940938221, /* 2.0 */
        0.02767792568499833914878929, /* 3.0 */
        0.02079067210376509311152277, /* 4.0 */
        0.01664469118982119216319487, /* 5.0 */
        0.01387612882307074799874573, /* 6.0 */
        0.01189670994589177009505572, /* 7.0 */
        0.010411265261972096497478567, /* 8.0 */
        0.009255462182712732917728637, /* 9.0 */
        0.008330563433362871256469318, /* 10.0 */
        0.007573675487951840794972024, /* 11.0 */
        0.006942840107209529865664152, /* 12.0 */
        0.006408994188004207068439631, /* 13.0 */
        0.005951370112758847735624416, /* 14.0 */
        0.005554733551962801371038690 /* 15.0 */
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
     * href="https://www.herine.net/stat/papers/dbinom.pdf">
     * http://www.herine.net/stat/papers/dbinom.pdf</a></li>
     * </ol>
     *
     * <p>Note: This function has been modified for integer {@code x}.</p>
     *
     * @param x Value at which the function is evaluated.
     * @param mu Average.
     * @return a part of the deviance.
     */
    static double getDeviancePart(int x, double mu) {
        if (Math.abs(x - mu) < 0.1 * (x + mu)) {
            final double d = x - mu;
            double v = d / (x + mu);
            double s1 = v * d;
            double s = Double.NaN;
            double ej = 2.0 * x * v;
            v *= v;
            int j = 1;
            while (s1 != s) {
                s = s1;
                ej *= v;
                s1 = s + ej / ((j * 2) + 1);
                ++j;
            }
            return s1;
        } else if (x == 0) {
            return mu;
        }
        return x * Math.log(x / mu) + mu - x;
    }

    /**
     * Compute the logarithm of the PMF for a binomial distribution
     * using the saddle point expansion.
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
        if (x == 0) {
            if (p < ONE_TENTH) {
                // Subtract from 0 avoids returning -0.0 for p=0.0
                return 0.0 - getDeviancePart(n, n * q) - n * p;
            } else if (n == 0) {
                return 0;
            }
            return n * Math.log(q);
        } else if (x == n) {
            if (q < ONE_TENTH) {
                // Subtract from 0 avoids returning -0.0 for p=1.0
                return 0.0 - getDeviancePart(n, n * p) - n * q;
            }
            return n * Math.log(p);
        }

        // 0 < x < n
        // Edge case: Handle a bimodal distribution.
        // The mode is ceil((n+1)*p) - 1 or floor((n+1)*p). When
        // (n+1)*p is an integer the distribution has two modes.
        // Test if the upper mode = x and compute for lower mode x-1.
        // This cannot decrement x and continue as it may create 0.
        // This does not catch an upper mode = n as it will have
        // been handled above. So also check if the mode is n and x
        // is the lower mode. Note if p=0 this cannot match x as
        // it is non-zero; if p=1 it cannot match n. So this
        // is bimodal only when p in (0, 1).
        final double mode = (n + 1.0) * p;
        if (mode == x || mode == n && n == x + 1) {
            // Call again as the entry handles special cases.
            // The result is an upper mode is evaluated as a lower mode;
            // or if the upper mode is n, the lower mode is evaluated as
            // an upper mode.
            return logBinomialProbability(mode == x ? x - 1 : n, n, p, q);
        }

        // Sum terms in magnitude order. All are positive.
        // This will respect symmetry in the binomial distribution.
        // Larger n has a smaller Stirling error.
        double ret = getStirlingError(n);
        final double t1 = getStirlingError(x);
        final double t2 = getStirlingError(n - x);
        // This uses conditional load statements rather than explicit branches
        ret -= t1 < t2 ? t1 : t2;
        ret -= t1 < t2 ? t2 : t1;

        double t3 = getDeviancePart(x, n * p);
        double t4 = getDeviancePart(n - x, n * q);

        // Multiply x * (n - x) first to respect symmetry
        // Smallest when x = 1 = log(2pi * (n-1) / n) / 2 ~ log(2pi) / 2 ~ 0.91
        // Largest when x = n-x = n/2 ~ log(2pi * n/4) / 2 ~ log(pi * n/2)
        // This can be smaller or larger than the deviance parts
        final double f = ((double) x * (n - x) * TWO_PI) / n;
        final double t5 = 0.5 * Math.log(f);

        // Sum remaining terms in magnitude order
        if (t4 < t3) {
            final double t = t4;
            t4 = t3;
            t3 = t;
        }
        if (t5 < t4) {
            if (t5 < t3) {
                return ret - t5 - t3 - t4;
            }
            return ret - t3 - t5 - t4;
        }
        return ret - t3 - t4 - t5;
    }
}
