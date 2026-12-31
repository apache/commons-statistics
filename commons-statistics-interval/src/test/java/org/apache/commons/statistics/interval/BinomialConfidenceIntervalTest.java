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
package org.apache.commons.statistics.interval;

import java.util.function.Supplier;
import java.util.stream.Stream;
import java.util.stream.Stream.Builder;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Test cases for {@link BinomialConfidenceInterval}.
 */
class BinomialConfidenceIntervalTest {
    @ParameterizedTest
    @EnumSource
    void testInvalidArgumentsThrow(BinomialConfidenceInterval method) {
        int n = 10;
        int x = 5;
        double alpha = 0.05;
        Assertions.assertDoesNotThrow(() -> method.fromErrorRate(n, x, alpha));
        // n <= 0
        Assertions.assertThrows(IllegalArgumentException.class, () -> method.fromErrorRate(-1, x, alpha));
        Assertions.assertThrows(IllegalArgumentException.class, () -> method.fromErrorRate(0, x, alpha));
        // x < 0
        Assertions.assertDoesNotThrow(() -> method.fromErrorRate(n, 0, alpha));
        Assertions.assertThrows(IllegalArgumentException.class, () -> method.fromErrorRate(n, -1, alpha));
        // x > n
        Assertions.assertDoesNotThrow(() -> method.fromErrorRate(n, n, alpha));
        Assertions.assertThrows(IllegalArgumentException.class, () -> method.fromErrorRate(n, n + 1, alpha));
        // alpha not in (0, 1)
        Assertions.assertDoesNotThrow(() -> method.fromErrorRate(n, x, Math.nextUp(0.0)));
        Assertions.assertDoesNotThrow(() -> method.fromErrorRate(n, x, Math.nextDown(1.0)));
        Assertions.assertThrows(IllegalArgumentException.class, () -> method.fromErrorRate(n, x, 0.0));
        Assertions.assertThrows(IllegalArgumentException.class, () -> method.fromErrorRate(n, x, 1.0));
        Assertions.assertThrows(IllegalArgumentException.class, () -> method.fromErrorRate(n, x, -0.01));
        Assertions.assertThrows(IllegalArgumentException.class, () -> method.fromErrorRate(n, x, 1.01));
        Assertions.assertThrows(IllegalArgumentException.class, () -> method.fromErrorRate(n, x, Double.NaN));
    }

    @ParameterizedTest
    @MethodSource()
    void testInterval(BinomialConfidenceInterval method, int n, int x, double alpha,
            double lower, double upper, double relativeError) {
        final Interval i = method.fromErrorRate(n, x, alpha);
        Assertions.assertEquals(lower, i.getLowerBound(), lower * relativeError, "lower");
        Assertions.assertEquals(upper, i.getUpperBound(), upper * relativeError, "upper");
    }

    static Stream<Arguments> testInterval() {
        final Builder<Arguments> builder = Stream.builder();
        // Cases taken from Commons Math.
        // Results generated using Python statsmodels.stats.proportion.proportion_confint
        // with method parameter:
        // normal : asymptotic normal approximation
        // agresti_coull : Agresti-Coull interval
        // beta : Clopper-Pearson interval based on Beta distribution
        // wilson : Wilson Score interval
        // jeffreys : Jeffreys Bayesian Interval
        // E.g.
        // proportion_confint(0,10,method='beta') = (0, 0.3084971078187608)
        final int n = 500;
        final int x = 50;
        final double alpha = 0.1;
        add(builder, BinomialConfidenceInterval.NORMAL_APPROXIMATION, n, x, alpha, 0.07793197286259657, 0.12206802713740345, 1e-15);
        add(builder, BinomialConfidenceInterval.WILSON_SCORE, n, x, alpha, 0.0800391858824593, 0.12426638582141426, 1e-15);
        add(builder, BinomialConfidenceInterval.JEFFREYS, n, x, alpha, 0.07963646817350203, 0.1237728842019873, 1e-15);
        add(builder, BinomialConfidenceInterval.CLOPPER_PEARSON, n, x, alpha, 0.07873857004520295, 0.1248658074138089, 1e-15);
        add(builder, BinomialConfidenceInterval.AGRESTI_COULL, n, x, alpha, 0.07993520614825012, 0.12437036555562345, 1e-15);
        // Expand Commons Math Clopper-Pearson test to all methods.
        // Test MATH-1421: lower >= 0 when x=0
        BinomialConfidenceInterval method;
        method = BinomialConfidenceInterval.NORMAL_APPROXIMATION;
        add(builder, method, 10, 0, 0.05, 0, 0, 1e-15);
        add(builder, method, 10, 10, 0.05, 1, 1, 1e-15);
        add(builder, method, 10, 3, 0.05, 0.015974234910674567, 0.5840257650893255, 1e-15);
        add(builder, method, 400, 20, 0.05, 0.028641787646026474, 0.07135821235397354, 1e-15);
        add(builder, method, 19436, 0, 0.05, 0, 0, 1e-15);
        // Interval requires clipping to [0, 1]
        add(builder, method, 100, 1, 0.05, 0, 0.02950139541798788, 1e-15);
        add(builder, method, 100, 99, 0.05, 0.9704986045820121, 1, 1e-15);
        method = BinomialConfidenceInterval.WILSON_SCORE;
        add(builder, method, 10, 0, 0.05, 0.0, 0.27753279986288926, 1e-15);
        add(builder, method, 10, 10, 0.05, 0.7224672001371106, 1.0, 1e-15);
        add(builder, method, 10, 3, 0.05, 0.10779126740630104, 0.6032218525388546, 1e-15);
        add(builder, method, 400, 20, 0.05, 0.03259742983714725, 0.07596363506371961, 1e-15);
        // Note: Java implementation sets the exact limits when x=0 or n to 0 or 1 respectively
        add(builder, method, 19436, 0, 0.05, /*1.3552527156068805e-20*/ 0, 0.00019760751798472573, 1e-15);
        method = BinomialConfidenceInterval.JEFFREYS;
        // Note: Java implementation sets limits when x=0 or n to 0 or 1 respectively
        add(builder, method, 10, 0, 0.05, /*4.7890433157581984e-05*/ 0, 0.21719626750921053, 1e-14);
        add(builder, method, 10, 10, 0.05, 0.7828037324907895, /*0.9999521095668424*/ 1, 1e-15);
        add(builder, method, 10, 3, 0.05, 0.09269459393815319, 0.6058183181486713, 1e-15);
        add(builder, method, 400, 20, 0.05, 0.031795039152749435, 0.07467797318472456, 1e-15);
        add(builder, method, 19436, 0, 0.05, /*2.5263852458384886e-08*/ 0, 0.00012923175911984633, 1e-13);
        method = BinomialConfidenceInterval.CLOPPER_PEARSON;
        add(builder, method, 10, 0, 0.05, 0, 0.3084971078187608, 1e-15);
        add(builder, method, 10, 10, 0.05, 0.6915028921812392, 1, 1e-15);
        add(builder, method, 10, 3, 0.05, 0.06673951117773447, 0.6524528500599972, 1e-15);
        add(builder, method, 400, 20, 0.05, 0.030805241143265938, 0.07616697275514255, 1e-15);
        // Upper limit when x=0 is 1 - (alpha/2)^(1/n). This is close to zero for large n.
        // Computed using mpmath:
        // from mpmath import mp, mpf, log, expm1
        // mp.prec = 200
        // -expm1(log(mpf(alpha) / 2) / n)
        add(builder, method, 19436, 0, 0.05, 0.0, 0.00018977821612267196, 1e-15);
        add(builder, method, 1000000, 0, 0.05, 0.0, 3.688872650206489e-6, 1e-15);
        add(builder, method, 1000000, 0, 1e-10, 0.0, 2.3718716817288722e-5, 1e-15);
        add(builder, method, Integer.MAX_VALUE, 0, 0.05, 0.0, 1.7177683546503003e-9, 1e-15);
        add(builder, method, Integer.MAX_VALUE, 0, 0.99, 0.0, 3.2745186082356e-10, 1e-15);
        method = BinomialConfidenceInterval.AGRESTI_COULL;
        add(builder, method, 10, 0, 0.05, 0.0, 0.3208873057505458, 1e-15);
        add(builder, method, 10, 10, 0.05, 0.6791126942494543, 1.0, 1e-15);
        add(builder, method, 10, 3, 0.05, 0.10333841792242526, 0.6076747020227304, 1e-15);
        add(builder, method, 400, 20, 0.05, 0.03218289448554276, 0.0763781704153241, 1e-15);
        add(builder, method, 19436, 0, 0.05, 0.0, 0.00023852647189663768, 1e-15);
        return builder.build();
    }

    /**
     * Test the limit is exact when all the trials are failures (x=0) or successes (x=n), and
     * that the interval is within [0, 1].
     */
    @ParameterizedTest
    @EnumSource
    void testIntervalLimits(BinomialConfidenceInterval method) {
        for (final double alpha : new double[] {1e-300, 1e-10, 0.01, 0.05, 0.5, 0.99, Math.nextDown(1.0)}) {
            for (final int n : new int[] {1, 2, 3, 10, 38, 77, 1000, 19436, Integer.MAX_VALUE}) {
                for (final int x : new int[] {0, 1, n - 1, n}) {
                    final Interval i = method.fromErrorRate(n, x, alpha);
                    final double lower = i.getLowerBound();
                    final double upper = i.getUpperBound();
                    final Supplier<String> msg = () -> String.format("n=%d, x=%d, alpha=%s: [%s, %s]",
                        n, x, alpha, lower, upper);
                    Assertions.assertTrue(0 <= lower && lower <= 1, msg);
                    Assertions.assertTrue(0 <= upper && upper <= 1, msg);
                    if (x == 0) {
                        Assertions.assertEquals(0.0, lower, msg);
                    }
                    if (x == n) {
                        Assertions.assertEquals(1.0, upper, msg);
                    }
                }
            }
        }
    }

    private static void add(Builder<Arguments> builder, BinomialConfidenceInterval method,
            int n, int x, double alpha,
            double lower, double upper, double relativeError) {
        builder.accept(Arguments.of(method, n, x, alpha, lower, upper, relativeError));
    }
}
