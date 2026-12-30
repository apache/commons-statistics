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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Test cases for {@link FoldedNormalDistribution}.
 * Extends {@link BaseContinuousDistributionTest}. See javadoc of that class for details.
 */
class FoldedNormalDistributionTest extends BaseContinuousDistributionTest {
    @Override
    ContinuousDistribution makeDistribution(Object... parameters) {
        final double mu = (Double) parameters[0];
        final double sigma = (Double) parameters[1];
        return FoldedNormalDistribution.of(mu, sigma);
    }

    @Override
    Object[][] makeInvalidParameters() {
        return new Object[][] {
            {0.0, 0.0},
            {0.0, -0.1},
            {Double.NaN, 1.0},
            {0.0, Double.NaN}
        };
    }

    @Override
    String[] getParameterNames() {
        return new String[] {"Mu", "Sigma"};
    }

    @Override
    protected double getRelativeTolerance() {
        return 5e-15;
    }

    //-------------------- Additional test cases -------------------------------

    /**
     * Test the mean. This is performed using the folding together of two truncated
     * normal distributions, with the truncation at the origin.
     *
     * <p>This test cross-validates the mean computation.
     */
    @ParameterizedTest
    @MethodSource
    void testMean(double mu, double sigma) {
        // Expected mean is the weighted means of each truncated distribution.
        // The mean of the distribution below the origin must be negated.
        final TruncatedNormalDistribution t1 = TruncatedNormalDistribution.of(mu, sigma, Double.NEGATIVE_INFINITY, 0);
        final TruncatedNormalDistribution t2 = TruncatedNormalDistribution.of(mu, sigma, 0, Double.POSITIVE_INFINITY);
        final NormalDistribution n = NormalDistribution.of(mu, sigma);
        final double p1 = n.cumulativeProbability(0);
        final double p2 = 1 - p1;
        final double expected = p2 * t2.getMean() - p1 * t1.getMean();
        TestUtils.assertEquals(expected, FoldedNormalDistribution.of(mu, sigma).getMean(),
            DoubleTolerances.relative(1e-14));
    }

    static Stream<Arguments> testMean() {
        final Stream.Builder<Arguments> builder = Stream.builder();
        for (final double mu : new double[] {-3, -2, -1, 0, 1, 2, 3}) {
            for (final double sigma : new double[] {0.75, 1, 1.5}) {
                builder.add(Arguments.of(mu, sigma));
            }
        }
        return builder.build();
    }

    @Test
    void testCumulativeProbabilityExtremes() {
        // Use a small shape parameter so that we can exceed 40 * shape
        testCumulativeProbability(FoldedNormalDistribution.of(1, 0.0001),
                                  new double[] {0, 10},
                                  new double[] {0, 1.0},
                                  DoubleTolerances.equals());
    }

    @Test
    void testSurvivalProbabilityExtremes() {
        // Use a small shape parameter so that we can exceed 40 * shape
        testSurvivalProbability(FoldedNormalDistribution.of(1, 0.0001),
                                new double[] {0, 10},
                                new double[] {1.0, 0.0},
                                DoubleTolerances.equals());
    }

    /**
     * Test the CDF when x is many standard deviations below the absolute mean.
     */
    @ParameterizedTest
    @CsvSource({
        // Computed using Python mpmath (500 digits):
        // (erf((x - mu) / (s * sqrt(2))) + erf((x + mu) / (s * sqrt(2)))) / 2
        "10, 1, 5, 2.8665157187919391167e-7",
        "10, 1, 2, 6.2209605742717841058e-16",
        "10, 1, 1, 1.1285884040431810732e-19",
        "-10, 1, 2, 6.2209605742717841058e-16",
        "50, 4, 15, 1.0667637375474858003e-18",
        "12.5, 0.5, 3, 8.5272239526309765105e-81",
        "3, 0.25, 1, 6.2209605742717841235e-16",
        "1, 2, 0.5, 0.17466632194020807643",
    })
    void testCumulativeProbabilityLowerTail(double mu, double sigma, double x, double expected) {
        final FoldedNormalDistribution dist = FoldedNormalDistribution.of(mu, sigma);
        TestUtils.assertEquals(expected, dist.cumulativeProbability(x), DoubleTolerances.relative(5e-13));
        // The inverse is found using the CDF
        TestUtils.assertEquals(x, dist.inverseCumulativeProbability(expected), DoubleTolerances.relative(1e-8));
    }

    /**
     * Test the variance. This approaches sigma^2 when {@code |mu| >> sigma}.
     */
    @ParameterizedTest
    @CsvSource({
        // Computed using Python mpmath (500 digits):
        // mean = s * sqrt(2/pi) * exp(-mu^2 / (2 s^2)) + mu * erf(mu / (s * sqrt(2)))
        // mu^2 + s^2 - mean^2
        "1e-3, 1, 0.36338059101254018607",
        "0.5, 2, 1.5427286278936285962",
        "1, 1, 0.63897224709226432379",
        "-1, 1, 0.63897224709226432379",
        "3, 1, 0.995413564027739164",
        "8, 1, 0.99999999999999758392",
        "100, 0.01, 1.0e-4",
        "1e4, 0.01, 1.0e-4",
        "-1e4, 0.01, 1.0e-4",
        "1e9, 1, 1.0",
        "1e200, 3, 9.0",
    })
    void testVariance(double mu, double sigma, double expected) {
        TestUtils.assertEquals(expected, FoldedNormalDistribution.of(mu, sigma).getVariance(),
            DoubleTolerances.relative(5e-13));
    }
}
