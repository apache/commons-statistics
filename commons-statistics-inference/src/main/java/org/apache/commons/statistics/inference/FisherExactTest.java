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
package org.apache.commons.statistics.inference;

import java.util.Objects;
import org.apache.commons.statistics.distribution.HypergeometricDistribution;

/**
 * Implements Fisher's exact test.
 *
 * <p>Performs an exact test for the statistical significance of the association (contingency)
 * between two kinds of categorical classification.
 *
 * <p>Fisher's test applies in the case that the row sums and column sums are fixed in advance
 * and not random.
 *
 * <p><strong>Note:</strong> The p-value is computed using the hypergeometric
 * distribution conditioned on the table margins. The computation sums the probability
 * mass function over the support of the distribution; the run time of
 * {@link #test(int[][]) test} scales linearly with the magnitude of the table entries
 * and a table with a sum approaching 2<sup>31</sup> may require in the order of
 * 10<sup>9</sup> function evaluations. Take this cost into account when the table
 * counts are derived from untrusted input, and bound the table sum accordingly.
 *
 * <p>The two-sided p-value requires comparison of the probability of each possible table with the
 * probability of the input table. If the sum of the table is at most 56 the comparison is exact.
 * For a larger table the probabilities have rounding error; a table with the same probability as
 * the input table may not be identified as equal, and the p-value can depend on this rounding.
 *
 * @see <a href="https://en.wikipedia.org/wiki/Fisher%27s_exact_test">Fisher&#39;s exact test (Wikipedia)</a>
 * @since 1.1
 */
public final class FisherExactTest {
    /** Default instance. */
    private static final FisherExactTest DEFAULT = new FisherExactTest(AlternativeHypothesis.TWO_SIDED);

    /** Alternative hypothesis. */
    private final AlternativeHypothesis alternative;

    /** Create an instance.
     * @param alternative Alternative hypothesis.
     */
    private FisherExactTest(AlternativeHypothesis alternative) {
        this.alternative = alternative;
    }

    /**
     * Return an instance using the default options.
     *
     * <ul>
     * <li>{@link AlternativeHypothesis#TWO_SIDED}</li>
     * </ul>
     *
     * @return default instance
     */
    public static FisherExactTest withDefaults() {
        return DEFAULT;
    }

    /**
     * Return an instance with the configured alternative hypothesis.
     *
     * @param v Value.
     * @return an instance
     */
    public FisherExactTest with(AlternativeHypothesis v) {
        return new FisherExactTest(Objects.requireNonNull(v));
    }

    /**
     * Compute the prior odds ratio for the 2-by-2 contingency table. This is the
     * "sample" or "unconditional" maximum likelihood estimate. For a table of:
     *
     * <p>\[ \left[ {\begin{array}{cc}
     *         a &amp; b \\
     *         c &amp; d \\
     *       \end{array} } \right] \]
     *
     * <p>this is:
     *
     * <p>\[ r = \frac{a d}{b c} \]
     *
     * <p>Special cases:
     * <ul>
     * <li>If the denominator is zero, the value is {@linkplain Double#POSITIVE_INFINITY infinity}.</li>
     * <li>If a row or column sum is zero, the value is {@link Double#NaN NaN}.</li>
     * </ul>
     *
     * <p>Note: This statistic is equal to the statistic computed by the SciPy function
     * {@code scipy.stats.fisher_exact}. It is different to the conditional maximum
     * likelihood estimate computed by R function {@code fisher.test}.
     *
     * @param table 2-by-2 contingency table.
     * @return odds ratio
     * @throws IllegalArgumentException if the {@code table} is not a 2-by-2 table; any
     * table entry is negative; or the sum of the table is 0 or larger than a 32-bit signed integer.
     * @see #test(int[][])
     */
    public double statistic(int[][] table) {
        Arguments.checkTable(table);
        final double a = table[0][0];
        final double b = table[0][1];
        final double c = table[1][0];
        final double d = table[1][1];
        return (a * d) / (b * c);
    }

    /**
     * Performs Fisher's exact test on the 2-by-2 contingency table.
     *
     * <p>The test statistic is equal to the prior odds ratio. This is the
     * "sample" or "unconditional" maximum likelihood estimate.
     *
     * <p>The test is defined by the {@link AlternativeHypothesis}.
     *
     * <p>For a table of [[a, b], [c, d]] the possible values of any table are conditioned
     * with the same marginals (row and column totals). In this case the possible values {@code x}
     * of the upper-left element {@code a} are {@code min(0, a - d) <= x <= a + min(b, c)}.
     * <ul>
     * <li>'two-sided': the odds ratio of the underlying population is not one; the p-value
     * is the probability that a random table has probability equal to or less than the input table.</li>
     * <li>'greater': the odds ratio of the underlying population is greater than one; the p-value
     * is the probability that a random table has {@code x >= a}.</li>
     * <li>'less': the odds ratio of the underlying population is less than one; the p-value
     * is the probability that a random table has {@code x <= a}.</li>
     * </ul>
     *
     * <p><strong>Note:</strong> The run time scales linearly with the magnitude of the
     * table entries. See the {@linkplain FisherExactTest class-level} documentation
     * for details.
     *
     * @param table 2-by-2 contingency table.
     * @return test result
     * @throws IllegalArgumentException if the {@code table} is not a 2-by-2 table; any
     * table entry is negative; or the sum of the table is 0 or larger than a 32-bit signed integer.
     * @see #with(AlternativeHypothesis)
     * @see #statistic(int[][])
     */
    public SignificanceResult test(int[][] table) {
        Arguments.checkTable(table);
        final int a = table[0][0];
        final int b = table[0][1];
        final int c = table[1][0];
        final int d = table[1][1];

        // Odd-ratio.
        final double statistic = ((double) a * d) / ((double) b * c);

        final int nn = a + b + c + d;
        final int k = a + b;
        final int n = a + c;

        if (nn <= Hypergeom.MAX_EXACT) {
            return new BaseSignificanceResult(statistic, computeP(a, new Hypergeom(nn, k, n)));
        }

        // Note: The distribution validates the population size is > 0
        final HypergeometricDistribution distribution = HypergeometricDistribution.of(nn, k, n);
        // Note: The cumulative probabilities are computed by a direct sum of the probability
        // mass function from each end of the support. This is the same summation as used
        // by the UnconditionedExactTest to compute Fisher's p-value for Boschloo's test.
        // The p-value is unchanged when the table is reflected (e.g. swapping the rows).
        final double p;
        if (alternative == AlternativeHypothesis.GREATER_THAN) {
            // sf(a - 1)
            p = a <= distribution.getSupportLowerBound() ? 1 : upperSum(distribution, a);
        } else if (alternative == AlternativeHypothesis.LESS_THAN) {
            // cdf(a)
            p = a >= distribution.getSupportUpperBound() ? 1 : lowerSum(distribution, a);
        } else {
            p = twoSidedTest(a, distribution);
        }
        return new BaseSignificanceResult(statistic, p);
    }

    /**
     * Compute the p-value using the distribution for a small table. This is the same
     * computation used by the UnconditionedExactTest for Boschloo's test.
     *
     * @param k Observed value.
     * @param distribution Hypergeometric distribution.
     * @return p-value
     */
    private double computeP(int k, Hypergeom distribution) {
        if (alternative == AlternativeHypothesis.GREATER_THAN) {
            return distribution.sf(k - 1);
        } else if (alternative == AlternativeHypothesis.LESS_THAN) {
            return distribution.cdf(k);
        }
        return UnconditionedExactTest.statisticBoschlooTwoSided(distribution, k);
    }

    /**
     * Compute the sum of the probability mass function from the lower bound of the support
     * to {@code x} (inclusive): {@code P(X <= x)}. Values are summed in ascending order.
     *
     * @param distribution Hypergeometric distribution.
     * @param x Upper limit (inclusive).
     * @return the sum
     */
    private static double lowerSum(HypergeometricDistribution distribution, int x) {
        double sum = 0;
        for (int i = distribution.getSupportLowerBound(); i <= x; i++) {
            sum += distribution.probability(i);
        }
        return sum;
    }

    /**
     * Compute the sum of the probability mass function from the upper bound of the support
     * to {@code x} (inclusive): {@code P(X >= x)}. Values are summed in descending order.
     *
     * @param distribution Hypergeometric distribution.
     * @param x Lower limit (inclusive).
     * @return the sum
     */
    private static double upperSum(HypergeometricDistribution distribution, int x) {
        double sum = 0;
        for (int i = distribution.getSupportUpperBound(); i >= x; i--) {
            sum += distribution.probability(i);
        }
        return sum;
    }

    /**
     * Returns the <i>observed significance level</i>, or p-value, associated with a
     * two-sided test about the observed value.
     *
     * @param k Observed value.
     * @param distribution Hypergeometric distribution.
     * @return p-value
     */
    private static double twoSidedTest(int k, HypergeometricDistribution distribution) {
        // Find all i where Pr(X = i) <= Pr(X = k) and sum them.
        // Exploit the known unimodal distribution: the values are two tails of the
        // distribution. Each tail is summed from the end of the support. The tail containing
        // k is summed up to k. The other tail is summed until Pr(X = i) > Pr(X = k).
        // This uses the same summation and comparison of probabilities as the
        // UnconditionedExactTest to compute Fisher's p-value for Boschloo's test.

        // Note: This does not search <= pK with a relative tolerance.
        // Values that are equal by symmetry are computed as exactly equal:
        // - Within the distribution equal values occur at the two modes of a bimodal
        //   distribution, and when the distribution is symmetric: N = 2K (or N = 2n by
        //   parameter symmetry). The hypergeometric distribution computes equal values
        //   for both cases. The special case at the mode returns 1.
        // - A reflected table (swap the rows, swap the columns, or transpose) has the
        //   same p-value. The reflected distribution computes the same probabilities
        //   and each tail is summed in the same order from the end of the support.
        // Other equal values can differ by rounding error. This does not occur for small tables
        // which use exact values (see Hypergeom).

        // Use the mode as the point of largest probability.
        final int nn = distribution.getPopulationSize();
        final int kk = distribution.getNumberOfSuccesses();
        final int n = distribution.getSampleSize();
        // The mode is ceil(v) - 1 or floor(v) with v = (K + 1) * (n + 1) / (N + 2).
        // Use exact integer arithmetic to match the bimodal detection in the distribution.
        final int m2 = Hypergeom.getUpperMode(nn, kk, n);
        final int m1 = Hypergeom.isBimodal(nn, kk, n) ? m2 - 1 : m2;
        if (k < m1) {
            final double pk = distribution.probability(k);
            // Lower half = cdf(k)
            // Upper half: sum from the upper bound while p(i) <= p(k).
            // As k < lower mode i should never reach the upper mode based on the
            // probability alone. Bracket with the upper mode.
            double upper = 0;
            for (int i = distribution.getSupportUpperBound(); i >= m2; i--) {
                final double pi = distribution.probability(i);
                if (pi > pk) {
                    break;
                }
                upper += pi;
            }
            return lowerSum(distribution, k) + upper;
        } else if (k > m2) {
            final double pk = distribution.probability(k);
            // Upper half = sf(k - 1)
            // Lower half: sum from the lower bound while p(i) <= p(k).
            // As k > upper mode i should never reach the lower mode based on the
            // probability alone. Bracket with the lower mode.
            double lower = 0;
            for (int i = distribution.getSupportLowerBound(); i <= m1; i++) {
                final double pi = distribution.probability(i);
                if (pi > pk) {
                    break;
                }
                lower += pi;
            }
            return lower + upperSum(distribution, k);
        }
        // k == mode : all p(i) are equal or lower
        return 1.0;
    }
}
