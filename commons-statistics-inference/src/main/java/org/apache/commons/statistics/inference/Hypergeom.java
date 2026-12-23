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

import org.apache.commons.numbers.combinatorics.BinomialCoefficientDouble;
import org.apache.commons.statistics.distribution.HypergeometricDistribution;

/**
 * Provide a wrapper around the {@link HypergeometricDistribution} that caches
 * all probability mass values.
 *
 * <p>It allows fast computation of the CDF and SF for the entire supported domain.
 * The CDF and SF are each summed from the corresponding end of the support. This
 * ensures a reflected distribution computes the same values for reflected arguments.
 *
 * <p>When the population size is small the probabilities are computed as a ratio of two exact
 * integers. This has a single rounding, thus probabilities (or sums of probabilities) that are
 * mathematically equal are computed as exactly equal. For a larger population size
 * this is only ensured for values that are equal by symmetry.
 *
 * @since 1.1
 */
class Hypergeom {
    /** The maximum population size N where the probabilities are computed using exact integers.
     * This is the largest N where all binomial coefficients are below 2^53:
     * {@code binom(56, 28) = 7.65e15; binom(57, 28) = 1.50e16; 2^53 = 9.01e15}. */
    static final int MAX_EXACT = 56;

    /** The lower bound of the support (inclusive). */
    private final int lowerBound;
    /** The upper bound of the support (inclusive). */
    private final int upperBound;
    /** Denominator of all the cached values. This is {@code binom(N, n)} when the cached values
     * are exact integers; otherwise 1. */
    private final double denominator;
    /** Cached probability values. This holds values from x=0 even though the supported
     * lower bound may be above x=0. This allows x to be used as an index without offsetting
     * using the lower bound. */
    private final double[] prob;
    /** Cached cumulative probability values: {@code P(X <= x)}. Values are summed
     * from the lower bound. Indexed as {@link #prob}. */
    private final double[] cdfValues;
    /** Cached survival probability values: {@code P(X > x)}. Values are summed
     * from the upper bound. Indexed as {@link #prob}. */
    private final double[] sfValues;
    /** Lower mode. */
    private final int m1;
    /** Upper mode. */
    private final int m2;

    /** Create an instance.
     * @param populationSize Population size.
     * @param numberOfSuccesses Number of successes in the population.
     * @param sampleSize Sample size.
     */
    Hypergeom(int populationSize,
              int numberOfSuccesses,
              int sampleSize) {
        final HypergeometricDistribution dist =
            HypergeometricDistribution.of(populationSize, numberOfSuccesses, sampleSize);

        // Cache all values required to compute the cumulative probability functions

        // Bounds
        lowerBound = dist.getSupportLowerBound();
        upperBound = dist.getSupportUpperBound();

        // PMF values
        prob = new double[upperBound + 1];
        if (populationSize <= MAX_EXACT) {
            // pmf(x) = binom(K, x) * binom(N-K, n-x) / binom(N, n)
            // Cache the numerators. The sum of all numerators is binom(N, n) < 2^53
            // so each numerator and each cumulative sum is an exact integer.
            denominator = BinomialCoefficientDouble.value(populationSize, sampleSize);
            final int numberOfFailures = populationSize - numberOfSuccesses;
            for (int x = lowerBound; x <= upperBound; x++) {
                prob[x] = BinomialCoefficientDouble.value(numberOfSuccesses, x) *
                          BinomialCoefficientDouble.value(numberOfFailures, sampleSize - x);
            }
        } else {
            denominator = 1;
            for (int x = lowerBound; x <= upperBound; x++) {
                prob[x] = dist.probability(x);
            }
        }

        // Cumulative probability values.
        // Each tail is summed directly from the end of the support. The complement
        // (1 - sum of the other tail) is not used. A tail sum is the same as the
        // corresponding tail sum of a reflected distribution (e.g. the CDF at x
        // and the SF at n - x - 1 when K -> N - K) as the summation order of the
        // (equal) probability values is the same.
        cdfValues = new double[upperBound + 1];
        sfValues = new double[upperBound + 1];
        double sum = 0;
        for (int x = lowerBound; x <= upperBound; x++) {
            sum += prob[x];
            cdfValues[x] = sum;
        }
        sum = 0;
        for (int x = upperBound; x >= lowerBound; x--) {
            sfValues[x] = sum;
            sum += prob[x];
        }

        // Compute the mode (lower != upper in the case where the distribution is bimodal).
        // This value is used by the UnconditionedExactTest and is cached here for convenience.
        m2 = getUpperMode(populationSize, numberOfSuccesses, sampleSize);
        m1 = isBimodal(populationSize, numberOfSuccesses, sampleSize) ? m2 - 1 : m2;
    }

    /**
     * Gets the upper mode of the hypergeometric distribution: {@code floor(v)} with
     * {@code v = (K + 1) * (n + 1) / (N + 2)}. This uses exact integer arithmetic.
     *
     * @param populationSize Population size (N).
     * @param numberOfSuccesses Number of successes in the population (K).
     * @param sampleSize Sample size (n).
     * @return the upper mode
     */
    static int getUpperMode(int populationSize, int numberOfSuccesses, int sampleSize) {
        return (int) ((((long) numberOfSuccesses + 1) * ((long) sampleSize + 1)) / ((long) populationSize + 2));
    }

    /**
     * Test if the hypergeometric distribution is bimodal: {@code v = (K + 1) * (n + 1) / (N + 2)}
     * is an integer. The modes are {@code v - 1} and {@code v}. This uses exact integer
     * arithmetic and matches the detection in {@link HypergeometricDistribution}.
     *
     * @param populationSize Population size (N).
     * @param numberOfSuccesses Number of successes in the population (K).
     * @param sampleSize Sample size (n).
     * @return true if bimodal
     */
    static boolean isBimodal(int populationSize, int numberOfSuccesses, int sampleSize) {
        return (((long) numberOfSuccesses + 1) * ((long) sampleSize + 1)) % ((long) populationSize + 2) == 0;
    }

    /**
     * Get the lower bound of the support.
     *
     * @return lower bound
     */
    int getSupportLowerBound() {
        return lowerBound;
    }

    /**
     * Get the upper bound of the support.
     *
     * @return upper bound
     */
    int getSupportUpperBound() {
        return upperBound;
    }

    /**
     * Get the lower mode of the distribution.
     *
     * @return lower mode
     */
    int getLowerMode() {
        return m1;
    }

    /**
     * Get the upper mode of the distribution.
     *
     * @return upper mode
     */
    int getUpperMode() {
        return m2;
    }

    /**
     * Compute the probability mass function (PMF) at the specified value.
     *
     * @param x Value.
     * @return P(X = x)
     * @throws IndexOutOfBoundsException if the value {@code x} is not in the supported domain.
     */
    double pmf(int x) {
        return prob[x] / denominator;
    }

    /**
     * Compute the cumulative distribution function (CDF) at the specified value.
     *
     * @param x Value.
     * @return {@code P(X <= x)}
     */
    double cdf(int x) {
        if (x < lowerBound) {
            return 0.0;
        } else if (x >= upperBound) {
            return 1.0;
        }
        return cdfValues[x] / denominator;
    }

    /**
     * Compute the survival function (SF) at the specified value. This is the complementary
     * cumulative distribution function.
     *
     * @param x Value.
     * @return {@code P(X > x)}
     */
    double sf(int x) {
        if (x < lowerBound) {
            return 1.0;
        } else if (x >= upperBound) {
            return 0.0;
        }
        return sfValues[x] / denominator;
    }

    /**
     * Compute the sum of the lower and upper tails of the distribution. The tails must not overlap.
     *
     * <p>This is not the same as {@code cdf(x) + sf(y)} which rounds each tail before the sum.
     *
     * @param x Upper limit of the lower tail (inclusive).
     * @param y Lower limit of the upper tail (exclusive).
     * @return {@code P(X <= x) + P(X > y)}
     */
    double tails(int x, int y) {
        final double lower = x < lowerBound ? 0 : cdfValues[x];
        final double upper = y >= upperBound ? 0 : sfValues[y];
        return (lower + upper) / denominator;
    }
}
