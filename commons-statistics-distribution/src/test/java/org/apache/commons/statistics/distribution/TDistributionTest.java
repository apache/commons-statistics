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
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Test cases for {@link TDistribution}.
 * Extends {@link BaseContinuousDistributionTest}. See javadoc of that class for details.
 */
class TDistributionTest extends BaseContinuousDistributionTest {
    @Override
    ContinuousDistribution makeDistribution(Object... parameters) {
        final double df = (Double) parameters[0];
        return TDistribution.of(df);
    }

    @Override
    Object[][] makeInvalidParameters() {
        return new Object[][] {
            {0.0},
            {-0.1},
            {Double.NaN}
        };
    }

    @Override
    String[] getParameterNames() {
        return new String[] {"DegreesOfFreedom"};
    }

    @Override
    protected double getRelativeTolerance() {
        return 1e-15;
    }

    //-------------------- Additional test cases -------------------------------

    @ParameterizedTest
    @MethodSource
    void testAdditionalMoments(double df, double mean, double variance) {
        final TDistribution dist = TDistribution.of(df);
        testMoments(dist, mean, variance, DoubleTolerances.equals());
    }

    static Stream<Arguments> testAdditionalMoments() {
        return Stream.of(
            Arguments.of(1.5, 0, Double.POSITIVE_INFINITY),
            Arguments.of(2.1, 0, 2.1 / (2.1 - 2.0)),
            Arguments.of(12.1, 0, 12.1 / (12.1 - 2.0))
        );
    }

    /**
     * @see <a href="https://issues.apache.orgg/bugzilla/show_bug.cgi?id=27243">
     *      Bug report that prompted this unit test.</a>
     */
    @Test
    void testCumulativeProbabilityAgainstStackOverflow() {
        final TDistribution td = TDistribution.of(5.);
        Assertions.assertDoesNotThrow(() -> {
            td.cumulativeProbability(.1);
            td.cumulativeProbability(.01);
        });
    }

    /*
     * Adding this test to benchmark against tables published by NIST
     * http://itl.nist.gov/div898/handbook/eda/section3/eda3672.htm
     * Have chosen tabulated results for degrees of freedom 2,10,30,100
     * Have chosen problevels from 0.10 to 0.001
     */
    @ParameterizedTest
    @MethodSource
    void testNistData(double t, double[] x, double[] expected) {
        // Data points are not very exact so use a low tolerance.
        final DoubleTolerance tolerance = createAbsTolerance(1e-4);
        testSurvivalProbability(TDistribution.of(t), x, expected, tolerance);
    }

    static Stream<Arguments> testNistData() {
        final double[] prob = new double[]{0.10, 0.05, 0.025, 0.01, 0.005, 0.001};
        return Stream.of(
            Arguments.of(2, new double[] {1.886, 2.920, 4.303, 6.965, 9.925, 22.327}, prob),
            Arguments.of(10, new double[]{1.372, 1.812, 2.228, 2.764, 3.169, 4.143}, prob),
            Arguments.of(30, new double[]{1.310, 1.697, 2.042, 2.457, 2.750, 3.385}, prob),
            Arguments.of(100, new double[]{1.290, 1.660, 1.984, 2.364, 2.626, 3.174}, prob)
        );
    }


    // See https://issues.apache.org/jira/browse/STATISTICS-25
    @ParameterizedTest
    @CsvSource({
        // Data from r stats TDist
        "1.00E+00, 0.025, 0.31811106676706130125, 0.50795608991202578775",
        "1.00E+01, 0.025, 0.38897465512398698984, 0.50972659510159001872",
        "1.00E+02, 0.025, 0.39782060538246560855, 0.50994760809308248284",
        "1.00E+03, 0.025, 0.39871781392704330749, 0.50997002433945715083",
        "1.00E+04, 0.025, 0.39880764764142323520, 0.50997226878155033081",
        "1.00E+05, 0.025, 0.39881663212763956983, 0.50997249325358851024",
        "1.00E+06, 0.025, 0.39881753058739516371, 0.50997251570107027252",
        "2.00E+06, 0.025, 0.39881758050188537146, 0.50997251694815404210",
        "2.98E+06, 0.025, 0.39881759691671903045, 0.50997251735826898411",
        "2.99E+06, 0.025, 0.39881759702875807516, 0.50997251736106818942",
        "3.00E+06, 0.025, 0.39881759714005016182, 0.50997251736384874299",
        "4.00E+06, 0.025, 0.39881760545913280680, 0.50997251757169603792",
        "1.00E+07, 0.025, 0.39881762043348206737, 0.50997251794582121320",
        "1.00E+08, 0.025, 0.39881762941809190126, 0.50997251817029631837",
        "1.00E+09, 0.025, 0.39881763031655281804, 0.50997251819274391771",
        "1.00E+10, 0.025, 0.39881763040639894857, 0.50997251819498856662",
        "1.00E+11, 0.025, 0.39881763041538353942, 0.50997251819521305372",
        "1.00E+12, 0.025, 0.39881763041628198740, 0.50997251819523548022",
        "1.00E+13, 0.025, 0.39881763041637185996, 0.50997251819523781169",
        "1.00E+14, 0.025, 0.39881763041638085276, 0.50997251819523803373",
        "1.00E+15, 0.025, 0.39881763041638174094, 0.50997251819523803373",
        "1.00E+16, 0.025, 0.39881763041638179645, 0.50997251819523803373",
        "1.00E+17, 0.025, 0.39881763041638179645, 0.50997251819523803373",
        "1.00E+18, 0.025, 0.39881763041638179645, 0.50997251819523803373",
    })
    void testStatistics25(double df, double x, double pdf, double cdf) {
        final TDistribution dist = TDistribution.of(df);

        final double density = dist.density(x);
        Assertions.assertEquals(pdf, density, 4 * Math.ulp(pdf),
            () -> "pdf error: " + (Double.doubleToLongBits(pdf) - Double.doubleToRawLongBits(density)));

        final double p = dist.cumulativeProbability(x);
        Assertions.assertEquals(cdf, p, 6 * Math.ulp(cdf),
            () -> "cdf error: " + (Double.doubleToLongBits(cdf) - Double.doubleToRawLongBits(p)));
    }

    /**
     * Test the inverse probability edge case for p=0.5.
     * The inverse can use symmetry {@code isf(p) = -icdf(p)}. When p=0.5 the inverse
     * will generate -0.0 for the negation. This test ensures both return the more logical 0.0.
     */
    @ParameterizedTest
    @ValueSource(doubles = {1, 42, 1e25})
    void testInverseSymmetryEdgeCase(double df) {
        final TDistribution dist = TDistribution.of(df);
        final double p = 0.5;
        final double t = 0.0;
        Assertions.assertEquals(t, dist.inverseCumulativeProbability(p));
        Assertions.assertEquals(t, dist.inverseSurvivalProbability(p));
    }

    /**
     * Test large values where x^2 overflows. The tails of the distribution with a small
     * degrees of freedom are still computable. The expected values are computed using mpmath.
     */
    @ParameterizedTest
    @CsvSource({
        "0.01, 1e155, 1.3676577617436492e-159, -365.797930172315681, 0.0136765776174364918",
        "0.01, 1e300, 4.85263285755869955e-306, -703.011517041293671, 4.8526328575586997e-4",
        "0.5, 1e150, 1.60350487707111455e-226, -519.912039234991747, 3.20700975414222903e-76",
        "0.5, 1e151, 5.07072765073302857e-228, -523.365916874482816, 1.01414553014660573e-76",
        "0.5, 1e155, 5.07072765073302865e-234, -537.18142743244709, 1.01414553014660574e-78",
        "0.5, 1e200, 1.60350487707111457e-301, -692.605921209545174, 3.20700975414222905e-101",
        "1, 1e151, 3.18309886183790661e-303, -696.525427970051197, 3.18309886183790666e-152",
        "1.5, 1e120, 5.65627864802436981e-301, -691.34534679791039, 3.77085243201624646e-181",
        "1.5, 1e155, 1.7886723608334867e-388, -892.821542434889388, 1.19244824055565781e-233",
    })
    void testLargeX(double df, double x, double pdf, double logpdf, double cdf) {
        final TDistribution dist = TDistribution.of(df);
        for (final double t : new double[] {-x, x}) {
            Assertions.assertEquals(pdf, dist.density(t), pdf * 1e-13, "pdf");
            Assertions.assertEquals(logpdf, dist.logDensity(t), Math.abs(logpdf) * 1e-15, "logpdf");
        }
        Assertions.assertEquals(cdf, dist.cumulativeProbability(-x), cdf * 1e-13, "cdf");
        Assertions.assertEquals(cdf, dist.survivalProbability(x), cdf * 1e-13, "sf");
        Assertions.assertEquals(-x, dist.inverseCumulativeProbability(cdf), x * 1e-11, "icdf");
        Assertions.assertEquals(x, dist.inverseSurvivalProbability(cdf), x * 1e-11, "isf");
    }

    @ParameterizedTest
    @ValueSource(doubles = {0.01, 1, 42})
    void testInfiniteX(double df) {
        final TDistribution dist = TDistribution.of(df);
        for (final double x : new double[] {Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY}) {
            Assertions.assertEquals(0, dist.density(x));
            Assertions.assertEquals(Double.NEGATIVE_INFINITY, dist.logDensity(x));
            Assertions.assertEquals(x > 0 ? 1 : 0, dist.cumulativeProbability(x));
            Assertions.assertEquals(x > 0 ? 0 : 1, dist.survivalProbability(x));
        }
    }
}
