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

import java.util.stream.Stream;
import org.apache.commons.numbers.combinatorics.LogBinomialCoefficient;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Test cases for {@link PascalDistribution}.
 * Extends {@link BaseDiscreteDistributionTest}. See javadoc of that class for details.
 */
class PascalDistributionTest extends BaseDiscreteDistributionTest {
    @Override
    DiscreteDistribution makeDistribution(Object... parameters) {
        final int r = (Integer) parameters[0];
        final double p = (Double) parameters[1];
        return PascalDistribution.of(r, p);
    }


    @Override
    Object[][] makeInvalidParameters() {
        return new Object[][] {
            {0, 0.5},
            {-1, 0.5},
            {3, -0.1},
            {3, 0.0},
            {3, 1.1},
            {3, Double.NaN},
        };
    }

    @Override
    String[] getParameterNames() {
        return new String[] {"NumberOfSuccesses", "ProbabilityOfSuccess"};
    }

    @Override
    protected double getRelativeTolerance() {
        return 5e-15;
    }

    //-------------------- Additional test cases -------------------------------

    @ParameterizedTest
    @MethodSource
    void testAdditionalMoments(int r, double p, double mean, double variance) {
        final PascalDistribution dist = PascalDistribution.of(r, p);
        testMoments(dist, mean, variance, DoubleTolerances.ulps(1));
    }

    static Stream<Arguments> testAdditionalMoments() {
        return Stream.of(
            Arguments.of(10, 0.5, (10d * 0.5d) / 0.5, (10d * 0.5d) / (0.5d * 0.5d)),
            Arguments.of(25, 0.7, (25d * 0.3d) / 0.7, (25d * 0.3d) / (0.7d * 0.7d))
        );
    }

    /**
     * Test the probability when the binomial coefficient is large or the power of the
     * probability of success is small, and when the number of failures is large.
     *
     * <p>Expected values computed using Python's decimal and math.comb (60 digits):
     * <pre>
     * from decimal import *
     * from math import comb
     * getcontext().prec = 60
     * p = Decimal(p)  # p is a float
     * pmf = comb(x + r - 1, r - 1) * p**r * (1 - p)**x
     * logpmf = pmf.ln()
     * </pre>
     */
    @ParameterizedTest
    @CsvSource({
        "1, 0.001, 2500, 8.19823881078467794729e-05, -9.40900611294097011239e+00",
        "3, 0.0625, 40, 1.59035566229135151561e-02, -4.14121250779446015144e+00",
        "12, 0.01, 1100, 1.19907185369869388920e-03, -6.72620747671010832391e+00",
        "280, 0.07, 3571, 1.45229318008165022950e-03, -6.53461146830476913294e+00",
        "280, 0.07, 8716, 2.64045172960213923881e-60, -1.37184155567424340916e+02",
        "1000, 0.5, 1000, 8.91950557292716002256e-03, -4.71951476297050565023e+00",
        "1000, 0.5, 1300, 2.19634717992099828837e-11, -2.45416404152799678684e+01",
        "1500, 0.9, 170, 2.81334771119973944820e-02, -3.57079505544537356698e+00",
        "5000, 0.25, 15100, 1.49021747183218709713e-03, -6.50883321542526438463e+00",
        "100000, 0.75, 33000, 5.42730324813560436985e-04, -7.51889800078223391466e+00",
    })
    void testAdditionalProbability(int r, double p, int x, double pmf, double logpmf) {
        final PascalDistribution dist = PascalDistribution.of(r, p);
        // The relative error of the exponential function is the absolute error of the
        // logarithm. This increases with the magnitude of the logarithm.
        TestUtils.assertEquals(pmf, dist.probability(x), DoubleTolerances.relative(1e-13), "pmf");
        TestUtils.assertEquals(logpmf, dist.logProbability(x), DoubleTolerances.relative(1e-14), "log pmf");
    }

    @ParameterizedTest
    @CsvSource({
        // log((x + r - 1 choose r - 1)) + r * log(p) + x * log(1 - p)
        "2, 2.7e-309, 1",
        "10, 1e-310, 100",
        "3, 4.9e-324, 1000",
    })
    void testLogProbabilitySubnormalP(int r, double p, int x) {
        final double expected = LogBinomialCoefficient.value(x + r - 1, r - 1) + r * Math.log(p) + x * Math.log1p(-p);
        TestUtils.assertEquals(expected, PascalDistribution.of(r, p).logProbability(x),
            DoubleTolerances.relative(1e-14), "log pmf");
    }
}
