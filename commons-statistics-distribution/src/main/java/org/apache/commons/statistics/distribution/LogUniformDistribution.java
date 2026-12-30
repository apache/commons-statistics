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

import org.apache.commons.rng.UniformRandomProvider;
import org.apache.commons.rng.sampling.distribution.ContinuousUniformSampler;
import org.apache.commons.rng.sampling.distribution.SharedStateContinuousSampler;

/**
 * Implementation of the log-uniform distribution. This is also known as the reciprocal distribution.
 *
 * <p>The probability density function of \( X \) is:
 *
 * <p>\[ f(x; a, b) = \frac{1}{x \ln \frac b a} \]
 *
 * <p>for \( 0 \lt a \lt b \lt \infty \) and
 * \( x \in [a, b] \).
 *
 * @see <a href="https://en.wikipedia.org/wiki/Reciprocal_distribution">Reciprocal distribution (Wikipedia)</a>
 * @since 1.1
 */
public final class LogUniformDistribution extends AbstractContinuousDistribution {
    /** Lower bound (a) of this distribution (inclusive). */
    private final double lower;
    /** Upper bound (b) of this distribution (exclusive). */
    private final double upper;
    /** log(a). */
    private final double logA;
    /** log(b). */
    private final double logB;
    /** log(b) - log(a). */
    private final double logBmLogA;
    /** log(log(b) - log(a)). */
    private final double logLogBmLogA;

    /** Create an instance.
     * @param lower Lower bound of this distribution (inclusive).
     * @param upper Upper bound of this distribution (inclusive).
     */
    private LogUniformDistribution(double lower,
                                   double upper) {
        this.lower = lower;
        this.upper = upper;
        logA = Math.log(lower);
        logB = Math.log(upper);
        logBmLogA = logRatio(upper, lower);
        logLogBmLogA = Math.log(logBmLogA);
    }

    /**
     * Creates a log-uniform distribution.
     *
     * @param lower Lower bound of this distribution (inclusive).
     * @param upper Upper bound of this distribution (inclusive).
     * @return the distribution
     * @throws IllegalArgumentException if {@code lower >= upper}; the range between the bounds
     * is not finite; or {@code lower <= 0}
     */
    public static LogUniformDistribution of(double lower,
                                            double upper) {
        if (lower >= upper) {
            throw new DistributionException(DistributionException.INVALID_RANGE_LOW_GTE_HIGH,
                                            lower, upper);
        }
        if (!Double.isFinite(upper - lower)) {
            throw new DistributionException("Range %s is not finite", upper - lower);
        }
        if (lower <= 0) {
            throw new DistributionException(DistributionException.NOT_STRICTLY_POSITIVE, lower);
        }
        return new LogUniformDistribution(lower, upper);
    }

    /** {@inheritDoc} */
    @Override
    public double density(double x) {
        if (x < lower || x > upper) {
            return 0;
        }
        return Math.exp(logDensity(x));
    }

    /** {@inheritDoc} */
    @Override
    public double logDensity(double x) {
        if (x < lower || x > upper) {
            return Double.NEGATIVE_INFINITY;
        }
        return -Math.log(x) - logLogBmLogA;
    }

    /** {@inheritDoc} */
    @Override
    public double cumulativeProbability(double x)  {
        if (x <= lower) {
            return 0;
        }
        if (x >= upper) {
            return 1;
        }
        return logRatio(x, lower) / logBmLogA;
    }

    /** {@inheritDoc} */
    @Override
    public double survivalProbability(double x) {
        if (x <= lower) {
            return 1;
        }
        if (x >= upper) {
            return 0;
        }
        return logRatio(upper, x) / logBmLogA;
    }

    /** {@inheritDoc} */
    @Override
    public double inverseCumulativeProbability(double p) {
        ArgumentUtils.checkProbability(p);
        // Avoid floating-point error at the bounds
        return clipToRange(Math.exp(logA + p * logBmLogA));
    }

    @Override
    public double inverseSurvivalProbability(double p) {
        ArgumentUtils.checkProbability(p);
        // Avoid floating-point error at the bounds
        return clipToRange(Math.exp(logB - p * logBmLogA));
    }

    /**
     * {@inheritDoc}
     *
     * <p>For lower bound \( a \) and upper bound \( b \), the mean is:
     *
     * <p>\[ \frac{b - a}{\ln \frac b a} \]
     */
    @Override
    public double getMean() {
        return (upper - lower) / logBmLogA;
    }

    /**
     * {@inheritDoc}
     *
     * <p>For lower bound \( a \) and upper bound \( b \), the variance is:
     *
     * <p>\[ \frac{b^2 - a^2}{2 \ln \frac b a} - \left( \frac{b - a}{\ln \frac b a} \right)^2 \]
     */
    @Override
    public double getVariance() {
        if (logBmLogA < 1) {
            return varianceNarrowRange();
        }
        // Compute u_2 via a stabilising rearrangement:
        // https://docs.scipy.org/doc/scipy/tutorial/stats/continuous_loguniform.html
        final double a = lower;
        final double b = upper;
        final double d = -logBmLogA;
        return (a - b) * (a * (d - 2) + b * (d + 2)) / (2 * d * d);
    }

    /**
     * Compute the variance when {@code log(b/a) < 1}. The standard formula is a
     * difference of terms that are almost equal.
     *
     * <p>Using {@code h = log(b/a) / 2} the variance is:
     * <pre>
     * ab * sinh(h)/h * (cosh(h) - sinh(h)/h)
     * </pre>
     *
     * <p>The last term is computed using the power series
     * {@code sum_{n>=1} 2n h^(2n) / (2n+1)!}.
     *
     * @return the variance
     */
    private double varianceNarrowRange() {
        final double h = 0.5 * logBmLogA;
        final double h2 = h * h;
        // Sum to h^14. The next term is relatively 1e-18 when h = 0.5.
        double s = 14.0 / 1307674368000L;
        s = s * h2 + 12.0 / 6227020800L;
        s = s * h2 + 10.0 / 39916800;
        s = s * h2 + 8.0 / 362880;
        s = s * h2 + 6.0 / 5040;
        s = s * h2 + 4.0 / 120;
        s = s * h2 + 2.0 / 6;
        // Multiply small terms first to avoid overflow of ab
        return lower * (s * h2) * (Math.sinh(h) / h) * upper;
    }

    /**
     * {@inheritDoc}
     *
     * <p>The lower bound of the support is equal to the lower bound parameter
     * of the distribution.
     */
    @Override
    public double getSupportLowerBound() {
        return lower;
    }

    /**
     * {@inheritDoc}
     *
     * <p>The upper bound of the support is equal to the upper bound parameter
     * of the distribution.
     */
    @Override
    public double getSupportUpperBound() {
        return upper;
    }

    /**
     * Compute {@code log(y / x)}. This avoids cancellation when the values are close.
     *
     * @param y Value y ({@code y >= x})
     * @param x Value x (strictly positive)
     * @return log(y / x)
     */
    private static double logRatio(double y, double x) {
        // Note: y - x is exact when y <= 2x
        return y * 0.5 <= x ? Math.log1p((y - x) / x) : Math.log(y) - Math.log(x);
    }

    /**
     * Clip the value to the range [lower, upper].
     * This is used to handle floating-point error at the support bound.
     *
     * @param x Value x
     * @return x clipped to the range
     */
    private double clipToRange(double x) {
        return clip(x, lower, upper);
    }

    /**
     * Clip the value to the range [lower, upper].
     *
     * @param x Value x
     * @param lower Lower bound (inclusive)
     * @param upper Upper bound (inclusive)
     * @return x clipped to the range
     */
    private static double clip(double x, double lower, double upper) {
        if (x <= lower) {
            return lower;
        }
        return x < upper ? x : upper;
    }

    /** {@inheritDoc} */
    @Override
    double getMedian() {
        // Overridden for the probability(double, double) method.
        // This is intentionally not a public method.
        // sqrt(ab) avoiding overflow
        return Math.exp(0.5 * (logA + logB));
    }

    /** {@inheritDoc} */
    @Override
    public ContinuousDistribution.Sampler createSampler(final UniformRandomProvider rng) {
        // Exponentiate a uniform distribution sampler of the logarithmic range.
        final SharedStateContinuousSampler s = ContinuousUniformSampler.of(rng, logA, logB);
        return () -> Math.exp(s.sample());
    }
}
