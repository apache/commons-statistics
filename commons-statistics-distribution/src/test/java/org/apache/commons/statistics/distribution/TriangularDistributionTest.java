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
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Test cases for {@link TriangularDistribution}.
 * Extends {@link BaseContinuousDistributionTest}. See javadoc of that class for details.
 */
class TriangularDistributionTest extends BaseContinuousDistributionTest {
    @Override
    ContinuousDistribution makeDistribution(Object... parameters) {
        final double lower = (Double) parameters[0];
        final double mode = (Double) parameters[1];
        final double upper = (Double) parameters[2];
        return TriangularDistribution.of(lower, mode, upper);
    }


    @Override
    Object[][] makeInvalidParameters() {
        return new Object[][] {
            {0.0, 0.0, 0.0},
            // 1.0, 2.0, 3 is OK - move points to incorrect locations
            {4.0, 2.0, 3.0},
            {3.0, 2.0, 3.0},
            {2.5, 2.0, 3.0},
            {1.0, 0.0, 3.0},
            {1.0, 4.0, 3.0},
            {1.0, 2.0, -1.0},
            {1.0, 2.0, 1.5},
            {Double.NaN, 2.0, 3.0},
            {1.0, Double.NaN, 3.0},
            {1.0, 2.0, Double.NaN},
        };
    }

    @Override
    String[] getParameterNames() {
        return new String[] {"SupportLowerBound", "Mode", "SupportUpperBound"};
    }

    @Override
    protected double getRelativeTolerance() {
        // Tolerance is 4.440892098500626E-15.
        return 20 * RELATIVE_EPS;
    }

    //-------------------- Additional test cases -------------------------------

    @ParameterizedTest
    @MethodSource
    void testAdditionalMoments(double a, double b, double c, double mean, double variance) {
        final TriangularDistribution dist = TriangularDistribution.of(a, b, c);
        testMoments(dist, mean, variance, DoubleTolerances.equals());
    }

    static Stream<Arguments> testAdditionalMoments() {
        return Stream.of(
            Arguments.of(0, 0.5, 1.0, 0.5, 1 / 24.0),
            Arguments.of(0, 1, 1, 2 / 3.0, 1 / 18.0),
            Arguments.of(-3, 2, 12, 3 + (2 / 3.0), 175 / 18.0),
            // Narrow range far from zero.
            // The variance is the same as when the lower limit is zero.
            Arguments.of(0, 0.25, 1, 1.25 / 3, 0.8125 / 18),
            Arguments.of(1e8, 1e8 + 0.25, 1e8 + 1, (3e8 + 1.25) / 3, 0.8125 / 18),
            Arguments.of(-1e8, -1e8 + 0.25, -1e8 + 1, (-3e8 + 1.25) / 3, 0.8125 / 18),
            Arguments.of(1e12, 1e12, 1e12 + 1, (3e12 + 1) / 3, 1 / 18.0),
            Arguments.of(1e12, 1e12 + 1, 1e12 + 1, (3e12 + 2) / 3, 1 / 18.0)
        );
    }

    @ParameterizedTest
    @CsvSource({
        "1, 2, 3",
        "0.12, 3.45, 12.56",
    })
    void testAdditionalParameterAccessors(double lower, double mode, double upper) {
        final TriangularDistribution dist = TriangularDistribution.of(lower, mode, upper);
        Assertions.assertEquals(lower, dist.getSupportLowerBound());
        Assertions.assertEquals(mode, dist.getMode());
        Assertions.assertEquals(upper, dist.getSupportUpperBound());
    }

    /**
     * Test small probabilities when the mode is at, or close to, a limit of the support.
     * The survival function is tested by reflection.
     */
    @ParameterizedTest
    @CsvSource({
        // Computed using Python mpmath (60 digits):
        // 1 - (b - x)^2 / ((b - a) * (b - c))
        "0, 0, 1, 1e-17, 2.0000000000000001331e-17",
        "0, 0, 1, 1e-10, 1.9999999999000000729e-10",
        "0, 0, 1, 0.001, 0.0019990000000000000416",
        "0, 0, 1, 0.25, 0.4375",
        "0, 0, 1, 0.75, 0.9375",
        "0, 0, 20, 1e-09, 9.9999999997500006228e-11",
        "0, 1e-12, 1, 1e-11, 1.899999999991899881e-11",
        "-2, -1.5, 2, 1.0, 0.92857142857142857143",
    })
    void testProbabilityModeAtLimit(double a, double c, double b, double x, double p) {
        final DoubleTolerance tol = DoubleTolerances.relative(1e-15);
        final TriangularDistribution dist = TriangularDistribution.of(a, c, b);
        TestUtils.assertEquals(p, dist.cumulativeProbability(x), tol);
        TestUtils.assertEquals(x, dist.inverseCumulativeProbability(p), tol);
        final TriangularDistribution reflected = TriangularDistribution.of(-b, -c, -a);
        TestUtils.assertEquals(p, reflected.survivalProbability(-x), tol);
        TestUtils.assertEquals(-x, reflected.inverseSurvivalProbability(p), tol);
    }
}
