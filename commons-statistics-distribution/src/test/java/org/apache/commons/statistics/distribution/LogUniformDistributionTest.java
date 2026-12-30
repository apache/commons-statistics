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
 * Test cases for {@link LogUniformDistribution}.
 * Extends {@link BaseContinuousDistributionTest}. See javadoc of that class for details.
 */
class LogUniformDistributionTest extends BaseContinuousDistributionTest {
    @Override
    ContinuousDistribution makeDistribution(Object... parameters) {
        final double a = (Double) parameters[0];
        final double b = (Double) parameters[1];
        return LogUniformDistribution.of(a, b);
    }

    @Override
    Object[][] makeInvalidParameters() {
        return new Object[][] {
            // lower >= upper
            {0.0, 0.0},
            {1.0, 0.5},
            // Range not finite
            {Double.NaN, 1.0},
            {0.5, Double.NaN},
            // lower <= 0
            {-1.0, 1.0},
            {0.0, 1.0},
        };
    }

    @Override
    String[] getParameterNames() {
        return new String[] {"SupportLowerBound", "SupportUpperBound"};
    }

    @Override
    protected double getRelativeTolerance() {
        return 5e-15;
    }

    //-------------------- Additional test cases -------------------------------

    /**
     * Test the moments using the canonical formulas (from the javadoc).
     */
    @ParameterizedTest
    @MethodSource
    void testAdditionalMoments(double a, double b) {
        final double diff = b - a;
        final double denom = Math.log(b / a);
        final double mean = diff / denom;
        // Note: b^2 - a^2 = (b-a)*(b+a)
        final double variance = mean * (b + a) / 2 - mean * mean;
        TestUtils.assertEquals(mean, LogUniformDistribution.of(a, b).getMean(),
            DoubleTolerances.relative(1e-14), "Mean");
        TestUtils.assertEquals(variance, LogUniformDistribution.of(a, b).getVariance(),
            DoubleTolerances.relative(1e-10), "Variance");
    }

    static Stream<Arguments> testAdditionalMoments() {
        final Stream.Builder<Arguments> builder = Stream.builder();
        for (final double a : new double[] {1, 10, 100}) {
            for (final double x : new double[] {10, 20, 40}) {
                builder.add(Arguments.of(a, a + x));
            }
        }
        return builder.build();
    }

    /**
     * Test the survival function for extreme values is computed using high precision,
     * i.e. is not the default of 1 - CDF.
     */
    @ParameterizedTest
    @CsvSource({
        "1e-100, 1e100",
        "1e-10, 1e10",
    })
    void testExtremeSurvivalFunction(double a, double b) {
        final LogUniformDistribution d = LogUniformDistribution.of(a, b);
        // Find a small non-zero survival probability
        final double u = Math.ulp(b);
        int i = 1;
        double p;
        do {
            p = d.survivalProbability(b - i * u);
            i *= 2;
        } while (p == 0);
        Assertions.assertTrue(p < 0x1.0p-53, "sf is not small enough for high precision");
        Assertions.assertNotEquals(1 - d.cumulativeProbability(b - i * u), p, "sf is not high precision: sf == 1 - cdf");
    }

    /**
     * Test the distribution when the range is small compared to the bounds.
     * The probability functions are evaluated at the midpoint of the range.
     */
    @ParameterizedTest
    @CsvSource({
        // Computed using Python mpmath (500 digits) with the exact value of the double bounds
        // a, b, mean, variance, pdf, cdf, sf
        "1, 1.001, 1.0004999167083069081, 8.3333331945813738658e-8, 999.99991675004213131, 0.5001249375364348983, 0.4998750624635651017",
        "1, 1.00001, 1.0000049999916667411, 8.3333333334286313171e-12, 99999.999998511554598, 0.50000124999375004465, 0.49999875000624995535",
        "1000, 1000.0001, 1000.0000499999991541, 8.3333333291496563168e-10, 10000.000002510197044, 0.50000001249999937186, 0.49999998750000062814",
        "1e-10, 1.0000001e-10, 1.0000000499999991673e-10, 8.3333333214132571093e-36, 1.0000000007152036575e+17, 0.50000001249999936606, 0.49999998750000063394",
        "1e100, 1.0000001e100, 1.0000000499999991877e+100, 8.333333335055738065e+184, 9.9999999989665489658e-94, 0.50000001152866493028, 0.49999998847133506972",
        "5, 5.00000000001, 5.0000000000050000004, 8.3333347123395737012e-24, 9.9999991725963575806e+10, 0.50004440891756059599, 0.49995559108243940401",
        "1, 2, 1.4426950408889634074, 0.08267358032783731317, 0.96179669392597560491, 0.58496250072115618145, 0.41503749927884381855",
        "1, 2.7, 1.7115499274144255963, 0.23696421168436197776, 0.54421301348630376322, 0.61936525643016826873, 0.38063474356983173127",
        "1, 2.75, 1.7299312206988279341, 0.25095901046176545479, 0.52721713392726184657, 0.62139985459222941612, 0.37860014540777058388",
        "3, 30, 11.725951011387799347, 55.980264566432134817, 0.026320877691106171373, 0.74036268949424384554, 0.25963731050575615446",
    })
    void testNarrowRange(double a, double b, double mean, double variance,
                         double pdf, double cdf, double sf) {
        final LogUniformDistribution d = LogUniformDistribution.of(a, b);
        final double x = a + (b - a) / 2;
        final DoubleTolerance tol = DoubleTolerances.relative(5e-13);
        TestUtils.assertEquals(mean, d.getMean(), tol, "Mean");
        TestUtils.assertEquals(variance, d.getVariance(), tol, "Variance");
        TestUtils.assertEquals(pdf, d.density(x), tol, "PDF");
        TestUtils.assertEquals(cdf, d.cumulativeProbability(x), tol, "CDF");
        TestUtils.assertEquals(sf, d.survivalProbability(x), tol, "SF");
    }
}
