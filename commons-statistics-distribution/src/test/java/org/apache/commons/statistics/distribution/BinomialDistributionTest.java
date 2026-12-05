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

import java.math.BigDecimal;
import java.math.BigInteger;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Test cases for {@link BinomialDistribution}.
 * Extends {@link BaseDiscreteDistributionTest}. See javadoc of that class for details.
 */
class BinomialDistributionTest extends BaseDiscreteDistributionTest {
    @Override
    DiscreteDistribution makeDistribution(Object... parameters) {
        final int n = (Integer) parameters[0];
        final double p = (Double) parameters[1];
        return BinomialDistribution.of(n, p);
    }


    @Override
    Object[][] makeInvalidParameters() {
        return new Object[][] {
            {-1, 0.1},
            {10, -0.1},
            {10, 1.1},
        };
    }

    @Override
    String[] getParameterNames() {
        return new String[] {"NumberOfTrials", "ProbabilityOfSuccess"};
    }

    @Override
    protected double getRelativeTolerance() {
        // Tolerance is 8.881784197001252E-16
        return 4 * RELATIVE_EPS;
    }

    //-------------------- Additional test cases -------------------------------

    @Test
    void testMath718() {
        // For large trials the evaluation of ContinuedFraction was inaccurate.
        // Do a sweep over several large trials to test if the current implementation is
        // numerically stable.

        for (int trials = 500000; trials < 20000000; trials += 100000) {
            final BinomialDistribution dist = BinomialDistribution.of(trials, 0.5);
            final int p = dist.inverseCumulativeProbability(0.5);
            Assertions.assertEquals(trials / 2, p);
        }
    }

    /**
     * Test special case of probability of success 0.0.
     */
    @ParameterizedTest
    @ValueSource(ints = {0, 1, 2, 3, 10})
    void testProbabilityOfSuccess0(int n) {
        // The sign of p should not matter.
        // Exact equality checks no -0.0 values are generated.
        for (final double p : new double[] {-0.0, 0.0}) {
            final BinomialDistribution dist = BinomialDistribution.of(n, p);
            for (int k = -1; k <= n + 1; k++) {
                Assertions.assertEquals(k == 0 ? 1.0 : 0.0, dist.probability(k));
                Assertions.assertEquals(k == 0 ? 0.0 : Double.NEGATIVE_INFINITY, dist.logProbability(k));
                Assertions.assertEquals(k >= 0 ? 1.0 : 0.0, dist.cumulativeProbability(k));
                Assertions.assertEquals(k >= 0 ? 0.0 : 1.0, dist.survivalProbability(k));
            }
        }
    }

    /**
     * Test special case of probability of success 1.0.
     */
    @ParameterizedTest
    @ValueSource(ints = {0, 1, 2, 3, 10})
    void testProbabilityOfSuccess1(int n) {
        final BinomialDistribution dist = BinomialDistribution.of(n, 1);
        // Exact equality checks no -0.0 values are generated.
        for (int k = -1; k <= n + 1; k++) {
            Assertions.assertEquals(k == n ? 1.0 : 0.0, dist.probability(k));
            Assertions.assertEquals(k == n ? 0.0 : Double.NEGATIVE_INFINITY, dist.logProbability(k));
            Assertions.assertEquals(k >= n ? 1.0 : 0.0, dist.cumulativeProbability(k));
            Assertions.assertEquals(k >= n ? 0.0 : 1.0, dist.survivalProbability(k));
        }
    }

    @ParameterizedTest
    @ValueSource(doubles = {0, 1, 0.01, 0.99, 1e-17, 0.3645257e-8, 0.123415276368128, 0.67834532657232434})
    void testNumberOfTrials0(double p) {
        final BinomialDistribution dist = BinomialDistribution.of(0, p);
        // Edge case where the probability is ignored when computing the result
        for (int k = -1; k <= 2; k++) {
            Assertions.assertEquals(k == 0 ? 1.0 : 0.0, dist.probability(k));
            Assertions.assertEquals(k == 0 ? 0.0 : Double.NEGATIVE_INFINITY, dist.logProbability(k));
            Assertions.assertEquals(k >= 0 ? 1.0 : 0.0, dist.cumulativeProbability(k));
            Assertions.assertEquals(k >= 0 ? 0.0 : 1.0, dist.survivalProbability(k));
        }
    }

    @ParameterizedTest
    @ValueSource(doubles = {0, 1, 0.01, 0.99, 1e-17, 0.3645257e-8, 0.123415276368128, 0.67834532657232434})
    void testNumberOfTrials1(double p) {
        final BinomialDistribution dist = BinomialDistribution.of(1, p);
        // Edge case where the probability should be exact
        Assertions.assertEquals(0.0, dist.probability(-1));
        Assertions.assertEquals(1 - p, dist.probability(0));
        Assertions.assertEquals(p, dist.probability(1));
        Assertions.assertEquals(0.0, dist.probability(2));
        Assertions.assertEquals(Double.NEGATIVE_INFINITY, dist.logProbability(-1));
        // Current implementation does not use log1p so allow an error tolerance
        TestUtils.assertEquals(Math.log1p(-p), dist.logProbability(0), DoubleTolerances.ulps(1));
        Assertions.assertEquals(Math.log(p), dist.logProbability(1));
        Assertions.assertEquals(Double.NEGATIVE_INFINITY, dist.logProbability(2));
        Assertions.assertEquals(0.0, dist.cumulativeProbability(-1));
        Assertions.assertEquals(1 - p, dist.cumulativeProbability(0));
        Assertions.assertEquals(1.0, dist.cumulativeProbability(1));
        Assertions.assertEquals(1.0, dist.cumulativeProbability(2));
        Assertions.assertEquals(1.0, dist.survivalProbability(-1));
        Assertions.assertEquals(p, dist.survivalProbability(0));
        Assertions.assertEquals(0.0, dist.survivalProbability(1));
        Assertions.assertEquals(0.0, dist.survivalProbability(2));
    }

    /**
     * Special case for x=0.
     * This hits cases where the SaddlePointExpansionUtils are not used for
     * probability functions. It ensures the edge case handling in BinomialDistribution
     * matches the original logic in the saddle point expansion. This x=0 logic is used
     * by the related hypergeometric distribution and covered by test cases for that
     * distribution ensuring it is correct.
     */
    @ParameterizedTest
    @ValueSource(doubles = {0, 1, 0.01, 0.99, 1e-17, 0.3645257e-8, 0.123415276368128, 0.67834532657232434})
    void testX0(double p) {
        for (final int n : new int[] {0, 1, 10}) {
            final BinomialDistribution dist = BinomialDistribution.of(n, p);
            final double expected = SaddlePointExpansionUtils.logBinomialProbability(0, n, p, 1 - p);
            Assertions.assertEquals(expected, dist.logProbability(0));
        }
    }

    /**
     * Test the probability functions at the lower and upper bounds when the p-values
     * are very small. The expected results should be within 1 ULP of an exact
     * computation for pmf(x=0) and pmf(x=n). These values can be computed using
     * java.lang.Math functions.
     *
     * <p>The next value, e.g. pmf(x=1) and cdf(x=1), is asserted to the specified
     * relative error tolerance. These values require computations using p and 1-p
     * and are less exact.
     *
     * @param n Number of trials
     * @param p Probability of success
     * @param eps1 Relative error tolerance for pmf(x=1)
     * @param epsn1 Relative error tolerance for pmf(x=n-1)
     */
    @ParameterizedTest
    @CsvSource({
        // Min p-value is shown for reference.
        "100, 0.50, 8e-15, 8e-15", // 7.888609052210118E-31
        "100, 0.01, 1e-15, 3e-14", // 1.000000000000002E-200
        "100, 0.99, 4e-15, 1e-15", // 1.0000000000000887E-200
        "140, 0.01, 1e-15, 2e-13", // 1.0000000000000029E-280
        "140, 0.99, 2e-13, 1e-15", // 1.0000000000001244E-280
        "50, 0.001, 1e-15, 5e-14", // 1.0000000000000011E-150
        "50, 0.999, 3e-14, 1e-15", // 1.0000000000000444E-150
    })
    void testBounds(int n, double p, double eps1, double epsn1) {
        final BinomialDistribution dist = BinomialDistribution.of(n, p);
        final BigDecimal prob0 = binomialProbability(n, p, 0);
        final BigDecimal probn = binomialProbability(n, p, n);
        final double p0 = prob0.doubleValue();
        final double pn = probn.doubleValue();

        // Require very small non-zero probabilities to make the test difficult.
        // Check using 2^-53 so that at least one p-value satisfies 1 - p == 1.
        final double minp = Math.min(p0, pn);
        Assertions.assertTrue(minp < 0x1.0p-53, () -> "Test should target small p-values: " + minp);
        Assertions.assertTrue(minp > Double.MIN_NORMAL, () -> "Minimum P-value should not be sub-normal: " + minp);

        // Almost exact at the bounds
        final DoubleTolerance tol1 = DoubleTolerances.ulps(1);
        TestUtils.assertEquals(p0, dist.probability(0), tol1, "pmf(0)");
        TestUtils.assertEquals(pn, dist.probability(n), tol1, "pmf(n)");
        // Consistent at the bounds
        Assertions.assertEquals(dist.probability(0), dist.cumulativeProbability(0), "pmf(0) != cdf(0)");
        Assertions.assertEquals(dist.probability(n), dist.survivalProbability(n - 1), "pmf(n) != sf(n-1)");

        // Test probability and log probability are consistent.
        // Avoid log when p-value is close to 1.
        if (p0 < 0.9) {
            TestUtils.assertEquals(Math.log(p0), dist.logProbability(0), tol1, "log(pmf(0)) != logpmf(0)");
        } else {
            TestUtils.assertEquals(p0, Math.exp(dist.logProbability(0)), tol1, "pmf(0) != exp(logpmf(0))");
        }
        if (pn < 0.9) {
            TestUtils.assertEquals(Math.log(pn), dist.logProbability(n), tol1, "log(pmf(n)) != logpmf(n)");
        } else {
            TestUtils.assertEquals(pn, Math.exp(dist.logProbability(n)), tol1, "pmf(n) != exp(logpmf(n))");
        }

        // The next probability is accurate to the specified tolerance.
        final BigDecimal prob1 = binomialProbability(n, p, 1);
        final BigDecimal probn1 = binomialProbability(n, p, n - 1);
        TestUtils.assertEquals(prob1.doubleValue(), dist.probability(1), createRelTolerance(eps1), "pmf(1)");
        TestUtils.assertEquals(probn1.doubleValue(), dist.probability(n - 1), createRelTolerance(epsn1), "pmf(n-1)");

        // Check the cumulative functions
        final double cdf1 = prob0.add(prob1).doubleValue();
        final double sfn2 = probn.add(probn1).doubleValue();
        TestUtils.assertEquals(cdf1, dist.cumulativeProbability(1), createRelTolerance(eps1), "cmf(1)");
        TestUtils.assertEquals(sfn2, dist.survivalProbability(n - 2), createRelTolerance(epsn1), "sf(n-2)");
    }

    /**
     * Compute the binomial distribution probability mass function using exact
     * arithmetic.
     *
     * <p>This has no error handling for invalid arguments.
     *
     * <p>Warning: BigDecimal has a limit on the size of the exponent for the power
     * function. This method has not been extensively tested with very small
     * p-values, large n or large k. Use of a MathContext to round intermediates may be
     * required to reduce memory consumption. The binomial coefficient may not
     * compute for large n and k ~ n/2.
     *
     * @param n Number of trials (must be positive)
     * @param p Probability of success (in [0, 1])
     * @param k Number of successes (must be positive)
     * @return pmf(X=k)
     */
    private static BigDecimal binomialProbability(int n, double p, int k) {
        final int nmk = n - k;
        final int m = Math.min(k, nmk);
        // Probability component: p^k * (1-p)^(n-k)
        final BigDecimal bp = new BigDecimal(p);
        final BigDecimal result = bp.pow(k).multiply(
                 BigDecimal.ONE.subtract(bp).pow(nmk));
        // Compute the binomial coefficient
        // Simple edge cases first.
        if (m == 0) {
            return result;
        } else if (m == 1) {
            return result.multiply(new BigDecimal(n));
        }
        // See org.apache.commons.numbers.combinatorics.BinomialCoefficient
        BigInteger nCk = BigInteger.ONE;
        int i = n - m + 1;
        for (int j = 1; j <= m; j++) {
            nCk = nCk.multiply(BigInteger.valueOf(i)).divide(BigInteger.valueOf(j));
            i++;
        }
        return new BigDecimal(nCk).multiply(result);
    }

    /**
     * Test symmetry in the binomial distribution when p=0.5.
     *
     * <p>Inexact paired values either side of a symmetric distribution created a bug in the
     * BinomialTest in the inference module. See STATISTICS-104.
     * Error cases were for n in {3, 13, 19, 21}.
     */
    @ParameterizedTest
    @ValueSource(ints = {1, 2, 3, 10, 11, 12, 13, 19, 21, 30, 31, 100, 101})
    void testSymmetry(int n) {
        final BinomialDistribution dist = BinomialDistribution.of(n, 0.5);
        for (int i = 0; i <= n / 2; i++) {
            Assertions.assertEquals(dist.logProbability(i), dist.logProbability(n - i));
        }
    }

    /**
     * Test symmetry at the mode when there are two modes. The mode is:
     * <pre>
     * int m1 = (int) Math.ceil((n + 1.0) * p) - 1;
     * int m2 = (int) Math.floor((n + 1.0) * p);
     * </pre>
     *
     * <p>There are two modes when (n+1) * p is an exact integer.
     *
     * <p>Inexact paired values at a bimodal distribution exposed a bug in the
     * BinomialTest in the inference module. See STATISTICS-104.
     */
    @ParameterizedTest
    @CsvSource({
        // Require (n+1)*p to be integer
        // p = integer / (n+1) is a representable double

        // 1-digit representable double is the p=0.5 symmetry case

        // 2-digit representable doubles
        "3, 0.25", // 1/4
        "3, 0.75", // 3/4
        "7, 0.25", // 1/4
        "7, 0.75", // 3/4
        "11, 0.25", // 1/4
        "11, 0.75", // 3/4
        // 3-digit representable doubles
        "7, 0.125", // 1/8
        "7, 0.375", // 3/8
        "7, 0.625", // 5/8
        "7, 0.875", // 7/8
        "15, 0.125", // 1/8
        "15, 0.375", // 3/8
        "15, 0.625", // 5/8
        "15, 0.875", // 7/8
        "23, 0.125", // 1/8
        "23, 0.375", // 3/8
        "23, 0.625", // 5/8
        "23, 0.875", // 7/8
        // Larger
        "1023, 0.908203125", // 930/1024
        "1023, 0.9091796875", // 931/1024
        "1023, 0.91015625", // 932/1024
        "1023, 0.9111328125", // 933/1024
        "2147483647, 4.6566128730773926E-10", // 1/2^31
        "2147483647, 0.16986663592979312", // 364785823/2^31
        "2147483647, 0.8217924381606281", // 1764785823/2^31
        "2147483647, 0.9999999995343387", // (2^31 - 1)/2^31
    })
    void testMode(int n, double p) {
        final BinomialDistribution dist = BinomialDistribution.of(n, p);
        final int m1 = (int) Math.ceil((n + 1.0) * p) - 1;
        final int m2 = (int) Math.floor((n + 1.0) * p);
        Assertions.assertEquals(m1 + 1, m2, () -> "m1 + 1: " + (n + 1.0) * p);
        // Some cases fail unless the mode is handled within the distribution
        final double l1 = dist.logProbability(m1);
        Assertions.assertEquals(l1, dist.logProbability(m2), "mode");
        final double p1 = dist.probability(m1);
        Assertions.assertEquals(p1, dist.probability(m2), "mode pmf");
        // Ensure coverage of logic to detect both lower and upper mode.
        // The method must be called with a value that is not either mode.
        if (m1 > 0) {
            Assertions.assertTrue(dist.logProbability(m1 - 1) < l1, "Below lower mode");
            Assertions.assertTrue(dist.probability(m1 - 1) < p1, "Below lower mode pmf");
        }
        if (m2 < n) {
            Assertions.assertTrue(dist.logProbability(m2 + 1) < l1, "Above lower mode");
            Assertions.assertTrue(dist.probability(m2 + 1) < p1, "Above lower mode pmf");
        }
        // Check the distribution is consistent. The rest of the probability
        // should add to 1. This does not work when n is very large as
        // the PMF or the CDF/SF are not accurate enough.
        if (n < 100000) {
            TestUtils.assertEquals(1, 2 * Math.exp(l1) +
                dist.cumulativeProbability(m1 - 1) + dist.survivalProbability(m2),
                DoubleTolerances.ulps(10), "cdf(m1-1) + pmf(m1) + pmf(m+1) + sf(m+1)");
        }
    }

    /**
     * STATISTICS-104 updated the binomial log probability to support symmetry.
     * One test case resource file failed at the existing 2e-15 accuracy.
     * This documents the change of tolerance around the failing value.
     */
    @Test
    void testStatistics104PMF() {
        final BinomialDistribution dist = BinomialDistribution.of(10, 0.3);
        // R value from the reference file:
        // 1.3778099999999990615e-04
        // Java implementation can output either:
        // 1.377810000000004E-4
        // 1.377809999999999E-4
        // This is due to a difference in the JDK Math implementation.
        // The saddle-point expansion uses log and the PMF uses exp.
        // log(1.377810000000004E-4) and log(1.377809999999999E-4) are 2 ULP apart.
        final double pj = dist.probability(9);
        // The exact result is:
        // new BigDecimal(0.3).pow(9).multiply(new BigDecimal(1 - 0.3)).multiply(new BigDecimal(10)).doubleValue()
        final double expected = 1.3778099999999993E-4;
        TestUtils.assertEquals(expected, pj, DoubleTolerances.ulps(17));
        // The two PMF values are -1 or +17 ULP to the exact result rounded to double.
        // If the Java version computes the upper one then it is 18 ULP different from R.
        // The test case has been updated to use 2^-48 relative eps (5 bits) ~ 4e-15.
        TestUtils.assertEquals(expected, 1.377810000000004E-4, DoubleTolerances.ulps(17));
        TestUtils.assertEquals(expected, 1.377809999999999E-4, DoubleTolerances.ulps(1));
    }
}
