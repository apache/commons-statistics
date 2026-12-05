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

import org.apache.commons.numbers.core.DD;
import org.apache.commons.numbers.gamma.RegularizedBeta;

/**
 * Implementation of the binomial distribution.
 *
 * <p>The probability mass function of \( X \) is:
 *
 * <p>\[ f(k; n, p) = \binom{n}{k} p^k (1-p)^{n-k} \]
 *
 * <p>for \( n \in \{0, 1, 2, \dots\} \) the number of trials,
 * \( p \in [0, 1] \) the probability of success,
 * \( k \in \{0, 1, \dots, n\} \) the number of successes, and
 *
 * <p>\[ \binom{n}{k} = \frac{n!}{k! \, (n-k)!} \]
 *
 * <p>is the binomial coefficient.
 *
 * @see <a href="https://en.wikipedia.org/wiki/Binomial_distribution">Binomial distribution (Wikipedia)</a>
 * @see <a href="https://mathworld.wolfram.com/BinomialDistribution.html">Binomial distribution (MathWorld)</a>
 */
public final class BinomialDistribution extends AbstractDiscreteDistribution {
    /** 1/2. */
    private static final float HALF = 0.5f;

    /** The number of trials. */
    private final int numberOfTrials;
    /** The probability of success. */
    private final double probabilityOfSuccess;
    /** Cached value for pmf(x=0). */
    private final double pmf0;
    /** Cached value for pmf(x=n). */
    private final double pmfn;
    /** Low part of the mean number of successes n * p relative to the high part n * p. */
    private final double r1;
    /** High part of the mean number of failures n * (1 - p). */
    private final double mu2;
    /** Low part of the mean number of failures n * (1 - p) relative to the high part. */
    private final double r2;
    /** The upper mode of a bimodal distribution; otherwise -1.
     * Used to return an equal value for both modes of a bimodal distribution. */
    private final int upperMode;
    /** The mode of a bimodal distribution used to compute the value for both modes. */
    private final int evaluatedMode;

    /** Create an instance.
     * @param trials Number of trials.
     * @param p Probability of success.
     */
    private BinomialDistribution(int trials,
                                 double p) {
        probabilityOfSuccess = p;
        numberOfTrials = trials;
        // Special pmf cases where the power function is more accurate:
        //   (n choose k) == 1 for k=0, k=n
        //   pmf = p^k (1-p)^(n-k)
        // Note: This handles the edge case of n=0: pmf(k=0) = 1, else 0
        // The probability of failure is split as an exact sum q = qh + ql:
        //   q^n = qh^n (1 + ql / qh)^n
        // ql is zero for p >= 0.5; otherwise |ql / qh| <= 2^-53 and log1p(ql / qh) ~ ql / qh.
        final double qh = 1 - probabilityOfSuccess;
        // Fast-two-diff (exact as |1| >= |p|)
        final double ql = (1 - qh) - probabilityOfSuccess;
        final double p0 = Math.pow(qh, numberOfTrials);
        pmf0 = ql == 0 ? p0 : p0 + p0 * Math.expm1(numberOfTrials * (ql / qh));
        pmfn = Math.pow(probabilityOfSuccess, numberOfTrials);
        // Exact means for the saddle point expansion:
        // mu1 = n * p; mu2 = n - mu1 = n * (1 - p)
        // This avoids rounding of n * p and q = 1 - p.
        final DD m1 = DD.ofProduct(trials, p);
        final DD m2 = DD.of(trials).subtract(m1);
        r1 = relativeLow(m1);
        mu2 = m2.hi();
        r2 = relativeLow(m2);
        // The mode is ceil((n+1)*p) - 1 or floor((n+1)*p). When (n+1)*p is an
        // integer the distribution has two modes. If p=0 or p=1 then (n+1)*p
        // is 0 or n+1 and the distribution is not bimodal in the support [0, n].
        // Test (n+1)*p and (n+1)*(1-p) using rounded products: the result is the
        // same for the reflected distribution with probability of success 1-p
        // when 1-p is exact. Note: This detection must match BinomialTest.
        final double mode1 = (trials + 1.0) * p;
        final double mode2 = (trials + 1.0) * (1 - p);
        final double mode;
        if (mode1 == Math.floor(mode1)) {
            mode = mode1;
        } else if (mode2 == Math.floor(mode2)) {
            mode = trials + 1.0 - mode2;
        } else {
            mode = -1;
        }
        upperMode = mode >= 1 && mode <= trials ? (int) mode : -1;
        // For a bimodal distribution use the mode closest to the mean.
        // With m = (n+1)*p the mean n*p = m - p is (1-p) from m-1 and p from m.
        // When p = 0.5 the modes are the same distance from the mean. The distribution
        // is symmetric and both modes compute the same value; the lower mode is used.
        // When p != 0.5 the distribution is skewed and the mode is chosen on the side
        // of the skewed tail.
        evaluatedMode = upperMode < 0 ? -1 :
            p < HALF ? upperMode : upperMode - 1;
    }

    /**
     * Gets the low part of the double-double number relative to the high part.
     *
     * @param x Double-double number.
     * @return lo / hi, or zero if the high part is zero
     */
    private static double relativeLow(DD x) {
        final double hi = x.hi();
        return hi == 0 ? 0 : x.lo() / hi;
    }

    /**
     * Creates a binomial distribution.
     *
     * @param trials Number of trials.
     * @param p Probability of success.
     * @return the distribution
     * @throws IllegalArgumentException if {@code trials < 0}, or if {@code p < 0}
     * or {@code p > 1}.
     */
    public static BinomialDistribution of(int trials,
                                          double p) {
        if (trials < 0) {
            throw new DistributionException(DistributionException.NEGATIVE,
                                            trials);
        }
        ArgumentUtils.checkProbability(p);
        // Avoid p = -0.0 to avoid returning -0.0 for some probability computations.
        return new BinomialDistribution(trials, Math.abs(p));
    }

    /**
     * Gets the number of trials parameter of this distribution.
     *
     * @return the number of trials.
     */
    public int getNumberOfTrials() {
        return numberOfTrials;
    }

    /**
     * Gets the probability of success parameter of this distribution.
     *
     * @return the probability of success.
     */
    public double getProbabilityOfSuccess() {
        return probabilityOfSuccess;
    }

    /** {@inheritDoc} */
    @Override
    public double probability(int x) {
        if (x < 0 || x > numberOfTrials) {
            return 0;
        }
        // Bimodal distribution: return the same value for both modes
        final int m = upperMode;
        if (m > 0 && (x == m || x == m - 1)) {
            return computeProbability(evaluatedMode);
        }
        return computeProbability(x);
    }

    /**
     * Compute the probability mass function for {@code x} in the support.
     *
     * @param x Value.
     * @return P(X = x)
     */
    private double computeProbability(int x) {
        if (x == 0) {
            return pmf0;
        } else if (x == numberOfTrials) {
            return pmfn;
        }
        return Math.exp(SaddlePointExpansionUtils.logBinomialProbability(x,
                        numberOfTrials, probabilityOfSuccess, r1, mu2, r2));
    }

    /** {@inheritDoc} **/
    @Override
    public double logProbability(int x) {
        if (numberOfTrials == 0) {
            return (x == 0) ? 0.0 : Double.NEGATIVE_INFINITY;
        } else if (x < 0 || x > numberOfTrials) {
            return Double.NEGATIVE_INFINITY;
        }
        // Bimodal distribution: return the same value for both modes
        final int m = upperMode;
        if (m > 0 && (x == m || x == m - 1)) {
            return computeLogProbability(evaluatedMode);
        }
        return computeLogProbability(x);
    }

    /**
     * Compute the log of the probability mass function for {@code x} in the support.
     *
     * @param x Value.
     * @return log(P(X = x))
     */
    private double computeLogProbability(int x) {
        // Special cases for x=0, x=n
        // are handled in the saddle point expansion
        return SaddlePointExpansionUtils.logBinomialProbability(x,
                numberOfTrials, probabilityOfSuccess, r1, mu2, r2);
    }

    /** {@inheritDoc} */
    @Override
    public double cumulativeProbability(int x) {
        if (x < 0) {
            return 0.0;
        } else if (x >= numberOfTrials) {
            return 1.0;
        } else if (x == 0) {
            return pmf0;
        }
        return RegularizedBeta.complement(probabilityOfSuccess,
                                          x + 1.0, (double) numberOfTrials - x);
    }

    /** {@inheritDoc} */
    @Override
    public double survivalProbability(int x) {
        if (x < 0) {
            return 1.0;
        } else if (x >= numberOfTrials) {
            return 0.0;
        } else if (x == numberOfTrials - 1) {
            return pmfn;
        }
        return RegularizedBeta.value(probabilityOfSuccess,
                                     x + 1.0, (double) numberOfTrials - x);
    }

    /**
     * {@inheritDoc}
     *
     * <p>For number of trials \( n \) and probability of success \( p \), the mean is \( np \).
     */
    @Override
    public double getMean() {
        return numberOfTrials * probabilityOfSuccess;
    }

    /**
     * {@inheritDoc}
     *
     * <p>For number of trials \( n \) and probability of success \( p \), the variance is \( np (1 - p) \).
     */
    @Override
    public double getVariance() {
        final double p = probabilityOfSuccess;
        return numberOfTrials * p * (1 - p);
    }

    /**
     * {@inheritDoc}
     *
     * <p>The lower bound of the support is always 0 except for the probability
     * parameter {@code p = 1}.
     *
     * @return 0 or the number of trials.
     */
    @Override
    public int getSupportLowerBound() {
        return probabilityOfSuccess < 1.0 ? 0 : numberOfTrials;
    }

    /**
     * {@inheritDoc}
     *
     * <p>The upper bound of the support is the number of trials except for the
     * probability parameter {@code p = 0}.
     *
     * @return number of trials or 0.
     */
    @Override
    public int getSupportUpperBound() {
        return probabilityOfSuccess > 0.0 ? numberOfTrials : 0;
    }

    /** {@inheritDoc} */
    @Override
    int getMedian() {
        // Overridden for the probability(int, int) method.
        // This is intentionally not a public method.
        // Can be floor or ceiling of np. For the probability in a range use the floor
        // as this only used for values >= median+1.
        return (int) (numberOfTrials * probabilityOfSuccess);
    }
}
