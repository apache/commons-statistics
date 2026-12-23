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

import org.apache.commons.numbers.combinatorics.BinomialCoefficient;
import org.apache.commons.statistics.distribution.HypergeometricDistribution;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Test cases for {@link Hypergeom}.
 *
 * <p>This verifies the cache of the hypergeometric distribution is used to compute the same
 * probability values as the underlying {@link HypergeometricDistribution}. For a small population
 * size the values are verified against the exact values.
 */
class HypergeomTest {

    @ParameterizedTest
    @CsvSource({
        // Small distributions do not use the underlying distribution to compute the values
        "10, 5, 5, 1e-15, 1e-15",
        "10, 3, 5, 1e-15, 1e-15",
        "12, 5, 3, 1e-15, 1e-15",
        "57, 28, 28, 0, 2e-15",
        "70, 20, 30, 0, 2e-15",
    })
    void testDistribution(int n, int k, int m, double eps, double epsSum) {
        final HypergeometricDistribution d1 = HypergeometricDistribution.of(n, k, m);
        final Hypergeom d2 = new Hypergeom(n, k, m);
        final int lo = d1.getSupportLowerBound();
        final int hi = d2.getSupportUpperBound();
        Assertions.assertEquals(lo, d2.getSupportLowerBound(), "lower bound");
        Assertions.assertEquals(hi, d2.getSupportUpperBound(), "upper bound");
        // Out of bounds will throw
        Assertions.assertThrows(IndexOutOfBoundsException.class, () -> d2.pmf(-1), "pmf(-1)");
        Assertions.assertThrows(IndexOutOfBoundsException.class, () -> d2.pmf(hi + 1), "pmf(hi + 1)");
        // Out of bounds for the cumulative functions is supported
        Assertions.assertEquals(d1.cumulativeProbability(lo - 1), d2.cdf(lo - 1), "cdf(lo - 1)");
        Assertions.assertEquals(d1.cumulativeProbability(hi + 1), d2.cdf(hi + 1), "cdf(hi + 1)");
        Assertions.assertEquals(d1.survivalProbability(lo - 1), d2.sf(lo - 1), "sf(lo - 1)");
        Assertions.assertEquals(d1.survivalProbability(hi + 1), d2.sf(hi + 1), "sf(hi + 1)");
        // The cumulative probabilities are direct sums of the PMF from each end of the support.
        // This differs from the summation in the distribution which uses the complement
        // for part of the support.
        double cdf = 0;
        for (int x = lo; x <= hi; x++) {
            TestUtils.assertRelativelyEquals(d1.probability(x), d2.pmf(x), eps, "pmf");
            cdf += d1.probability(x);
            if (x < hi) {
                TestUtils.assertRelativelyEquals(cdf, d2.cdf(x), eps, "cdf");
            }
            TestUtils.assertRelativelyEquals(d1.cumulativeProbability(x), d2.cdf(x), epsSum, "cdf vs distribution");
            TestUtils.assertRelativelyEquals(d1.survivalProbability(x), d2.sf(x), epsSum, "sf vs distribution");
        }
        double sf = 0;
        for (int x = hi; x >= lo; x--) {
            TestUtils.assertRelativelyEquals(sf, d2.sf(x), eps, "sf");
            sf += d1.probability(x);
        }
        // Test the mode is the highest pmf
        double p = d2.pmf(lo);
        for (int x = lo + 1;; x++) {
            final double p2 = d2.pmf(x);
            if (p2 > p) {
                p = p2;
            } else {
                Assertions.assertEquals(d2.getLowerMode(), x - 1, "lower mode");
                break;
            }
        }
        p = d2.pmf(hi);
        for (int x = hi - 1;; x--) {
            final double p2 = d2.pmf(x);
            if (p2 > p) {
                p = p2;
            } else {
                Assertions.assertEquals(d2.getUpperMode(), x + 1, "upper mode");
                break;
            }
        }
    }

    /**
     * Test the values are the closest double to the exact value when the population size is small.
     */
    @ParameterizedTest
    @CsvSource({
        "1, 0, 1",
        "10, 5, 5",
        "17, 6, 7",
        "31, 11, 14",
        "56, 20, 41",
        "56, 28, 28",
    })
    void testExact(int n, int k, int m) {
        final Hypergeom d = new Hypergeom(n, k, m);
        final int lo = d.getSupportLowerBound();
        final int hi = d.getSupportUpperBound();
        // All sums are less than 2^53 and the conversion to double is exact
        final double denominator = BinomialCoefficient.value(n, m);
        long cdf = 0;
        long sf = BinomialCoefficient.value(n, m);
        for (int x = lo; x <= hi; x++) {
            final long v = BinomialCoefficient.value(k, x) * BinomialCoefficient.value(n - k, m - x);
            cdf += v;
            sf -= v;
            Assertions.assertEquals(v / denominator, d.pmf(x), "pmf");
            Assertions.assertEquals(cdf / denominator, d.cdf(x), "cdf");
            Assertions.assertEquals(sf / denominator, d.sf(x), "sf");
            // Lower tail and the upper tail excluding the next value
            if (x + 1 < hi) {
                final long next = BinomialCoefficient.value(k, x + 1) * BinomialCoefficient.value(n - k, m - x - 1);
                Assertions.assertEquals((cdf + sf - next) / denominator, d.tails(x, x + 1), "tails");
            }
        }
        Assertions.assertEquals(0, sf, "sum of the numerators");
    }
}
