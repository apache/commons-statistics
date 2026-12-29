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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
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

    @Test
    void testProbabilityLargeParametersDoesNotOverflowOrProduceNaN() {
        // BinomialCoefficientDouble(1999, 999) overflows to Infinity; direct product previously returned Infinity
        final PascalDistribution d1 = PascalDistribution.of(1000, 0.5);
        final double p1 = d1.probability(1000);
        Assertions.assertEquals(Math.exp(d1.logProbability(1000)), p1, 1e-15);
        Assertions.assertEquals(0.00891950557294187, p1, 1e-12);

        // 0.5^2000 underflows to 0.0 while BinomialCoefficientDouble(3999, 1999) overflows to Infinity -> previously NaN
        final PascalDistribution d2 = PascalDistribution.of(2000, 0.5);
        final double p2 = d2.probability(2000);
        Assertions.assertEquals(Math.exp(d2.logProbability(2000)), p2, 1e-15);
        Assertions.assertEquals(0.006307437077907591, p2, 1e-12);

        // p == 1.0 with x > 0 remains 0.0
        final PascalDistribution d3 = PascalDistribution.of(5, 1.0);
        Assertions.assertEquals(0.0, d3.probability(1));
    }
}
