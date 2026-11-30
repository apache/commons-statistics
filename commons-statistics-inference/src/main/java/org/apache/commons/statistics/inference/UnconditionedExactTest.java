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

import java.util.Arrays;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.DoublePredicate;
import java.util.function.DoubleUnaryOperator;
import java.util.function.IntToDoubleFunction;
import org.apache.commons.numbers.combinatorics.LogBinomialCoefficient;
import org.apache.commons.statistics.inference.BrentOptimizer.PointValuePair;

/**
 * Implements an unconditioned exact test for a contingency table.
 *
 * <p>Performs an exact test for the statistical significance of the association (contingency)
 * between two kinds of categorical classification. A 2x2 contingency table is:
 *
 * <p>\[ \left[ {\begin{array}{cc}
 *         a &amp; b \\
 *         c &amp; d \\
 *       \end{array} } \right] \]
 *
 * <p>This test applies to the case of a 2x2 contingency table with one margin fixed. Note that
 * if both margins are fixed (the row sums and column sums are not random)
 * then Fisher's exact test can be applied.
 *
 * <p>This implementation fixes the column sums \( m = a + c \) and \( n = b + d \).
 * All possible tables can be created using \( 0 \le a \le m \) and \( 0 \le b \le n \).
 * The random values \( a \) and \( b \) follow a binomial distribution with probabilities
 * \( p_0 \) and \( p_1 \) such that \( a \sim B(m, p_0) \) and \( b \sim B(n, p_1) \).
 * The p-value of the 2x2 table is the product of two binomials:
 *
 * <p>\[ \begin{aligned}
 *       p &amp;= Pr(a; m, p_0) \times Pr(b; n, p_1) \\
 *         &amp;= \binom{m}{a} p_0^a (1-p_0)^{m-a} \times \binom{n}{b} p_1^b (1-p_1)^{n-b} \end{aligned} \]
 *
 * <p>For the binomial model, the null hypothesis is the two nuisance parameters are equal
 * \( p_0 = p_1 = \pi\), with \( \pi \) the probability for equal proportions, and the probability
 * of any single table is:
 *
 * <p>\[ p = \binom{m}{a} \binom{n}{b} \pi^{a+b} (1-\pi)^{m+n-a-b} \]
 *
 * <p>The p-value of the observed table is calculated by maximising the sum of the as or more
 * extreme tables over the domain of the nuisance parameter \( 0 \lt \pi \lt 1 \):
 *
 * <p>\[ p(a, b) = \sum_{i,j} \binom{m}{i} \binom{n}{j} \pi^{i+j} (1-\pi)^{m+n-i-j} \]
 *
 * <p>where table \( (i,j) \) is as or more extreme than the observed table \( (a, b) \). The test
 * can be configured to select more extreme tables using various {@linkplain Method methods}.
 *
 * <p>Note that the sum of the joint binomial distribution is a univariate function for
 * the nuisance parameter \( \pi \). This function may have many local maxima and the
 * search enumerates the range with a configured {@linkplain #withInitialPoints(int)
 * number of points}. The best candidates are optionally used as the start point for an
 * {@linkplain #withOptimize(boolean) optimized} search for a local maxima.
 *
 * <p><strong>Maximum number of tables</strong>
 *
 * <p>The maximum number of tables is equal to (m + 1) * (n + 1). The p-value computation
 * must track all tables as or more extreme than the observed table. This is done using an
 * expandable {@code int[]} array, and computation is limited to the maximum capacity of
 * an array. When the input counts are large this can result in excessive computation and
 * memory consumption. If performance is a limiting factor, users are advised to check the
 * table if the counts are potentially large, or from untrusted input, and consider
 * switching to an alternative such as the {@link ChiSquareTest} or {@link GTest}.
 *
 * <p><strong>Tolerances for equality comparisons</strong>
 *
 * <p>From version 1.4 this class has configurable tolerances for equality comparisons.
 * Computing the p-value of the observed table requires identification of tables equal or
 * more extreme than the input table. This test uses either a Z statistic or Fisher's
 * p-value (Boschloo's test) for each candidate table to compare to the input table.
 * Computation of the Z statistic is subject to small rounding errors where equal tables
 * can have different Z statistics. Tables can be considered equal using a Z
 * unit-in-the-last place (ULP) tolerance. Computation of Fisher's p-value itself requires
 * comparison of probabilities. These can be considered equal using a Fisher relative
 * tolerance. Identification of more extreme tables in Boschloo's test compares the Fisher
 * p-values. These can be considered equal using a Boschloo relative tolerance. By default
 * these tolerances are non-zero. The tolerance values have been set using examples where
 * requiring exact comparisons misclassifies candidate tables. In practice these
 * situations occur when values that should be exactly equal cannot be computed to full
 * {@code double} precision. The tolerances are equivalent to specifying the number of bits
 * of precision in Z or p-values.
 *
 * <p>Behaviour of earlier versions can be reinstated using 0 for the tolerances.
 *
 * <p>References:
 * <ol>
 * <li>
 * Barnard, G.A. (1947).
 * <a href="https://doi.org/10.1093/biomet/34.1-2.123">Significance tests for 2x2 tables.</a>
 * Biometrika, 34, Issue 1-2, 123–138.</li>
 * <li>
 * Boschloo, R.D. (1970).
 * <a href="https://doi.org/10.1111/j.1467-9574.1970.tb00104.x">Raised conditional level of
 * significance for the 2 × 2-table when testing the equality of two probabilities.</a>
 * Statistica neerlandica, 24(1), 1–9.</li>
 * <li>
 * Suisaa, A and Shuster, J.J. (1985).
 * <a href="https://doi.org/10.2307/2981892">Exact Unconditional Sample Sizes
 * for the 2 × 2 Binomial Trial.</a>
 * Journal of the Royal Statistical Society. Series A (General), 148(4), 317-327.</li>
 * </ol>
 *
 * @see FisherExactTest
 * @see <a href="https://en.wikipedia.org/wiki/Boschloo%27s_test">Boschloo&#39;s test (Wikipedia)</a>
 * @see <a href="https://en.wikipedia.org/wiki/Barnard%27s_test">Barnard&#39;s test (Wikipedia)</a>
 * @since 1.1
 */
public final class UnconditionedExactTest {
    /** Default relative tolerance for comparing probabilities using Boschloo's method. */
    private static final double DEFAULT_BOSCHLOO_RELATIVE_TOLERANCE = 1e-14;
    /** Default ULP tolerance for comparing Z values in the z pooled or unpooled methods. */
    private static final int DEFAULT_Z_ULP_TOLERANCE = 2;
    /**
     * Default instance.
     *
     * <p>SciPy's boschloo_exact and barnard_exact tests use 32 points in the interval [0,
     * 1) The R Exact package uses 100 in the interval [1e-5, 1-1e-5]. Barnards 1947 paper
     * describes the nuisance parameter in the open interval {@code 0 < pi < 1}. Here we
     * respect the open-interval for the initial candidates and ignore 0 and 1. The
     * initial bounds used are the same as the R Exact package. We closely match the inner
     * 31 points from SciPy by using 33 points by default.
     */
    private static final UnconditionedExactTest DEFAULT = new UnconditionedExactTest(
        AlternativeHypothesis.TWO_SIDED, Method.BOSCHLOO, 33, true,
        DEFAULT_BOSCHLOO_RELATIVE_TOLERANCE,
        FisherExactTest.DEFAULT_RELATIVE_TOLERANCE,
        DEFAULT_Z_ULP_TOLERANCE);
    /** Lower bound for the enumerated interval. The upper bound is {@code 1 - lower}. */
    private static final double LOWER_BOUND = 1e-5;
    /** Relative epsilon for the Brent solver. This is limited for a univariate function
     * to approximately sqrt(eps) with eps = 2^-52. */
    private static final double SOLVER_RELATIVE_EPS = 1.4901161193847656E-8;
    /** Fraction of the increment (interval between enumerated points) to initialise the bracket
     * for the minima. Note the minima should lie between x +/- increment. The bracket should
     * search within this range. Set to 1/8 and so the initial point of the bracket is
     * approximately 1.61 * 1/8 = 0.2 of the increment away from initial points a or b. */
    private static final double INC_FRACTION = 0.125;
    /** Maximum number of candidate to optimize. This is a safety limit to avoid excess
     * optimization. Only candidates within a relative tolerance of the best candidate are
     * stored. If the number of candidates exceeds this value then many candidates have a
     * very similar p-value and the top candidates will be optimized. Using a value of 3
     * allows at least one other candidate to be optimized when there is two-fold
     * symmetry in the energy function. */
    private static final int MAX_CANDIDATES = 3;
    /** Relative distance of candidate minima from the lowest candidate. Used to exclude
     * poor candidates from optimization. */
    private static final double MINIMA_EPS = 0.02;
    /** The maximum number of tables. This is limited by the maximum number of indices that
     * can be maintained in memory. Potentially up to this number of tables must be tracked
     * during computation of the p-value for as or more extreme tables. The limit is set
     * using the same limit for maximum capacity as java.util.ArrayList. In practice any
     * table anywhere near this limit can be computed using an alternative such as a chi-squared
     * or g test. */
    private static final int MAX_TABLES = Integer.MAX_VALUE - 8;
    /** Error message text for zero column sums. */
    private static final String COLUMN_SUM = "Column sum";

    /** Alternative hypothesis. */
    private final AlternativeHypothesis alternative;
    /** Method to identify more extreme tables. */
    private final Method method;
    /** Number of initial points. */
    private final int points;
    /** Option to optimize the best initial point(s). */
    private final boolean optimize;
    /** Relative tolerance for probability comparison when computing Boschloo's test. */
    private final double boschlooTolerance;
    /** Relative tolerance for {@code p(other) <= p(candidate)} when computing Fisher's p-value. */
    private final double fisherTolerance;
    /** ULP tolerance for comparing Z values. */
    private final int zUlpTolerance;

    /**
     * Enumerates methods to determine the more extreme tables.
     *
     * @since 1.1
     */
    public enum Method {
        /**
         * Uses the test statistic from a Z-test using a pooled variance.
         *
         * <p>\[ T(X) = \frac{\hat{p}_0 - \hat{p}_1}{\sqrt{\hat{p}(1 - \hat{p}) (\frac{1}{m} + \frac{1}{n})}} \]
         *
         * <p>where \( \hat{p}_0 = a / m \), \( \hat{p}_1 = b / n \), and
         * \( \hat{p} = (a+b) / (m+n) \) are the estimators of \( p_0 \), \( p_1 \) and the
         * pooled probability \( p \) assuming \( p_0 = p_1 \).
         *
         * <p>The more extreme tables are identified using the {@link AlternativeHypothesis}:
         * <ul>
         * <li>greater: \( T(X) \ge T(X_0) \)</li>
         * <li>less: \( T(X) \le T(X_0) \)</li>
         * <li>two-sided: \( | T(X) | \ge | T(X_0) | \)</li>
         * </ul>
         *
         * <p>The use of the Z statistic was suggested by Suissa and Shuster (1985).
         * This method is uniformly more powerful than Fisher's test for balanced designs
         * (\( m = n \)).
         */
        Z_POOLED,

        /**
         * Uses the test statistic from a Z-test using an unpooled variance.
         *
         * <p>\[ T(X) = \frac{\hat{p}_0 - \hat{p}_1}
         * {\sqrt{ \frac{\hat{p}_0(1 - \hat{p}_0)}{m} + \frac{\hat{p}_1(1 - \hat{p}_1)}{n}} } \]
         *
         * <p>where \( \hat{p}_0 = a / m \) and \( \hat{p}_1 = b / n \).
         *
         * <p>The more extreme tables are identified using the {@link AlternativeHypothesis} as
         * per the {@link #Z_POOLED} method.
         */
        Z_UNPOOLED,

        /**
         * Uses the p-value from Fisher's exact test. This is also known as Boschloo's test.
         *
         * <p>The p-value for Fisher's test is computed using using the
         * {@link AlternativeHypothesis}. The more extreme tables are identified using
         * \( p(X) \le p(X_0) \).
         *
         * <p>For the two-sided test the computation of Fisher's p-value can use a tolerance
         * for comparing the probabilities of tables.
         *
         * <p>This method is always uniformly more powerful than Fisher's test.
         *
         * @see FisherExactTest
         */
        BOSCHLOO;
    }

    /**
     * Result for the unconditioned exact test.
     *
     * <p>This class is immutable.
     *
     * @since 1.1
     */
    public static final class Result extends BaseSignificanceResult {
        /** Nuisance parameter. */
        private final double pi;

        /**
         * Create an instance where all tables are more extreme, i.e. the p-value
         * is 1.0.
         *
         * @param statistic Test statistic.
         */
        Result(double statistic) {
            super(statistic, 1);
            this.pi = 0.5;
        }

        /** Create an instance.
         * @param statistic Test statistic.
         * @param pi Nuisance parameter.
         * @param p Result p-value.
         */
        Result(double statistic, double pi, double p) {
            super(statistic, p);
            this.pi = pi;
        }

        /**
         * {@inheritDoc}
         *
         * <p>The value of the statistic is dependent on the {@linkplain Method method}
         * used to determine the more extreme tables.
         */
        @Override
        public double getStatistic() {
            // Note: This method is here for documentation
            return super.getStatistic();
        }

        /**
         * Gets the nuisance parameter that maximised the probability sum of the as or more
         * extreme tables.
         *
         * @return the nuisance parameter.
         */
        public double getNuisanceParameter() {
            return pi;
        }
    }

    /**
     * An expandable list of (x,y) values. This allows tracking 2D positions stored as
     * a single index.
     */
    // package-private for testing
    static final class XYList {
        /** The maximum size of array to allocate. */
        private final int max;
        /** Width, or maximum x value (exclusive). */
        private final int width;

        /** The size of the list. */
        private int size;
        /** The list data. */
        private int[] data = new int[10];

        /**
         * Create an instance. It is assumed that (maxx+1)*(maxy+1) does not exceed the
         * capacity of an array.
         *
         * @param maxx Maximum x-value (inclusive).
         * @param maxy Maximum y-value (inclusive).
         */
        XYList(int maxx, int maxy) {
            this.width = maxx + 1;
            this.max = width * (maxy + 1);
        }

        /**
         * Gets the width.
         * (x, y) values are stored using y * width + x.
         *
         * @return the width
         */
        int getWidth() {
            return width;
        }

        /**
         * Gets the maximum X value (inclusive).
         *
         * @return the max X
         */
        int getMaxX() {
            return width - 1;
        }

        /**
         * Gets the maximum Y value (inclusive).
         *
         * @return the max Y
         */
        int getMaxY() {
            return max / width - 1;
        }

        /**
         * Adds the value to the list.
         *
         * @param x X value.
         * @param y Y value.
         */
        void add(int x, int y) {
            if (size == data.length) {
                // Overflow safe doubling of the current size.
                data = Arrays.copyOf(data, (int) Math.min(max, size * 2L));
            }
            data[size++] = width * y + x;
        }

        /**
         * Gets the 2D index at the specified {@code index}.
         * The index is y * width + x:
         * <pre>
         * x = index % width
         * y = index / width
         * </pre>
         *
         * @param index Element index.
         * @return the 2D index
         */
        int get(int index) {
            return data[index];
        }

        /**
         * Gets the number of elements in the list.
         *
         * @return the size
         */
        int size() {
            return size;
        }

        /**
         * Checks if the list size is zero.
         *
         * @return true if empty
         */
        boolean isEmpty() {
            return size == 0;
        }

        /**
         * Checks if the list is the maximum capacity.
         *
         * @return true if full
         */
        boolean isFull() {
            return size == max;
        }
    }

    /**
     * A container of (key,value) pairs to store candidate minima. Encapsulates the
     * logic of storing multiple initial search points for optimization.
     *
     * <p>Stores all pairs within a relative tolerance of the lowest minima up to a set
     * capacity. When at capacity the worst candidate is replaced by addition of a
     * better candidate.
     *
     * <p>Special handling is provided to store only a single NaN value if no non-NaN
     * values have been observed. This prevents storing a large number of NaN
     * candidates.
     */
    static final class Candidates {
        /** The maximum size of array to allocate. */
        private final int max;
        /** Relative distance from lowest candidate. */
        private final double eps;
        /** Candidate (key,value) pairs. */
        private double[][] data;
        /** Current size of the list. */
        private int size;
        /** Current minimum. */
        private double min = Double.POSITIVE_INFINITY;
        /** Current threshold for inclusion. */
        private double threshold = Double.POSITIVE_INFINITY;

        /**
         * Create an instance.
         *
         * @param max Maximum number of allowed candidates (limited to at least 1).
         * @param eps Relative distance of candidate minima from the lowest candidate
         * (assumed to be positive and finite).
         */
        Candidates(int max, double eps) {
            this.max = Math.max(1, max);
            this.eps = eps;
            // Create the initial storage
            data = new double[Math.min(this.max, 4)][];
        }

        /**
         * Adds the (key, value) pair.
         *
         * @param k Key.
         * @param v Value.
         */
        void add(double k, double v) {
            // Store only a single NaN
            if (Double.isNaN(v)) {
                if (size == 0) {
                    // No requirement to check capacity
                    data[size++] = new double[] {k, v};
                }
                return;
            }
            // Here values are non-NaN.
            // If higher then do not store.
            if (v > threshold) {
                return;
            }
            // Check if lower than the current minima.
            if (v < min) {
                min = v;
                // Get new threshold
                threshold = v + Math.abs(v) * eps;
                // Remove existing entries above the threshold
                int s = 0;
                for (int i = 0; i < size; i++) {
                    // This will filter NaN values
                    if (data[i][1] <= threshold) {
                        data[s++] = data[i];
                    }
                }
                size = s;
                // Caution: This does not clear stale data
                // by setting all values in [newSize, oldSize) = null
            }
            addPair(k, v);
        }

        /**
         * Add the (key, value) pair to the data.
         * It is assumed the data satisfy the conditions for addition.
         *
         * @param k Key.
         * @param v Value.
         */
        private void addPair(double k, double v) {
            if (size == data.length) {
                if (size == max) {
                    // At capacity.
                    replaceWorst(k, v);
                    return;
                }
                // Expand
                data = Arrays.copyOfRange(data, 0, (int) Math.min(max, size * 2L));
            }
            data[size++] = new double[] {k, v};
        }

        /**
         * Replace the worst candidate.
         *
         * @param k Key.
         * @param v Value.
         */
        private void replaceWorst(double k, double v) {
            // Note: This only occurs when NaN values have been removed by addition
            // of non-NaN values.
            double[] worst = data[0];
            for (int i = 1; i < size; i++) {
                if (worst[1] < data[i][1]) {
                    worst = data[i];
                }
            }
            worst[0] = k;
            worst[1] = v;
        }

        /**
         * Return the minimum (key,value) pair.
         *
         * @return the minimum (or null)
         */
        double[] getMinimum() {
            // This will handle size=0 as data[0] will be null
            double[] best = data[0];
            for (int i = 1; i < size; i++) {
                if (best[1] > data[i][1]) {
                    best = data[i];
                }
            }
            return best;
        }

        /**
         * Perform the given action for each (key, value) pair.
         *
         * @param action Action.
         */
        void forEach(Consumer<double[]> action) {
            for (int i = 0; i < size; i++) {
                action.accept(data[i]);
            }
        }
    }

    /**
     * Compute the statistic for Boschloo's test.
     */
    @FunctionalInterface
    private interface BoschlooStatistic {
        /**
         * Compute Fisher's p-value for the 2x2 contingency table with the observed
         * value {@code x} in position [0][0]. Note that the table margins are fixed
         * and are defined by the population size, number of successes and sample
         * size of the specified hypergeometric distribution.
         *
         * @param dist Hypergeometric distribution.
         * @param x Value.
         * @return Fisher's p-value
         */
        double value(Hypergeom dist, int x);
    }

    /** Create an instance.
     * @param alternative Alternative hypothesis.
     * @param method Method to identify more extreme tables.
     * @param points Number of initial points.
     * @param optimize Option to optimize the best initial point(s).
     * @param boschlooTolerance Tolerance for comparing Fisher probabilities when computing Boschloo's test.
     * @param fisherTolerance Tolerance for comparing table probabilities when computing Fisher's p-value.
     * @param zUlpTolerance ULP tolerance for comparing Z values in the pooled/unpooled methods.
     */
    private UnconditionedExactTest(AlternativeHypothesis alternative,
                                   Method method,
                                   int points,
                                   boolean optimize,
                                   double boschlooTolerance,
                                   double fisherTolerance,
                                   int zUlpTolerance) {
        this.alternative = alternative;
        this.method = method;
        this.points = points;
        this.optimize = optimize;
        this.boschlooTolerance = boschlooTolerance;
        this.fisherTolerance = fisherTolerance;
        this.zUlpTolerance = zUlpTolerance;
    }

    /**
     * Return an instance using the default options.
     *
     * <ul>
     * <li>{@link AlternativeHypothesis#TWO_SIDED}</li>
     * <li>{@link Method#BOSCHLOO}</li>
     * <li>{@linkplain #withInitialPoints(int) points = 33}</li>
     * <li>{@linkplain #withOptimize(boolean) optimize = true}</li>
     * <li>{@linkplain #withBoschlooRelativeTolerance(double) Boschloo relative tolerance = 1e-14}</li>
     * <li>{@linkplain #withFisherRelativeTolerance(double) Fisher relative tolerance = 1e-14}</li>
     * <li>{@linkplain #withZUlpTolerance(int) Z ULP tolerance = 2}</li>
     * </ul>
     *
     * @return default instance
     */
    public static UnconditionedExactTest withDefaults() {
        return DEFAULT;
    }

    /**
     * Return an instance with the configured alternative hypothesis.
     *
     * @param v Value.
     * @return an instance
     */
    public UnconditionedExactTest with(AlternativeHypothesis v) {
        return new UnconditionedExactTest(Objects.requireNonNull(v), method, points, optimize,
            boschlooTolerance, fisherTolerance, zUlpTolerance);
    }

    /**
     * Return an instance with the configured method.
     *
     * @param v Value.
     * @return an instance
     */
    public UnconditionedExactTest with(Method v) {
        return new UnconditionedExactTest(alternative, Objects.requireNonNull(v), points, optimize,
            boschlooTolerance, fisherTolerance, zUlpTolerance);
    }

    /**
     * Return an instance with the configured number of initial points.
     *
     * <p>The search for the nuisance parameter will use \( v \) points in the open interval
     * \( (0, 1) \). The interval is evaluated by including start and end points approximately
     * equal to 0 and 1. Additional internal points are enumerated using increments of
     * approximately \( \frac{1}{v-1} \). The minimum number of points is 2. Increasing the
     * number of points increases the precision of the search at the cost of performance.
     *
     * <p>To approximately double the number of points so that all existing points are included
     * and additional points half-way between them are sampled requires using {@code 2p - 1}
     * where {@code p} is the existing number of points.
     *
     * @param v Value.
     * @return an instance
     * @throws IllegalArgumentException if the value is {@code < 2}.
     */
    public UnconditionedExactTest withInitialPoints(int v) {
        if (v <= 1) {
            throw new InferenceException(InferenceException.X_LT_Y, v, 2);
        }
        return new UnconditionedExactTest(alternative, method, v, optimize,
            boschlooTolerance, fisherTolerance, zUlpTolerance);
    }

    /**
     * Return an instance with the configured optimization of initial search points.
     *
     * <p>If enabled then the initial point(s) with the highest probability is/are used as the start
     * for an optimization to find a local maxima.
     *
     * @param v Value.
     * @return an instance
     * @see #withInitialPoints(int)
     */
    public UnconditionedExactTest withOptimize(boolean v) {
        return new UnconditionedExactTest(alternative, method, points, v,
            boschlooTolerance, fisherTolerance, zUlpTolerance);
    }

    /**
     * Return an instance with the configured relative tolerance for comparing
     * the probability of the input table with alternative tables when computing
     * Boschloo's test.
     *
     * <p>Note that Boschloo's test computes Fisher's p-value for each possible
     * candidate table. These are then compared to the input table to identify
     * more extreme tables.
     *
     * <p>The comparison uses:
     *
     * <p>{@code
     * p(candidate) <= p(input) * (1 + tolerance)
     * }</p>
     *
     * <p>The use of a tolerance allows for small errors when computing the probabilities
     * to compare.
     *
     * <p>Note: Setting the tolerance to zero will restore behaviour from version 1.3.
     * This can misclassify alternative tables as less extreme due to rounding errors,
     * and the error in the p-value for the test statistic can be large.
     *
     * <p>The computation of the Fisher p-values also compares probability values,
     * the tolerance for which can be set using {@link #withFisherRelativeTolerance(double)}.
     *
     * @param v Value.
     * @return an instance
     * @throws IllegalArgumentException if {@code v} is not in the range
     * {@code [0, 0.1]}
     * @since 1.4
     */
    public UnconditionedExactTest withBoschlooRelativeTolerance(double v) {
        Arguments.checkTolerance(v);
        return new UnconditionedExactTest(alternative, method, points, optimize,
            v, fisherTolerance, zUlpTolerance);
    }

    /**
     * Return an instance with the configured relative tolerance for comparing
     * the probability of the candidate table with alternative tables when computing
     * Fisher's p-value. This setting affects the two-sided hypothesis test
     * using Boschloo's test.
     *
     * <p>Note that Boschloo's test computes Fisher's p-value for each possible
     * candidate table. Computation of a single Fisher p-value compares the probability
     * of that candidate table against all others.
     *
     * <p>The comparison uses:
     *
     * <p>{@code
     * p(other) <= p(candidate) * (1 + tolerance)
     * }</p>
     *
     * <p>The use of a tolerance allows for small errors when computing the probabilities
     * to compare.
     *
     * <p>Note: Setting the tolerance to zero will restore behaviour from version 1.3.
     * This can misclassify alternative tables as less extreme due to rounding errors,
     * and the error in the Fisher p-value can be large.
     *
     * <p>The Fisher p-values for all possible candidate tables are used to identify
     * tables more extreme than the input table. This also compares probability values,
     * the tolerance for which can be set using {@link #withBoschlooRelativeTolerance(double)}.
     *
     * @param v Value.
     * @return an instance
     * @throws IllegalArgumentException if {@code v} is not in the range
     * {@code [0, 0.1]}
     * @see FisherExactTest
     * @see FisherExactTest#withRelativeTolerance(double)
     * @since 1.4
     */
    public UnconditionedExactTest withFisherRelativeTolerance(double v) {
        Arguments.checkTolerance(v);
        return new UnconditionedExactTest(alternative, method, points, optimize,
            boschlooTolerance, v, zUlpTolerance);
    }

    /**
     * Return an instance with the configured unit-in-the-last place (ULP) tolerance for comparing
     * the Z values when computing a Z-test.
     *
     * <p>Note that computation of the Z value is subject to rounding errors. The Z for all
     * possible candidate tables are used to identify tables more extreme than the input table.
     * The use of a tolerance allows for small errors when computing the Z values
     * to compare.
     *
     * <p>Note: Setting the tolerance to zero will restore behaviour from version 1.3.
     *
     * @param v Value.
     * @return an instance
     * @throws IllegalArgumentException if {@code v} is negative
     * @since 1.4
     */
    public UnconditionedExactTest withZUlpTolerance(int v) {
        Arguments.checkNonNegative(v);
        return new UnconditionedExactTest(alternative, method, points, optimize,
            boschlooTolerance, fisherTolerance, v);
    }

    /**
     * Compute the statistic for the unconditioned exact test. The statistic returned
     * depends on the configured {@linkplain Method method}.
     *
     * @param table 2-by-2 contingency table.
     * @return test statistic
     * @throws IllegalArgumentException if the {@code table} is not a 2-by-2 table; any
     * table entry is negative; any column sum is zero; the table sum is zero or not an
     * integer; or the number of possible tables exceeds the maximum array capacity.
     * @see #with(Method)
     * @see #test(int[][])
     */
    public double statistic(int[][] table) {
        checkTable(table);
        final int a = table[0][0];
        final int b = table[0][1];
        final int c = table[1][0];
        final int d = table[1][1];
        final int m = a + c;
        final int n = b + d;
        // Exhaustive switch statement
        switch (method) {
        case Z_POOLED:
            return statisticZ(a, b, m, n, true, true);
        case Z_UNPOOLED:
            return statisticZ(a, b, m, n, false, true);
        case BOSCHLOO:
            return statisticBoschloo(a, b, m, n);
        }
        throw new IllegalStateException(String.valueOf(method));
    }

    /**
     * Performs an unconditioned exact test on the 2-by-2 contingency table. The statistic and
     * p-value returned depends on the configured {@linkplain Method method} and
     * {@linkplain AlternativeHypothesis alternative hypothesis}.
     *
     * <p>The search for the nuisance parameter that maximises the p-value can be configured to:
     * start with a number of {@linkplain #withInitialPoints(int) initial points}; and
     * {@linkplain #withOptimize(boolean) optimize} the best points.
     *
     * @param table 2-by-2 contingency table.
     * @return test result
     * @throws IllegalArgumentException if the {@code table} is not a 2-by-2 table; any
     * table entry is negative; any column sum is zero; the table sum is zero or not an
     * integer; or the number of possible tables exceeds the maximum array capacity.
     * @see #with(Method)
     * @see #with(AlternativeHypothesis)
     * @see #statistic(int[][])
     */
    public Result test(int[][] table) {
        checkTable(table);
        final int a = table[0][0];
        final int b = table[0][1];
        final int c = table[1][0];
        final int d = table[1][1];
        final int m = a + c;
        final int n = b + d;

        // Used to track more extreme tables
        final XYList tableList = new XYList(m, n);

        final double statistic = findExtremeTables(a, b, tableList);
        if (tableList.isEmpty() || tableList.isFull()) {
            // All possible tables are more extreme, e.g. a two-sided test where the
            // z-statistic is zero.
            return new Result(statistic);
        }
        final double[] opt = computePValue(tableList);

        return new Result(statistic, opt[0], opt[1]);
    }

    /**
     * Find all tables that are as or more extreme than the observed table.
     *
     * <p>If the list of tables is full then all tables are more extreme.
     * Some configurations can detect this without performing a search
     * and in this case the list of tables is returned as empty.
     *
     * @param a Observed value for a.
     * @param b Observed value for b.
     * @param tableList List to track more extreme tables.
     * @return the test statistic
     */
    private double findExtremeTables(int a, int b, XYList tableList) {
        final int m = tableList.getMaxX();
        final int n = tableList.getMaxY();
        // Exhaustive switch statement
        switch (method) {
        case Z_POOLED:
            return findExtremeTablesZ(a, b, m, n, true, tableList);
        case Z_UNPOOLED:
            return findExtremeTablesZ(a, b, m, n, false, tableList);
        case BOSCHLOO:
            return findExtremeTablesBoschloo(a, b, m, n, tableList);
        }
        throw new IllegalStateException(String.valueOf(method));
    }

    /**
     * Compute the statistic from a Z-test.
     *
     * <pre>
     * z = (p1 - p0) / sqrt(v)   ;   v = variance
     *   = (a/m - b/n) / sqrt(v)
     *   = (n*a - m*b) / (m*n) / sqrt(v)
     * </pre>
     *
     * <p>The computation can be computed without the normalization division by (n*m).
     * In this case the returned z statistic is too large. It can be compared to other
     * z-statistics with less rounding error. The numerator is exact as a long.
     * The denominator sqrt(v) may be inexact and there is rounding error of the
     * rational number p / q.
     *
     * @param a Observed value for a.
     * @param b Observed value for b.
     * @param m Column sum m.
     * @param n Column sum n.
     * @param pooled true to use a pooled variance.
     * @param normalize true to use normalized p0 and p1
     * @return z
     */
    private static double statisticZ(int a, int b, int m, int n, boolean pooled, boolean normalize) {
        // This computation suffers from rounding error.
        // Use rational numbers where the numerator is exact. Rounding error
        // is from the division and potentially inexact denominator.
        // Note that the product m*n < 2^31 as this is limited by the maximum number of tables.
        // Tables require m+n < 2^31 and integer sums will not overflow.
        // p0 = a/m, p1 = b/n. Use a common denominator m*n.
        final long p0n = (long) n * a;
        final long p1n = (long) m * b;
        // Avoid NaN generation 0 / 0 when the variance is 0
        if (p0n != p1n) {
            final double variance;
            final double mn = (double) m * n;
            if (pooled) {
                // p = (a+b) / (m+n)
                // v = p * (1-p) * (1/m + 1/n)
                // [ (a+b) * ((m+n)-(a+b)) / (m+n)^2 ] * ((m+n) / (m*n))
                // The numerator is an exact long. The error is by rounding a constant division.
                variance = (a + b) * (long) (m + n - a - b) / (mn * (m + n));
            } else {
                // v = p0 * (1 - p0) / m + p1 * (1 - p1) / n
                // (p0 - p0^2) / m + (p1 - p1^2) / n
                // (a/m - a^2/m^2) / m + (b/n - b^2/n^2) / n
                // (m*a - a*a) / m^3 + (n*b - b*b) / n^3
                // (n^3 * (m*a - a*a) + m^3 * (n*b - b*b)) / (m^3 * n^3)
                // Use of the common denominator does not eliminate rounding error
                // Here use the form where the numerators are exact longs. The cube is exact
                // when the integer m or n <= 208063.
                final double m3 = (double) m * m * m;
                final double n3 = (double) n * n * n;
                variance = ((long) m * a - (long) a * a) / m3 + ((long) n * b - (long) b * b) / n3;
            }
            // z = (p0 - p1) / sqrt(variance)
            // (a/m - b/n)
            // (n*a - m*b) / (m*n)
            // numerator is exact
            // m*n is constant and may be exact
            // variance is rounded
            // Use an option to avoid the (m*n) factor.
            return (p0n - p1n) / ((normalize ? mn : 1) * Math.sqrt(variance));
        }
        return 0;
    }

    /**
     * Find all tables that are as or more extreme than the observed table using the Z statistic.
     *
     * @param a Observed value for a.
     * @param b Observed value for b.
     * @param m Column sum m.
     * @param n Column sum n.
     * @param pooled true to use a pooled variance.
     * @param tableList List to track more extreme tables.
     * @return observed z
     */
    // package-private for testing
    double findExtremeTablesZ(int a, int b, int m, int n, boolean pooled, XYList tableList) {
        // Identify more extreme tables using the alternate hypothesis.
        // Note the computation of the z statistic suffers from rounding error.
        // The less-than-or-equal test must allow for this.
        // Use a statistic without the rounding error from division by the (m*n) constant.
        final double testStatistic = statisticZ(a, b, m, n, pooled, false);
        // Allowed tolerance for finite equality. Infinite statistics have no tolerance.
        // Note: This is not configurable. In contrast to the probability comparisons
        // used in the Fisher p-value computation and in Boschloo's test, the z statistic
        // has low rounding error.
        final double tolerance = zUlpTolerance * (Double.isFinite(testStatistic) ? Math.ulp(testStatistic) : 0);
        final DoublePredicate test;
        if (alternative == AlternativeHypothesis.GREATER_THAN) {
            final double t = testStatistic - tolerance;
            test = z -> z >= t;
        } else if (alternative == AlternativeHypothesis.LESS_THAN) {
            final double t = testStatistic + tolerance;
            test = z -> z <= t;
        } else {
            // two-sided
            if (testStatistic == 0) {
                // Early exit: all tables are as extreme
                return 0;
            }
            final double t = Math.abs(testStatistic) - tolerance;
            test = z -> Math.abs(z) >= t;
        }
        // This duplicates statisticZ with pre-computed factors and using a=i; b=j.
        final double mn = (double) m * n;
        final int mpn = m + n;
        // Pooled normalising factor
        final double norm = mn * mpn;
        // Unpooled normalising factors
        final double m3 = (double) m * m * m;
        final double n3 = (double) n * n * n;
        double z;
        // Process all possible tables
        for (int i = 0; i <= m; i++) {
            final long p0n = (long) n * i;
            // Unpooled variance
            final double vi = ((long) m * i - (long) i * i) / m3;
            for (int j = 0; j <= n; j++) {
                final long p1n = (long) m * j;
                // Avoid NaN generation 0 / 0 when the variance is 0
                if (p0n == p1n) {
                    z = 0;
                } else {
                    final double variance;
                    if (pooled) {
                        variance = (i + j) * (long) (mpn - i - j) / norm;
                    } else {
                        variance = vi + ((long) n * j - (long) j * j) / n3;
                    }
                    // Avoid division of (p0n - p1n) by (m*n)
                    z = (p0n - p1n) / Math.sqrt(variance);
                }
                if (test.test(z)) {
                    tableList.add(i, j);
                }
            }
        }
        // Recompute the correct Z
        return statisticZ(a, b, m, n, pooled, true);
    }

    /**
     * Compute the statistic using Fisher's p-value (also known as Boschloo's test).
     *
     * @param a Observed value for a.
     * @param b Observed value for b.
     * @param m Column sum m.
     * @param n Column sum n.
     * @return p-value
     */
    private double statisticBoschloo(int a, int b, int m, int n) {
        final int nn = m + n;
        final int k = a + b;
        // Re-use the cached Hypergeometric implementation to allow the value
        // to be identical for the statistic and test methods.
        final Hypergeom dist = new Hypergeom(nn, k, m);
        if (alternative == AlternativeHypothesis.GREATER_THAN) {
            return dist.sf(a - 1);
        } else if (alternative == AlternativeHypothesis.LESS_THAN) {
            return dist.cdf(a);
        }
        // two-sided: Find all i where Pr(X = i) <= Pr(X = a) and sum them.
        return statisticBoschlooTwoSided(dist, a, fisherTolerance);
    }

    /**
     * Compute the two-sided statistic using Fisher's p-value (also known as Boschloo's test).
     *
     * @param distribution Hypergeometric distribution.
     * @param k Observed value.
     * @param tolerance Relative tolerance for less-than-or-equal equality.
     * @return p-value
     */
    private static double statisticBoschlooTwoSided(Hypergeom distribution, int k, double tolerance) {
        // two-sided: Find all i where Pr(X = i) <= Pr(X = k) and sum them.
        // Logic is the same as FisherExactTest but using the probability (PMF), which
        // is cached, rather than the logProbability.
        // Search <= pK with a tolerance.
        // This allows small errors in the probability computation to identify equal p-values.
        // Note that the equivalent method in FisherExactTest uses log probabilites.
        // This implementation uses the PMF as all values are cached for the hypergeometric
        // distribution allowing faster CDF/SF/PMF evaluation.
        double pk = distribution.pmf(k);
        pk += tolerance * pk;

        final int m1 = distribution.getLowerMode();
        final int m2 = distribution.getUpperMode();
        if (k < m1) {
            // Lower half = cdf(k)
            // Find upper half. As k < lower mode i should never
            // reach the lower mode based on the probability alone.
            // Bracket with the upper mode.
            final int i = Searches.searchDescending(m2, distribution.getSupportUpperBound(), pk,
                distribution::pmf);
            return distribution.cdf(k) +
                   distribution.sf(i - 1);
        } else if (k > m2) {
            // Upper half = sf(k - 1)
            // Find lower half. As k > upper mode i should never
            // reach the upper mode based on the probability alone.
            // Bracket with the lower mode.
            final int i = Searches.searchAscending(distribution.getSupportLowerBound(), m1, pk,
                distribution::pmf);
            return distribution.cdf(i) +
                   distribution.sf(k - 1);
        }
        // k == mode
        // Edge case where the sum of probabilities will be either
        // 1 or 1 - Pr(X = mode) where mode != k
        final double pm = distribution.pmf(k == m1 ? m2 : m1);
        return pm > pk ? 1 - pm : 1;
    }

    /**
     * Find all tables that are as or more extreme than the observed table using the
     * Fisher's p-value as the statistic (also known as Boschloo's test).
     *
     * @param a Observed value for a.
     * @param b Observed value for b.
     * @param m Column sum m.
     * @param n Column sum n.
     * @param tableList List to track more extreme tables.
     * @return observed p-value
     */
    private double findExtremeTablesBoschloo(int a, int b, int m, int n, XYList tableList) {
        // Note: The two-sided Fisher p-value uses a relative tolerance
        // for comparing the probability of tables.
        // A separate tolerance is used compare the Fisher probabilities.

        final double statistic = statisticBoschloo(a, b, m, n);
        final double testStatistic = statistic + statistic * boschlooTolerance;

        // Function to compute the statistic
        final BoschlooStatistic func;
        if (alternative == AlternativeHypothesis.GREATER_THAN) {
            func = (dist, x) -> dist.sf(x - 1);
        } else if (alternative == AlternativeHypothesis.LESS_THAN) {
            func = Hypergeom::cdf;
        } else {
            func = (dist, x) -> statisticBoschlooTwoSided(dist, x, fisherTolerance);
        }

        // All tables are: 0 <= i <= m  by  0 <= j <= n
        // Diagonal (upper-left to lower-right) strips of the possible
        // tables use the same hypergeometric distribution
        // (i.e. i+j == number of successes). To enumerate all requires
        // using the full range of all distributions: 0 <= i+j <= m+n.
        // Note the column sum m is fixed.
        final int mn = m + n;
        for (int k = 0; k <= mn; k++) {
            final Hypergeom dist = new Hypergeom(mn, k, m);
            final int lo = dist.getSupportLowerBound();
            final int hi = dist.getSupportUpperBound();
            for (int i = lo; i <= hi; i++) {
                if (func.value(dist, i) <= testStatistic) {
                    // j = k - i
                    tableList.add(i, k - i);
                }
            }
        }
        return statistic;
    }

    /**
     * Compute the nuisance parameter and p-value for the binomial model given the list
     * of possible tables.
     *
     * <p>The current method enumerates an initial set of points and stores local
     * extrema as candidates. Any candidate within 2% of the best is optionally
     * optimized; this is limited to the top 3 candidates. These settings
     * could be exposed as configurable options. Currently only the choice to optimize
     * or not is exposed.
     *
     * @param tableList List of tables.
     * @return [nuisance parameter, p-value]
     */
    private double[] computePValue(XYList tableList) {
        final DoubleUnaryOperator func = createBinomialModel(tableList);

        // Enumerate the range [LOWER, 1-LOWER] and save the best points for optimization
        final Candidates minima = new Candidates(MAX_CANDIDATES, MINIMA_EPS);
        final int n = points - 1;
        final double inc = (1.0 - 2 * LOWER_BOUND) / n;
        // Moving window of 3 values to identify minima.
        // px holds the position of the previous evaluated point.
        double v2 = 0;
        double v3 = func.applyAsDouble(LOWER_BOUND);
        double px = LOWER_BOUND;
        for (int i = 1; i < n; i++) {
            final double x = LOWER_BOUND + i * inc;
            final double v1 = v2;
            v2 = v3;
            v3 = func.applyAsDouble(x);
            addCandidate(minima, v1, v2, v3, px);
            px = x;
        }
        // Add the upper bound
        final double x = 1 - LOWER_BOUND;
        final double vn = func.applyAsDouble(x);
        addCandidate(minima, v2, v3, vn, px);
        addCandidate(minima, v3, vn, 0, x);

        final double[] min = minima.getMinimum();

        // Optionally optimize the best point(s) (if not already optimal)
        if (optimize && min[1] > -1) {
            final BrentOptimizer opt = new BrentOptimizer(SOLVER_RELATIVE_EPS, Double.MIN_VALUE);
            final BracketFinder bf = new BracketFinder();
            minima.forEach(candidate -> {
                double a = candidate[0];
                final double fa;
                // Attempt to bracket the minima. Use an initial second point placed relative to
                // the size of the interval: [x - increment, x + increment].
                // if a < 0.5 then add a small delta ; otherwise subtract the delta.
                final double b = a - Math.copySign(inc * INC_FRACTION, a - 0.5);
                if (bf.search(func, a, b, 0, 1)) {
                    // The bracket a < b < c must have f(b) < min(f(a), f(b))
                    final PointValuePair p = opt.optimize(func, bf.getLo(), bf.getHi(), bf.getMid(), bf.getFMid());
                    a = p.getPoint();
                    fa = p.getValue();
                } else {
                    // Mid-point is at one of the bounds (i.e. is 0 or 1)
                    a = bf.getMid();
                    fa = bf.getFMid();
                }
                if (fa < min[1]) {
                    min[0] = a;
                    min[1] = fa;
                }
            });
        }
        // Reverse the sign of the p-value to create a maximum.
        // Note that due to the summation the p-value can be above 1 so we clip the final result.
        // Note: Apply max then reverse sign. This will pass through spurious NaN values if
        // the p-value computation produced all NaNs.
        min[1] = -Math.max(-1, min[1]);
        return min;
    }

    /**
     * Creates the binomial model p-value function for the nuisance parameter.
     * Note: This function computes the negative p-value so is suitable for
     * optimization by a search for a minimum.
     *
     * @param tableList List of tables.
     * @return the function
     */
    private static DoubleUnaryOperator createBinomialModel(XYList tableList) {
        final int m = tableList.getMaxX();
        final int n = tableList.getMaxY();
        final int mn = m + n;
        // Compute the probability using logs
        final double[] c = new double[tableList.size()];
        final int[] ij = new int[tableList.size()];
        final int width = tableList.getWidth();

        // Compute the log binomial dynamically for a small number of values
        final IntToDoubleFunction binomM;
        final IntToDoubleFunction binomN;
        if (tableList.size() < mn) {
            binomM = k -> LogBinomialCoefficient.value(m, k);
            binomN = k -> LogBinomialCoefficient.value(n, k);
        } else {
            // Pre-compute all values
            binomM = createLogBinomialCoefficients(m);
            binomN = m == n ? binomM : createLogBinomialCoefficients(n);
        }

        // Handle special cases i+j == 0 and i+j == m+n.
        // These will occur only once, if at all. Mark if they occur.
        int flag = 0;
        int j = 0;
        for (int i = 0; i < c.length; i++) {
            final int index = tableList.get(i);
            final int x = index % width;
            final int y = index / width;
            final int xy = x + y;
            if (xy == 0) {
                flag |= 1;
            } else if (xy == mn) {
                flag |= 2;
            } else {
                ij[j] = xy;
                c[j] = binomM.applyAsDouble(x) + binomN.applyAsDouble(y);
                j++;
            }
        }

        final int size = j;
        final boolean ij0 = (flag & 1) != 0;
        final boolean ijmn = (flag & 2) != 0;
        return pi -> {
            final double logp = Math.log(pi);
            final double log1mp = Math.log1p(-pi);
            double sum = 0;
            for (int i = 0; i < size; i++) {
                // binom(m, i) * binom(n, j) * pi^(i+j) * (1-pi)^(m+n-i-j)
                sum += Math.exp(ij[i] * logp + (mn - ij[i]) * log1mp + c[i]);
            }
            // Add the simplified terms where the binomial is 1.0 and one power is x^0 == 1.0.
            // This avoids 0 * log(x) generating NaN when x is 0 in the case where pi was 0 or 1.
            // Reuse exp (not pow) to support pi approaching 0 or 1.
            if (ij0) {
                // pow(1-pi, mn)
                sum += Math.exp(mn * log1mp);
            }
            if (ijmn) {
                // pow(pi, mn)
                sum += Math.exp(mn * logp);
            }
            // The optimizer minimises the function so this returns -p.
            return -sum;
        };
    }

    /**
     * Create the natural logarithm of the binomial coefficient for all {@code k = [0, n]}.
     *
     * @param n Limit N.
     * @return ln binom(n, k)
     */
    private static IntToDoubleFunction createLogBinomialCoefficients(int n) {
        final double[] binom = new double[n + 1];
        // Exploit symmetry.
        // ignore: binom(n, 0) == binom(n, n) == 1
        int j = n - 1;
        for (int i = 1; i <= j; i++, j--) {
            binom[i] = LogBinomialCoefficient.value(n, i);
            binom[j] = binom[i];
        }
        return k -> binom[k];
    }

    /**
     * Add point 2 to the list of minima if neither neighbour value is lower.
     * <pre>{@code
     * !(v1 < v2 || v3 < v2)
     * }</pre>
     *
     * @param minima Candidate minima.
     * @param v1 First point function value.
     * @param v2 Second point function value.
     * @param v3 Third point function value.
     * @param x2 Second point.
     */
    private void addCandidate(Candidates minima, double v1, double v2, double v3, double x2) {
        final double min = v1 < v3 ? v1 : v3;
        if (min < v2) {
            // Lower neighbour(s)
            return;
        }
        // Add the candidate. This could be NaN but the candidate list handles this by storing
        // NaN only when no non-NaN values have been observed.
        minima.add(x2, v2);
    }

    /**
     * Check the input is a 2-by-2 contingency table.
     *
     * @param table Contingency table.
     * @throws IllegalArgumentException if the {@code table} is not a 2-by-2 table; any
     * table entry is negative; any column sum is zero; the table sum is zero or not an
     * integer; or the number of possible tables exceeds the maximum array capacity.
     */
    private static void checkTable(int[][] table) {
        Arguments.checkTable(table);
        // Must all be positive
        final int a = table[0][0];
        final int c = table[1][0];
        // checkTable has validated the total sum is < 2^31
        final int m = a + c;
        if (m == 0) {
            throw new InferenceException(InferenceException.ZERO_AT, COLUMN_SUM, 0);
        }
        final int b = table[0][1];
        final int d = table[1][1];
        final int n = b + d;
        if (n == 0) {
            throw new InferenceException(InferenceException.ZERO_AT, COLUMN_SUM, 1);
        }
        // Total possible tables must be a size we can track in an array (to compute the p-value)
        final long size = (m + 1L) * (n + 1L);
        if (size > MAX_TABLES) {
            throw new InferenceException(InferenceException.X_GT_Y, size, MAX_TABLES);
        }
    }
}
