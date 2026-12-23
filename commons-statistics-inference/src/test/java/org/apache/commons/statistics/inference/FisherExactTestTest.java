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
import java.util.function.Consumer;
import java.util.function.IntToDoubleFunction;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.apache.commons.numbers.combinatorics.BinomialCoefficient;
import org.apache.commons.statistics.distribution.HypergeometricDistribution;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Test cases for {@link FisherExactTest}.
 */
class FisherExactTestTest {

    @Test
    void testInvalidOptionsThrows() {
        final FisherExactTest test = FisherExactTest.withDefaults();
        Assertions.assertThrows(NullPointerException.class, () ->
            test.with((AlternativeHypothesis) null));
    }

    @Test
    void testFisherExactTestInvalidTableThrows() {
        assertFisherExactTestInvalidTableThrows(FisherExactTest.withDefaults()::statistic);
        assertFisherExactTestInvalidTableThrows(FisherExactTest.withDefaults()::test);
    }

    private void assertFisherExactTestInvalidTableThrows(Consumer<int[][]> action) {
        // Non 2-by-2 input
        Assertions.assertThrows(IllegalArgumentException.class, () -> action.accept(new int[3][3]));
        Assertions.assertThrows(IllegalArgumentException.class, () -> action.accept(new int[2][1]));
        Assertions.assertThrows(IllegalArgumentException.class, () -> action.accept(new int[1][2]));
        // Non-square input
        final int[][] x = {{1, 2}, {3}};
        Assertions.assertThrows(IllegalArgumentException.class, () -> action.accept(x));
        final int[][] y = {{1}, {2, 3}};
        Assertions.assertThrows(IllegalArgumentException.class, () -> action.accept(y));
    }

    @ParameterizedTest
    @CsvSource({
        "0, 0, 0, 0",
        // Overflow
        "2147483647, 1, 0, 0",
        "2147483647, 0, 1, 0",
        "2147483647, 0, 0, 1",
        "2147483647, 2147483647, 0, 0",
        "2147483647, 0, 2147483647, 0",
        "2147483647, 0, 0, 2147483647",
        "2147483647, 0, 2147483647, 2147483647",
        "2147483647, 2147483647, 0, 2147483647",
        "2147483647, 2147483647, 2147483647, 2147483647",
    })
    void testFisherExactTestThrows(int a, int b, int c, int d) {
        final int[][] table = {{a, b}, {c, d}};
        final FisherExactTest test = FisherExactTest.withDefaults();
        Assertions.assertThrows(IllegalArgumentException.class, () -> test.statistic(table), "statistic");
        Assertions.assertThrows(IllegalArgumentException.class, () -> test.test(table), "test");
    }

    /**
     * Test the Fisher exact test for each alternative hypothesis and all possible k given
     * the input table.
     */
    @ParameterizedTest
    @CsvSource({
        // Small tables are exact
        "0, 0, 1, 0",
        "1, 0, 1, 0",
        "0, 1, 1, 0",
        "1, 1, 1, 0",
        "8, 7, 13, 0",
        "10, 12, 24, 0",
        "20, 25, 43, 0",
        "28, 28, 56, 0",
        // Create a contingency table where the hypergeometric mode is 1.5
        "4, 2, 8, 0",
        // The epsilon here is due to a difference in summation of p-values. This test
        // sums all p-values in the same stream which uses an extended precision sum.
        // The FisherExactTest adds the CDF and SF which use standard precision summations.
        "20, 25, 57, 2e-15",
        "30, 40, 90, 2e-15",
    })
    void testFisherExactTest(int n, int kk, int nn, double eps) {
        final HypergeometricDistribution dist = HypergeometricDistribution.of(nn, kk, n);
        final int low = dist.getSupportLowerBound();
        final int high = dist.getSupportUpperBound();
        // Small tables use the numerators of the probabilities. These are exact integers with an
        // exact sum. The denominator is applied last.
        final boolean exact = nn <= 56;
        final IntToDoubleFunction pmf = exact ?
            i -> BinomialCoefficient.value(kk, i) * BinomialCoefficient.value(nn - kk, n - i) :
            dist::probability;
        final double[] pk = IntStream.rangeClosed(0, high)
            .mapToDouble(i -> i < low ? 0 : pmf.applyAsDouble(i)).toArray();
        final double denominator = exact ? BinomialCoefficient.value(nn, n) : 1;

        // Note: TestUtils.assertProbability expects exact equality when p is 0 or 1.
        // We *could* set the maximum for the sum to below 1 to avoid this.
        final double maxP = 1.0;

        final FisherExactTest twoSided = FisherExactTest.withDefaults();
        final FisherExactTest less = FisherExactTest.withDefaults().with(AlternativeHypothesis.LESS_THAN);
        final FisherExactTest greater = FisherExactTest.withDefaults().with(AlternativeHypothesis.GREATER_THAN);

        IntStream.rangeClosed(low, high).forEach(k -> {
            final int[][] table = {
                {k, kk - k},
                {n - k, nn - (n + kk) + k}
            };
            double expected;

            // One-sided
            expected = k == high ? 1 :
                Math.min(maxP, IntStream.rangeClosed(low, k).mapToDouble(i -> pk[i]).sum() / denominator);
            TestUtils.assertProbability(expected,
                less.test(table).getPValue(), eps,
                () -> "less than: k=" + k);

            expected = k == low ? 1 :
                Math.min(maxP, IntStream.rangeClosed(k, high).mapToDouble(i -> pk[i]).sum() / denominator);
            TestUtils.assertProbability(expected,
                greater.test(table).getPValue(), eps,
                () -> "greater than: k=" + k);

            // Two-sided
            // Find all i where Pr(X = i) <= Pr(X = k) and sum them.
            // Create an exact sum of 1.0 when all Pr(X = i) <= Pr(X = k).
            expected = IntStream.rangeClosed(low, high).noneMatch(i -> pk[i] > pk[k]) ? 1 :
                Math.min(maxP, Arrays.stream(pk).filter(x -> x <= pk[k]).sum() / denominator);
            TestUtils.assertProbability(expected,
                    twoSided.test(table).getPValue(), eps,
                () -> "two-sided: k=" + k);
        });
    }

    /**
     * Test the p-value at the mode.
     * See also Math-1644 which is relevant to the same situation in the BinomialTest.
     */
    @ParameterizedTest
    @MethodSource
    void testMode(int n, int kk, int nn, int k) {
        final int[][] table = {
            {k, kk - k},
            {n - k, nn - (n + kk) + k}
        };
        final double pval = FisherExactTest.withDefaults().test(table).getPValue();
        Assertions.assertTrue(pval <= 1, () -> "pval=" + pval);
    }

    static Stream<Arguments> testMode() {
        final Stream.Builder<Arguments> builder = Stream.builder();
        // k = mode = ceil((n+1)(K+1) / (N+2)) - 1, floor((n+1)(K+1) / (N+2))
        // Exact mode
        builder.add(Arguments.of(2, 2, 7, 1));
        builder.add(Arguments.of(4, 3, 8, 2));
        // Rounded
        builder.add(Arguments.of(2, 2, 5, 1));
        builder.add(Arguments.of(2, 2, 5, 2));
        builder.add(Arguments.of(4, 3, 10, 1));
        builder.add(Arguments.of(4, 3, 10, 2));
        // mode == 1.5
        builder.add(Arguments.of(4, 2, 8, 1));
        builder.add(Arguments.of(4, 2, 8, 2));
        return builder.build();
    }

    @ParameterizedTest
    @MethodSource
    void testFisherExactTest(int a, int b, int c, int d, double ratio, double[] p) {
        final int[][] table = {{a, b}, {c, d}};
        final double statistic = FisherExactTest.withDefaults().statistic(table);
        TestUtils.assertRelativelyEquals(ratio, statistic, 2e-16, "statistic");
        int i = 0;
        for (final AlternativeHypothesis h : AlternativeHypothesis.values()) {
            final SignificanceResult r = FisherExactTest.withDefaults().with(h).test(table);
            Assertions.assertEquals(statistic, r.getStatistic(), () -> h + ": statistic mismatch");
            TestUtils.assertProbability(p[i++], r.getPValue(), 1e-14, () -> h + ": p-value");
        }
    }

    static Stream<Arguments> testFisherExactTest() {
        // p-values are in the AlternativeHypothesis enum order: two-sided, greater, less
        // scipy.stats.fisher_exact (version 1.9.3)
        final Stream.Builder<Arguments> builder = Stream.builder();
        // SciPy's examples
        builder.add(Arguments.of(6, 2, 1, 4, 12,
            new double[] {0.10256410256410256, 0.08624708624708625, 0.9953379953379954}));
        builder.add(Arguments.of(8, 2, 1, 5, 20,
            new double[] {0.034965034965034975, 0.024475524475524483, 0.9991258741258742}));
        // Wikipedia example
        builder.add(Arguments.of(1, 9, 11, 3, 0.030303030303030304,
            new double[] {0.0027594561852200836, 0.9999663480953022, 0.0013797280926100418}));
        // Larger tables
        builder.add(Arguments.of(123, 92, 424, 313, 0.986951394585726,
            new double[] {0.9376713563018861, 0.5652358165696375, 0.4969777824620944}));
        builder.add(Arguments.of(123, 92, 424, 113, 0.3563115258408532,
            new double[] {4.434744613652278e-09, 0.9999999990211362, 2.826445350300923e-09}));
        builder.add(Arguments.of(67, 42, 23, 88, 6.10351966873706,
            new double[] {8.732787245248246e-10, 5.169903676658518e-10, 0.9999999999188225}));
        // Edge case tables
        builder.add(Arguments.of(0, 0, 0, 1, Double.NaN,
            new double[] {1, 1, 1}));
        builder.add(Arguments.of(1, 0, 0, 1, Double.POSITIVE_INFINITY,
            new double[] {1, 0.5, 1}));
        builder.add(Arguments.of(0, 1, 1, 0, 0,
            new double[] {1, 1, 0.5}));
        return builder.build();
    }

    /**
     * Test the two-sided p-value. When alternative tables have the same probability within
     * rounding error to the input table they can be misclassified as less extreme, i.e. not
     * counted as less-than-or-equal-to the input table. This can change the computed
     * p-value for the test statistic by a large amount.
     * See STATISTICS-104.
     */
    @ParameterizedTest
    @MethodSource
    void testTwoSidedPValue(int a, int b, int c, int d, double p) {
        final int[][] table = {{a, b}, {c, d}};
        final FisherExactTest test = FisherExactTest.withDefaults().with(AlternativeHypothesis.TWO_SIDED);
        final double p1 = test.test(table).getPValue();
        TestUtils.assertRelativelyEquals(p, p1, 8e-15, "p-value");
    }

    static Stream<Arguments> testTwoSidedPValue() {
        // Cases for STATISTICS-104
        return Stream.of(
            Arguments.of(0, 2, 2, 3, 1.0),
            Arguments.of(2, 8, 13, 7, 502.0 / 10005),
            // Equal probabilities that are not equal by symmetry
            Arguments.of(0, 6, 7, 4, 61.0 / 1768),
            Arguments.of(1, 10, 13, 7, 6311.0 / 930465)
        );
    }

    /**
     * Test the p-value is the same for a reflected table: swap the rows, swap the columns,
     * or transpose. A one-sided alternative is reversed by swapping the rows or columns.
     * Requires the reflected hypergeometric distribution to compute the same probabilities,
     * and each tail to be summed in the same order. See STATISTICS-104.
     */
    @ParameterizedTest
    @CsvSource({
        "0, 1, 2, 0",
        "0, 1, 3, 0",
        // K and n are the same distance from N/2
        "3, 3, 1, 3",
        // STATISTICS-104 cases
        "7, 12, 8, 3",
        "2, 8, 13, 7",
    })
    void testReflectionSymmetry(int a, int b, int c, int d) {
        final int[][] table = {{a, b}, {c, d}};
        final int[][] rows = {{c, d}, {a, b}};
        final int[][] cols = {{b, a}, {d, c}};
        final int[][] transpose = {{a, c}, {b, d}};
        final FisherExactTest two = FisherExactTest.withDefaults();
        final FisherExactTest less = two.with(AlternativeHypothesis.LESS_THAN);
        final FisherExactTest greater = two.with(AlternativeHypothesis.GREATER_THAN);
        final double p = two.test(table).getPValue();
        Assertions.assertEquals(p, two.test(rows).getPValue(), "two-sided: swap rows");
        Assertions.assertEquals(p, two.test(cols).getPValue(), "two-sided: swap columns");
        Assertions.assertEquals(p, two.test(transpose).getPValue(), "two-sided: transpose");
        final double pl = less.test(table).getPValue();
        final double pg = greater.test(table).getPValue();
        Assertions.assertEquals(pl, greater.test(rows).getPValue(), "less: swap rows");
        Assertions.assertEquals(pl, greater.test(cols).getPValue(), "less: swap columns");
        Assertions.assertEquals(pl, less.test(transpose).getPValue(), "less: transpose");
        Assertions.assertEquals(pg, less.test(rows).getPValue(), "greater: swap rows");
        Assertions.assertEquals(pg, less.test(cols).getPValue(), "greater: swap columns");
        Assertions.assertEquals(pg, greater.test(transpose).getPValue(), "greater: transpose");
    }
}
