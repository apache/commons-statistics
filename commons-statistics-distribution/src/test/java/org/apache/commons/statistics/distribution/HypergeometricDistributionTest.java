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

import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.apache.commons.numbers.core.Precision;
import org.apache.commons.rng.simple.RandomSource;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Test cases for {@link HypergeometricDistribution}.
 * Extends {@link BaseDiscreteDistributionTest}. See javadoc of that class for details.
 */
class HypergeometricDistributionTest extends BaseDiscreteDistributionTest {
    @Override
    DiscreteDistribution makeDistribution(Object... parameters) {
        final int populationSize = (Integer) parameters[0];
        final int numberOfSuccesses = (Integer) parameters[1];
        final int sampleSize = (Integer) parameters[2];
        return HypergeometricDistribution.of(populationSize, numberOfSuccesses, sampleSize);
    }

    @Override
    Object[][] makeInvalidParameters() {
        return new Object[][] {
            {0, 3, 5},
            {-1, 3, 5},
            {5, -1, 5},
            {5, 3, -1},
            {5, 6, 5},
            {5, 3, 6},
        };
    }

    @Override
    String[] getParameterNames() {
        return new String[] {"PopulationSize", "NumberOfSuccesses", "SampleSize"};
    }

    @Override
    protected double getRelativeTolerance() {
        return 5e-15;
    }

    //-------------------- Additional test cases -------------------------------

    @ParameterizedTest
    @MethodSource
    void testAdditionalMoments(int populationSize,
                               int numberOfSuccesses,
                               int sampleSize,
                               double mean, double variance) {
        final HypergeometricDistribution dist = HypergeometricDistribution.of(populationSize, numberOfSuccesses, sampleSize);
        testMoments(dist, mean, variance, DoubleTolerances.ulps(1));
    }

    static Stream<Arguments> testAdditionalMoments() {
        return Stream.of(
            Arguments.of(1500, 40, 100, 40d * 100d / 1500d, (100d * 40d * (1500d - 100d) * (1500d - 40d)) / (1500d * 1500d * 1499d)),
            Arguments.of(3000, 55, 200, 55d * 200d / 3000d, (200d * 55d * (3000d - 200d) * (3000d - 55d)) / (3000d * 3000d * 2999d))
        );
    }

    @Test
    void testLargeValues() {
        final int populationSize = 3456;
        final int sampleSize = 789;
        final int numberOfSucceses = 101;
        // data[i][3] contains P(x >= x).
        // It is tested using survivalProbability(x - 1)
        final double[][] data = {
            {0.0, 2.75646034603961e-12, 2.75646034603961e-12, 1.0},
            {1.0, 8.55705370142386e-11, 8.83269973602783e-11, 0.999999999997244},
            {2.0, 1.31288129219665e-9, 1.40120828955693e-9, 0.999999999911673},
            {3.0, 1.32724172984193e-8, 1.46736255879763e-8, 0.999999998598792},
            {4.0, 9.94501711734089e-8, 1.14123796761385e-7, 0.999999985326375},
            {5.0, 5.89080768883643e-7, 7.03204565645028e-7, 0.999999885876203},
            {20.0, 0.0760051397707708, 0.27349758476299, 0.802507555007781},
            {21.0, 0.087144222047629, 0.360641806810619, 0.72650241523701},
            {22.0, 0.0940378846881819, 0.454679691498801, 0.639358193189381},
            {23.0, 0.0956897500614809, 0.550369441560282, 0.545320308501199},
            {24.0, 0.0919766921922999, 0.642346133752582, 0.449630558439718},
            {25.0, 0.083641637261095, 0.725987771013677, 0.357653866247418},
            {96.0, 5.93849188852098e-57, 1.0, 6.01900244560712e-57},
            {97.0, 7.96593036832547e-59, 1.0, 8.05105570861321e-59},
            {98.0, 8.44582921934367e-61, 1.0, 8.5125340287733e-61},
            {99.0, 6.63604297068222e-63, 1.0, 6.670480942963e-63},
            {100.0, 3.43501099007557e-65, 1.0, 3.4437972280786e-65},
            {101.0, 8.78623800302957e-68, 1.0, 8.78623800302957e-68},
            // Out of domain
            {sampleSize + 1, 0, 1.0, 0},
        };

        testHypergeometricDistributionProbabilities(populationSize, sampleSize, numberOfSucceses, data);
    }

    private static void testHypergeometricDistributionProbabilities(int populationSize, int sampleSize,
        int numberOfSuccesses, double[][] data) {
        final HypergeometricDistribution dist = HypergeometricDistribution.of(populationSize, numberOfSuccesses, sampleSize);
        for (int i = 0; i < data.length; ++i) {
            final int x = (int)data[i][0];
            final double pmf = data[i][1];
            final double actualPmf = dist.probability(x);
            TestUtils.assertRelativelyEquals(() -> "Expected equals for <" + x + "> pmf", pmf, actualPmf, 1.0e-9);

            final double cdf = data[i][2];
            final double actualCdf = dist.cumulativeProbability(x);
            TestUtils.assertRelativelyEquals(() -> "Expected equals for <" + x + "> cdf", cdf, actualCdf, 1.0e-9);

            final double cdf1 = data[i][3];
            final double actualCdf1 = dist.survivalProbability(x - 1);
            TestUtils.assertRelativelyEquals(() -> "Expected equals for <" + x + "> cdf1", cdf1, actualCdf1, 1.0e-9);
        }
    }

    @Test
    void testMoreLargeValues() {
        final int populationSize = 26896;
        final int sampleSize = 895;
        final int numberOfSucceses = 55;
        final double[][] data = {
            {0.0, 0.155168304750504, 0.155168304750504, 1.0},
            {1.0, 0.29437545000746, 0.449543754757964, 0.844831695249496},
            {2.0, 0.273841321577003, 0.723385076334967, 0.550456245242036},
            {3.0, 0.166488572570786, 0.889873648905753, 0.276614923665033},
            {4.0, 0.0743969744713231, 0.964270623377076, 0.110126351094247},
            {5.0, 0.0260542785784855, 0.990324901955562, 0.0357293766229237},
            {20.0, 3.57101101678792e-16, 1.0, 3.78252101622096e-16},
            {21.0, 2.00551638598312e-17, 1.0, 2.11509999433041e-17},
            {22.0, 1.04317070180562e-18, 1.0, 1.09583608347287e-18},
            {23.0, 5.03153504903308e-20, 1.0, 5.266538166725e-20},
            {24.0, 2.2525984149695e-21, 1.0, 2.35003117691919e-21},
            {25.0, 9.3677424515947e-23, 1.0, 9.74327619496943e-23},
            {50.0, 9.83633962945521e-69, 1.0, 9.8677629437617e-69},
            {51.0, 3.13448949497553e-71, 1.0, 3.14233143064882e-71},
            {52.0, 7.82755221928122e-74, 1.0, 7.84193567329055e-74},
            {53.0, 1.43662126065532e-76, 1.0, 1.43834540093295e-76},
            {54.0, 1.72312692517348e-79, 1.0, 1.7241402776278e-79},
            {55.0, 1.01335245432581e-82, 1.0, 1.01335245432581e-82},
        };
        testHypergeometricDistributionProbabilities(populationSize, sampleSize, numberOfSucceses, data);
    }

    /**
     * Test Math-644 is ported from Commons Math 3 where the distribution had the function
     * upperCumulativeProbability(x) to compute P(X >= x). This has been replaced
     * in Commons Statistics with survivalProbability(x) which computes P(X > x). To
     * create the equivalent use survivalProbability(x - 1).
     */
    @Test
    void testMath644() {
        final int N = 14761461;  // population
        final int m = 1035;      // successes in population
        final int n = 1841;      // number of trials

        final int k = 0;
        final HypergeometricDistribution dist = HypergeometricDistribution.of(N, m, n);

        // Compute upper cumulative probability using the survival probability
        Assertions.assertEquals(0, Precision.compareTo(1.0, dist.survivalProbability(k - 1), 1));
        Assertions.assertTrue(Precision.compareTo(dist.cumulativeProbability(k), 0.0, 1) > 0);

        // another way to calculate the upper cumulative probability
        final double upper = 1.0 - dist.cumulativeProbability(k) + dist.probability(k);
        Assertions.assertEquals(0, Precision.compareTo(1.0, upper, 1));
    }

    @Test
    void testZeroTrials() {
        final int n = 11; // population
        final int m = 4;  // successes in population
        final int s = 0;  // number of trials

        final HypergeometricDistribution dist = HypergeometricDistribution.of(n, m, s);

        for (int i = 1; i <= n; i++) {
            final double p = dist.probability(i);
            Assertions.assertEquals(0, p, () -> "p=" + p);
        }
    }

    @Test
    void testMath1356() {
        final int n = 11;  // population
        final int m = 11;  // successes in population

        for (int s = 0; s <= n; s++) {
            final HypergeometricDistribution dist = HypergeometricDistribution.of(n, m, s);
            final double p = dist.probability(s);
            Assertions.assertEquals(1, p, () -> "p=" + p);
        }
    }

    @Test
    void testVariancePopulationSizeOne() {
        for (int k = 0; k <= 1; k++) {
            for (int n = 0; n <= 1; n++) {
                final HypergeometricDistribution dist = HypergeometricDistribution.of(1, k, n);
                Assertions.assertEquals(0.0, dist.getVariance());
            }
        }
    }

    @Test
    void testMath1021() {
        final int N = 43130568;
        final int m = 42976365;
        final int n = 50;
        final DiscreteDistribution.Sampler dist =
            HypergeometricDistribution.of(N, m, n).createSampler(RandomSource.XO_SHI_RO_256_PP.create());

        for (int i = 0; i < 100; i++) {
            final int sample = dist.sample();
            Assertions.assertTrue(0 <= sample, () -> "sample=" + sample);
            Assertions.assertTrue(sample <= n, () -> "sample=" + sample);
        }
    }

    @Test
    void testAdditionalCumulativeProbabilityHighPrecision() {
        // computed using R version 3.4.4
        testCumulativeProbabilityHighPrecision(
            HypergeometricDistribution.of(500, 70, 300),
            new int[] {10, 8},
            new double[] {2.4055720603264525e-17, 1.2848174992266236e-19},
            DoubleTolerances.relative(5e-14));
    }

    @Test
    void testAdditionalSurvivalProbabilityHighPrecision() {
        // computed using R version 3.4.4
        testSurvivalProbabilityHighPrecision(
            HypergeometricDistribution.of(500, 70, 300),
            new int[] {68, 69},
            new double[] {4.570379934029859e-16, 7.4187180434325268e-18},
            DoubleTolerances.relative(5e-14));
    }

    @ParameterizedTest
    @CsvSource({
        "1, 0, 0",
        "1, 1, 0",
        "1, 0, 1",
        "1, 1, 1",
        "2, 1, 1",
        "2, 1, 2",
        "2, 2, 1",
        "2, 2, 2",
        "3, 1, 1",
        "3, 1, 2",
        "3, 1, 3",
        "3, 2, 1",
        "3, 2, 2",
        "3, 2, 3",
        "3, 3, 1",
        "3, 3, 2",
        "3, 3, 3",
        // Mean = n * K / N
        "15, 9, 7", // 4.2
        "23, 13, 11", // 6.22
        "200, 130, 70", // 45.5
    })
    void testAdditionalInverseMapping(int populationSize, int numberOfSuccesses, int sampleSize) {
        final HypergeometricDistribution dist = HypergeometricDistribution.of(populationSize, numberOfSuccesses, sampleSize);
        final int[] points = IntStream.rangeClosed(dist.getSupportLowerBound(), dist.getSupportUpperBound()).toArray();
        testCumulativeProbabilityInverseMapping(dist, points);
        testSurvivalProbabilityInverseMapping(dist, points);
    }

    /**
     * Test parameter symmetry in the hypergeometric distribution.
     * The distribution has parameter symmetry for K and n:
     * <pre>
     * f(k; N, K, n) = f(k; N, n, K)
     * </pre>
     *
     * <p>Inexact paired values using symmetric 2x2 contingency tables created a bug in
     * the FisherExactTest in the inference module. See STATISTICS-104.
     */
    @ParameterizedTest
    @CsvSource({
        "7, 2, 3",
        "30, 10, 14",
        "30, 20, 14",
        "30, 10, 18",
        "30, 20, 18",
        // K and n are the same distance from N/2 (K + n = N)
        "10, 6, 4",
        "21, 6, 15",
        "26, 14, 12",
    })
    void testParameterSymmetry(int nn, int k, int n) {
        final HypergeometricDistribution dist1 = HypergeometricDistribution.of(nn, k, n);
        final HypergeometricDistribution dist2 = HypergeometricDistribution.of(nn, n, k);
        final int lo = dist1.getSupportLowerBound();
        final int hi = dist2.getSupportUpperBound();
        Assertions.assertEquals(lo, dist2.getSupportLowerBound());
        Assertions.assertEquals(hi, dist2.getSupportUpperBound());
        for (int i = lo; i <= hi; i++) {
            Assertions.assertEquals(dist1.logProbability(i), dist2.logProbability(i));
        }
    }

    /**
     * Test reflection symmetry in the hypergeometric distribution:
     * <pre>
     * f(k; N, K, n) = f(n - k; N, N - K, n)
     * f(k; N, K, n) = f(K - k; N, K, N - n)
     * </pre>
     *
     * <p>For a 2x2 contingency table {@code {{a, b}, {c, d}}} with {@code N = a + b + c + d},
     * {@code K = a + b}, {@code n = a + c} and {@code k = a} this is swapping the rows, or
     * swapping the columns, of the table.
     *
     * <p>Inexact paired values using reflected 2x2 contingency tables created a bug in
     * the UnconditionedExactTest in the inference module. The inference test enumerates all tables
     * with fixed column sums; this includes the table with swapped rows. See STATISTICS-104.
     */
    @ParameterizedTest
    @CsvSource({
        "19, 3, 1",
        "46, 6, 1",
        "16, 2, 15",
        "39, 25, 1",
        // Bimodal
        "7, 2, 2",
        "10, 2, 3",
        // STATISTICS-104 case
        "30, 10, 14",
    })
    void testReflectionSymmetry(int nn, int k, int n) {
        final HypergeometricDistribution dist = HypergeometricDistribution.of(nn, k, n);
        final HypergeometricDistribution rows = HypergeometricDistribution.of(nn, nn - k, n);
        final HypergeometricDistribution cols = HypergeometricDistribution.of(nn, k, nn - n);
        final int lo = dist.getSupportLowerBound();
        final int hi = dist.getSupportUpperBound();
        for (int i = lo; i <= hi; i++) {
            final double p = dist.logProbability(i);
            final int x = i;
            Assertions.assertEquals(p, rows.logProbability(n - i), () -> "swap rows: " + x);
            Assertions.assertEquals(p, cols.logProbability(k - i), () -> "swap columns: " + x);
        }
    }

    /**
     * Test symmetry in the hypergeometric distribution. Note it is symmetric when the
     * population proportion of successes equals 0.5, i.e. K (or n) = N/2 for an even population
     * size N. This test does not specify n. It can be any value as the distribution is
     * symmetric when p=0.5. The support for parameter symmetry of K or n should not
     * choose the min or max (which is consistent) but the value which creates the
     * binomial probability closest to 0.5. This is also consistent but enforces
     * symmetry support when either K = N/2, or n = N/2. The underlying binomial
     * probability computations are symmetric when p=0.5.
     *
     * <p>Inexact paired values either side of a symmetric distribution created a bug in
     * the FisherExactTest in the inference module. See STATISTICS-104.
     */
    @ParameterizedTest
    @CsvSource({
        "8, 4",
        // STATISTICS-104 case had a table using: N=30, k=10, n=15.
        // By parameter symmetry this is 30, 15, 10.
        // Note the UnconditionedExactTest uses a 2x2 contingency table: {{7, 12}, {8, 3}}.
        // This creates N=30; k=19; n=15. Using a fixed margin of n=15 the Boschloo
        // method enumerates all k in [0, 30]. Symmetry must be enforced otherwise
        // tables with the same two-sided p-value are different due to rounding error.
        "30, 15",
        // Large
        "300, 150",
    })
    void testSymmetry(int nn, int k) {
        for (int n = 0; n <= nn; n++) {
            final HypergeometricDistribution dist = HypergeometricDistribution.of(nn, k, n);
            final int lo = dist.getSupportLowerBound();
            final int hi = dist.getSupportUpperBound();
            for (int i = lo, j = hi; i < j; i++, j--) {
                Assertions.assertEquals(dist.logProbability(i), dist.logProbability(j));
            }
        }
    }

    /**
     * Test symmetry at the mode when there are two modes. The mode is:
     * <pre>
     * double v = ((double) k + 1) * ((double) n + 1) / (N + 2.0);
     * int m1 = (int) Math.ceil(v) - 1;
     * int m2 = (int) Math.floor(v);
     * </pre>
     *
     * <p>There are two modes when v is an exact integer.
     *
     * <p>Inexact paired values at a hypergeometric distribution mode exposed a bug in the
     * FisherExactTest in the inference module. See STATISTICS-104.
     */
    @ParameterizedTest
    @CsvSource({
        "2, 1, 1", // v = 2 * 2 / 4
        "4, 1, 2", // v = 2 * 3 / 6
        "7, 2, 2", // v = 3 * 3 / 9
        "10, 1, 5", // v = 2 * 6 / 12
        "16, 2, 5", // v = 3 * 6 / 18
        "16, 14, 5", // v = 15 * 6 / 18
        // Larger
        "1798, 9, 179", // v = 10 * 180 / 1800
        "1798, 19, 179", // v = 20 * 180 / 1800
        "1798, 129, 179", // v = 130 * 180 / 1800
        "1798, 179, 179", // v = 180 * 180 / 1800
        "17999998, 9, 1799999", // v = 10 * 1800000 / 18000000
        "17999998, 999, 1799999", // v = 1000 * 1800000 / 18000000
    })
    void testMode(int nn, int k, int n) {
        final HypergeometricDistribution dist = HypergeometricDistribution.of(nn, k, n);
        final double v = ((double) k + 1) * ((double) n + 1) / (nn + 2.0);
        final int m1 = (int) Math.ceil(v) - 1;
        final int m2 = (int) Math.floor(v);
        Assertions.assertEquals(m1 + 1, m2, () -> "m1 + 1: " + v);
        // Some cases fail unless the mode is handled within the
        // hypergeometric distribution. Using an exact BigDecimal summation of
        // the 3 log PMF values does not work.
        final double l1 = dist.logProbability(m1);
        Assertions.assertEquals(l1, dist.logProbability(m2), "mode");
        // Check the distribution is consistent. The rest of the probability
        // should add to 1. This does not work when n is very large as
        // the PMF or the CDF/SF are not accurate enough.
        if (dist.getSupportUpperBound() - dist.getSupportLowerBound() < 10000) {
            TestUtils.assertEquals(1, 2 * Math.exp(l1) +
                dist.cumulativeProbability(m1 - 1) + dist.survivalProbability(m2),
                DoubleTolerances.ulps(10), "cdf(m1-1) + pmf(m1) + pmf(m+1) + sf(m+1)");
        }
    }

    /**
     * Test the accuracy of the log probability. The expected values were computed using
     * mpmath. The hypergeometric probability is computed using three binomial probabilities.
     * These cases have a deviance part close to the threshold for the series expansion used
     * in the original saddle point algorithm. The direct formula has cancellation.
     */
    @ParameterizedTest
    @CsvSource({
        "6061, 3016, 5644, 2760, -15.39029604083473188635281",
        "3587, 2291, 1096, 565, -54.46908267550810392241396",
        "12546, 7876, 7987, 5412, -119.9396093080643549406196",
    })
    void testLogProbabilityAccuracy(int nn, int k, int n, int x, double expected) {
        final HypergeometricDistribution dist = HypergeometricDistribution.of(nn, k, n);
        TestUtils.assertEquals(expected, dist.logProbability(x), DoubleTolerances.ulps(2));
    }
}
