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
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.stream.Stream;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Test cases for {@link GTest}.
 */
class GTestTest {

    // Note: No implementation in R or scipy.stats

    // Some data for the tests are from p64-69 in: McDonald, J.H. 2009. Handbook of
    // Biological Statistics (2nd ed.). Sparky House Publishing, Baltimore,
    // Maryland. This is available online and provides spreadsheets to compute G:
    // https://www.biostathandbook.com/gtestgof.html
    // https://www.biostathandbook.com/gtestind.html

    // Reference values computed using Python Decimal (v3.14.7) with 50 digits.
    // The output is the statistic and the p-value for each case. The p-value is repeated for
    // each degrees of freedom adjustment.
    //
    // from decimal import *
    // getcontext().prec = 50
    // pi = Decimal('3.14159265358979323846264338327950288419716939937511')
    // def g(e, o):
    //     r = sum(o) / sum(e)
    //     return 2 * sum(x * (x / (y * r)).ln() for x, y in zip(o, e))
    // def sf(x, k):  # Chi-squared survival function
    //     x /= 2
    //     t, s = (2 * (x / pi).sqrt() if k % 2 else 1) * (-x).exp(), 1
    //     for i in range(200):
    //         if i >= k // 2:
    //             s -= t
    //         t *= x / (i + 1 + Decimal(k % 2) / 2)
    //     return s
    // for e, o in (('3 1', '423 133'),
    //              ('0.54 0.40 0.05 0.01', '70 79 3 4'),
    //              ('1 1', '70000001000000000 70000000000000000'),
    //              ('1 1 1 1', '70000001000000000 70000000000000000 70000000000000000 70000000000000000'),
    //              ('3 1', '300000002000000000 100000000000000000'),
    //              ('1 2 3 4', '100000001000000000 200000000000000000 300000000000000000 400000000000000000')):
    //     e, o = [[*map(Decimal, x.split())] for x in (e, o)]
    //     x = g(e, o)
    //     print(float(x), *[float(sf(x, k)) for k in range(len(e) - 1, 0, -1)])

    @Test
    void testInvalidOptionsThrows() {
        final GTest test = GTest.withDefaults();
        TestUtils.assertThrowsWithMessage(IllegalArgumentException.class,
            () -> test.withDegreesOfFreedomAdjustment(-1), "negative");
    }

    @Test
    void testGTestUniformThrows() {
        final GTest test = GTest.withDefaults();
        assertTestUniformThrows(test::statistic);
        assertTestUniformThrows(test::test);
        // Samples must be present, i.e. length > 1
        TestUtils.assertThrowsWithMessage(IllegalArgumentException.class,
            () -> test.statistic(new long[] {1}), "values", "size");
    }

    /**
     * Assert the test for goodness-of-fit to a uniform distribution of the
     * {@code observed} throws. This method is shared by the {@link GTest} and
     * {@link ChiSquareTest}.
     *
     * @param action Test for goodness-of-fit.
     */
    static void assertTestUniformThrows(Consumer<long[]> action) {
        // negative observed
        TestUtils.assertThrowsWithMessage(IllegalArgumentException.class,
            () -> action.accept(new long[] {1, -1}), "negative", "-1");
        // no data
        TestUtils.assertThrowsWithMessage(IllegalArgumentException.class,
            () -> action.accept(new long[5]), "no", "data");
        // x is null
        TestUtils.assertThrowsWithMessage(NullPointerException.class,
            () -> action.accept(null));
    }

    @ParameterizedTest
    @MethodSource
    void testGTestUniform(long[] obs, double statistic, double[] p) {
        final double s = GTest.withDefaults().statistic(obs);
        TestUtils.assertRelativelyEquals(statistic, s, 1e-14, "statistic");
        final SignificanceResult r = GTest.withDefaults().test(obs);
        Assertions.assertEquals(s, r.getStatistic(), "Different statistic");
        final double p2 = r.getPValue();
        TestUtils.assertProbability(p[0], p2, 1e-14, "p-value");
        // Changing degrees of freedom is not applicable when the
        // expected are uniform.
        final GTest test = GTest.withDefaults().withDegreesOfFreedomAdjustment(1);
        Assertions.assertEquals(p2, test.test(obs).getPValue(), "p-value");
    }

    static Stream<Arguments> testGTestUniform() {
        // Find all test cases where the expected is uniform,
        // then remove the expected from the arguments.
        return testGTest().filter(a -> {
            // Only those cases where the expected is uniform
            final double[] exp = (double[]) a.get()[0];
            for (int i = 1; i < exp.length; i++) {
                if (exp[0] != exp[i]) {
                    return false;
                }
            }
            return true;
        }).map(arg -> Arguments.of(Arrays.copyOfRange(arg.get(), 1, arg.get().length)));
    }

    @Test
    void testGTestThrows() {
        final GTest test = GTest.withDefaults();
        assertTestThrows(test::statistic);
        assertTestThrows(test::test);
        // Degrees of freedom error
        TestUtils.assertThrowsWithMessage(IllegalArgumentException.class,
            () -> test.test(new double[] {1, 1}, new long[] {1}), "degrees", "of", "freedom");
        final GTest test2 = test.withDegreesOfFreedomAdjustment(1);
        TestUtils.assertThrowsWithMessage(IllegalArgumentException.class,
            () -> test2.test(new double[] {1, 1}, new long[] {1, 1}), "degrees", "of", "freedom");
    }

    /**
     * Assert the test for goodness-of-fit on the {@code expected} and
     * {@code observed} throws. This method is shared by the {@link GTest} and
     * {@link ChiSquareTest}.
     *
     * @param action Test for goodness-of-fit.
     */
    static void assertTestThrows(BiConsumer<double[], long[]> action) {
        // Samples must be present, i.e. length > 1
        TestUtils.assertThrowsWithMessage(IllegalArgumentException.class,
            () -> action.accept(new double[] {1}, new long[] {1, 2}), "values", "size");
        // May be a size mismatch or degrees of freedom error
        TestUtils.assertThrowsWithMessage(IllegalArgumentException.class,
                () -> action.accept(new double[] {1, 1, 1}, new long[] {1, 2}), "values", "size");

        // Samples not same size, i.e. cannot be paired
        TestUtils.assertThrowsWithMessage(IllegalArgumentException.class,
            () -> action.accept(new double[] {1, 1}, new long[] {1, 2, 3}), "values", "size", "mismatch");

        // not strictly positive expected
        TestUtils.assertThrowsWithMessage(IllegalArgumentException.class,
            () -> action.accept(new double[] {0, 1}, new long[] {1, 1}), "0.0");
        TestUtils.assertThrowsWithMessage(IllegalArgumentException.class,
            () -> action.accept(new double[] {-0.5, 1}, new long[] {1, 1}), "-0.5");
        // negative observed
        TestUtils.assertThrowsWithMessage(IllegalArgumentException.class,
            () -> action.accept(new double[] {1, 1}, new long[] {1, -1}), "negative", "-1");

        // no data
        TestUtils.assertThrowsWithMessage(IllegalArgumentException.class,
            () -> action.accept(new double[] {1, 2, 3}, new long[3]), "no", "data");

        // x and y is null
        TestUtils.assertThrowsWithMessage(NullPointerException.class,
            () -> action.accept(null, null));

        // x or y is null
        TestUtils.assertThrowsWithMessage(NullPointerException.class,
            () -> action.accept(null, new long[] {1, 2}));
        TestUtils.assertThrowsWithMessage(NullPointerException.class,
            () -> action.accept(new double[] {1, 1}, null));
    }

    @ParameterizedTest
    @MethodSource
    void testGTest(double[] exp, long[] obs, double statistic, double[] p) {
        final GTest test = GTest.withDefaults();
        final double s = test.statistic(exp, obs);
        TestUtils.assertRelativelyEquals(statistic, s, 1e-14, "statistic");
        SignificanceResult r = test.test(exp, obs);
        Assertions.assertEquals(s, r.getStatistic(), "Different statistic");
        TestUtils.assertProbability(p[0], r.getPValue(), 1e-14, "p-value");
        // Changing degrees of freedom
        for (int i = 1; i < p.length; i++) {
            r = test.withDegreesOfFreedomAdjustment(i).test(exp, obs);
            Assertions.assertEquals(s, r.getStatistic(), "Different statistic");
            TestUtils.assertProbability(p[i], r.getPValue(), 1e-14, "p-value");
        }
    }

    static Stream<Arguments> testGTest() {
        final Stream.Builder<Arguments> builder = Stream.builder();
        // Statistic and p-value from Python Decimal (see above).
        // Previous values: 0.34872172558757, 0.554837623613194 (limited by rounding error).
        builder.add(Arguments.of(
            new double[] {3, 1},
            new long[] {423, 133},
            0.34872172558763087,
            new double[] {0.5548376236131599}));
        // p-values from Python Decimal (see above).
        // Previous values: 0.00433370617191827, 0.00139843767734328, 0.000288318409713092
        // (limited by rounding error).
        builder.add(Arguments.of(
            new double[] {0.54, 0.40, 0.05, 0.01},
            new long[] {70, 79, 3, 4},
            13.1447992204914,
            new double[] {0.004333706171918195, 0.0013984376773432572, 0.00028831840971308684}));
        // Uniform
        builder.add(Arguments.of(
            new double[] {0.25, 0.25, 0.25, 0.25},
            new long[] {21, 18, 24, 17},
            1.48199945461987,
            new double[] {0.686431034854903, 0.476637170057175, 0.223461950936231}));
        builder.add(Arguments.of(
            new double[] {0.125, 0.125, 0.125, 0.125, 0.125, 0.125, 0.125, 0.125},
            new long[] {21, 18, 28, 17, 13, 27, 13, 30},
            15.4039737622005,
            new double[] {0.0311559660417338, 0.0173370059187284, 0.00876873786129152}));
        // Zero counts
        builder.add(Arguments.of(
            new double[] {0.25, 0.25, 0.25, 0.25},
            new long[] {11, 8, 9, 0},
            16.6038347133959,
            new double[] {0.000852489082734623, 0.000248040788218953}));
        builder.add(Arguments.of(
            new double[] {1, 1, 1},
            new long[] {7, 0, 11},
            15.4930971961286,
            new double[] {0.000432231774708477, 0.0000828071000018937}));
        return builder.build();
    }

    @ParameterizedTest
    @MethodSource
    void testGTestLargeCounts(double[] exp, long[] obs, double statistic, double p) {
        final SignificanceResult r = GTest.withDefaults().test(exp, obs);
        TestUtils.assertRelativelyEquals(statistic, r.getStatistic(), 2e-7, "statistic");
        TestUtils.assertProbability(p, r.getPValue(), 1e-6, "p-value");
        if (Arrays.stream(exp).distinct().count() == 1) {
            final SignificanceResult r2 = GTest.withDefaults().test(obs);
            TestUtils.assertRelativelyEquals(statistic, r2.getStatistic(), 2e-7, "uniform statistic");
            TestUtils.assertProbability(p, r2.getPValue(), 1e-6, "uniform p-value");
        }
    }

    static Stream<Arguments> testGTestLargeCounts() {
        final Stream.Builder<Arguments> builder = Stream.builder();
        // Observed is close to expected. Reference values from Python Decimal (see above).
        builder.add(Arguments.of(
            new double[] {1, 1},
            new long[] {70000001000000000L, 70000000000000000L},
            7.142857091836735, 0.0075263153805823525));
        builder.add(Arguments.of(
            new double[] {1, 1, 1, 1},
            new long[] {70000001000000000L, 70000000000000000L, 70000000000000000L, 70000000000000000L},
            10.714285650510204, 0.013375554300710687));
        builder.add(Arguments.of(
            new double[] {3, 1},
            new long[] {300000002000000000L, 100000000000000000L},
            3.3333333203703703, 0.0678891553968254));
        builder.add(Arguments.of(
            new double[] {1, 2, 3, 4},
            new long[] {100000001000000000L, 200000000000000000L, 300000000000000000L, 400000000000000000L},
            8.999999967, 0.029290886973641225));
        return builder.build();
    }

    @ParameterizedTest
    @ValueSource(longs = {1, 10, 1000000000L, 1000000000000000L})
    void testGTestObservedEqualsExpected(long scale) {
        for (int i = 1; i <= 30; i++) {
            final long c = scale * i;
            assertZero(GTest.withDefaults().test(new long[] {c, c, c}));
            for (int j = 1; j <= 30; j++) {
                // The scale factor for the expected values is not exact
                assertZero(GTest.withDefaults().test(new double[] {7 * i, 7 * j}, new long[] {c, scale * j}));
            }
        }
    }

    /**
     * Assert the result is for a G statistic of zero. The statistic must not be negative.
     *
     * @param r Result.
     */
    private static void assertZero(SignificanceResult r) {
        final double g = r.getStatistic();
        Assertions.assertTrue(g >= 0, () -> "Negative statistic: " + g);
        Assertions.assertEquals(0, g, 1e-10, "statistic");
        Assertions.assertEquals(1, r.getPValue(), 1e-5, "p-value");
    }

    @Test
    void testGTestTableThrows() {
        assertTestTableThrows(GTest.withDefaults()::statistic);
        assertTestTableThrows(GTest.withDefaults()::test);
    }

    /**
     * Assert the test of independence on the n-by-m contingency table throws.
     * This method is shared by the {@link GTest} and {@link ChiSquareTest}.
     *
     * @param action Test of independence.
     */
    static void assertTestTableThrows(Consumer<long[][]> action) {
        // insufficient data
        TestUtils.assertThrowsWithMessage(IllegalArgumentException.class,
            () -> action.accept(new long[][] {{40, 22, 43}}), "categories", "size");
        TestUtils.assertThrowsWithMessage(IllegalArgumentException.class,
            () -> action.accept(new long[][] {{40}, {40}, {30}, {10}}), "values", "size");

        // non-rectangular input
        TestUtils.assertThrowsWithMessage(IllegalArgumentException.class,
            () -> action.accept(new long[][] {{40, 22, 43}, {91, 21, 28}, {60, 10}}), "non", "rectangular");

        // negative counts
        TestUtils.assertThrowsWithMessage(IllegalArgumentException.class,
            () -> action.accept(new long[][]  {{10, -2}, {30, 40}, {60, 90}}), "negative", "-2");

        TestUtils.assertThrowsWithMessage(IllegalArgumentException.class,
            () -> action.accept(new long[][] {{1, -2}, {1, -1}}), "negative", "-2");
        TestUtils.assertThrowsWithMessage(IllegalArgumentException.class,
            () -> action.accept(new long[][] {{1, 1}, {1, -1}}), "negative", "-1");

        // Sum of column/row zero
        TestUtils.assertThrowsWithMessage(IllegalArgumentException.class,
            () -> action.accept(new long[][] {{1, 0, 3}, {2, 0, 4}}), "column", "1", "zero");
        TestUtils.assertThrowsWithMessage(IllegalArgumentException.class,
            () -> action.accept(new long[][] {{0, 0, 0}, {2, 3, 4}}), "row", "0", "zero");

        TestUtils.assertThrowsWithMessage(NullPointerException.class,
            () -> action.accept(null));
    }

    @ParameterizedTest
    @MethodSource
    void testGTestTable(long[][] counts, double statistic, double p, double statisticEps, double pEps) {
        final double s = GTest.withDefaults().statistic(counts);
        TestUtils.assertRelativelyEquals(statistic, s, statisticEps, "statistic");
        final SignificanceResult r = GTest.withDefaults().test(counts);
        Assertions.assertEquals(s, r.getStatistic(), "Different statistic");
        TestUtils.assertProbability(p, r.getPValue(), pEps, "p-value");
    }

    static Stream<Arguments> testGTestTable() {
        final Stream.Builder<Arguments> builder = Stream.builder();
        builder.add(Arguments.of(
            new long[][] {{268, 199, 42}, {807, 759, 184}},
            7.30081707585487, 0.0259805125855789, 8e-13, 3e-12));
        builder.add(Arguments.of(
            new long[][] {{127, 99, 264}, {116, 67, 161}},
            6.2272884037302, 0.0444387162511812, 4e-13, 9e-13));
        builder.add(Arguments.of(
            new long[][] {{190, 149}, {42, 49}},
            2.81867561650324, 0.0931732525091412, 2e-13, 3e-13));
        builder.add(Arguments.of(
                new long[][] {
                    {268, 199, 43, 42},
                    {299, 178, 77, 67},
                    {345, 211, 56, 54}
                },
                17.5892726476959, 0.00734493823990698, 6e-13, 4e-12));
        // Zero counts
        builder.add(Arguments.of(
                new long[][] {{268, 199, 0, 42}, {807, 0, 759, 184}},
                986.235141341116, 1.74232879611265000E-213, 8e-13, 4e-12));
        // Large counts. Reference values computed using 70 digit arithmetic (Python decimal).
        builder.add(Arguments.of(
                new long[][] {{29000001000L, 29000000000L}, {87000000000L, 87000000000L}},
                1.2931034204072539e-05, 0.99713083347151688, 2e-7, 1e-9));
        builder.add(Arguments.of(
                new long[][] {{100000002000000000L, 100000000000000000L}, {100000000000000000L, 100000000000000000L}},
                9.9999998500000018, 0.0015654023855080528, 2e-7, 1e-6));
        builder.add(Arguments.of(
                new long[][] {{10, 0}, {100000000000000000L, 100000000000000000L}},
                13.862943611198906, 0.00019663765560209783, 1e-14, 1e-13));
        return builder.build();
    }

    @ParameterizedTest
    @ValueSource(longs = {1, 10, 1000000000L, 1000000000000000L})
    void testGTestTableIndependent(long scale) {
        // Rows and columns are exactly independent: G = 0
        for (int i = 1; i <= 30; i++) {
            for (int j = 1; j <= 30; j++) {
                final long[][] counts = {{scale * i, scale * j}, {3 * scale * i, 3 * scale * j}};
                assertZero(GTest.withDefaults().test(counts));
            }
        }
    }

    @ParameterizedTest
    @MethodSource
    void testScaling(double[] expected, long[] observed) {
        final GTest test = GTest.withDefaults();
        final double g = test.statistic(expected, observed);
        // Scale observed
        for (final int scale : new int[] {2, 3, 4}) {
            final long[] o = Arrays.stream(observed).map(x -> x * scale).toArray();
            TestUtils.assertRelativelyEquals(scale * g, test.statistic(expected, o), 2e-15, () -> "scale o: " + scale);
        }
        for (final double scale : new double[] {0.25, 0.5, 2}) {
            final double[] e = Arrays.stream(expected).map(x -> x * scale).toArray();
            TestUtils.assertRelativelyEquals(g, test.statistic(e, observed), 1e-15, () -> "scale e: " + scale);
        }
    }

    static Stream<Arguments> testScaling() {
        final Stream.Builder<Arguments> builder = Stream.builder();
        // Sum to a power of 2 (32)
        builder.add(Arguments.of(new double[] {8, 8, 8, 8}, new long[] {9, 7, 10, 6}));
        builder.add(Arguments.of(new double[] {6, 7, 8, 9}, new long[] {9, 7, 10, 6}));
        builder.add(Arguments.of(new double[] {0.1, 0.2, 0.3, 0.4, 0.5}, new long[] {1, 3, 2, 5, 4}));
        return builder.build();
    }
}
