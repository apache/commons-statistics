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
package org.apache.commons.statistics.examples.jmh.distribution;

import java.util.concurrent.TimeUnit;
import org.apache.commons.rng.UniformRandomProvider;
import org.apache.commons.rng.sampling.distribution.ContinuousUniformSampler;
import org.apache.commons.rng.sampling.distribution.SharedStateContinuousSampler;
import org.apache.commons.rng.simple.RandomSource;
import org.apache.commons.statistics.distribution.BinomialDistribution;
import org.apache.commons.statistics.distribution.ContinuousDistribution;
import org.apache.commons.statistics.distribution.DiscreteDistribution;
import org.apache.commons.statistics.distribution.HypergeometricDistribution;
import org.apache.commons.statistics.distribution.LogUniformDistribution;
import org.apache.commons.statistics.distribution.PoissonDistribution;
import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Fork;
import org.openjdk.jmh.annotations.Measurement;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Param;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.Setup;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.Warmup;

/**
 * Executes a benchmark of the saddle point expansion used to compute the probability
 * mass function of the binomial, Poisson and hypergeometric distributions.
 */
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.NANOSECONDS)
@Warmup(iterations = 5, time = 1, timeUnit = TimeUnit.SECONDS)
@Measurement(iterations = 5, time = 1, timeUnit = TimeUnit.SECONDS)
@State(Scope.Benchmark)
@Fork(value = 1, jvmArgs = {"-server", "-Xms512M", "-Xmx512M"})
public class SaddlePointPerformance {
    /** Name of the Poisson workload and distribution. */
    private static final String POISSON = "poisson";
    /** Reciprocals 1 / (2j + 1). */
    private static final double[] RECIP = new double[64];

    static {
        for (int j = 0; j < RECIP.length; j++) {
            RECIP[j] = 1.0 / (2 * j + 1);
        }
    }

    /**
     * Arguments for the deviance part {@code x log(x / mu) + mu - x}.
     */
    @State(Scope.Benchmark)
    public static class DevianceData {
        /** The workload. The poisson workload uses a mean log-uniform in [1, 1e6] with x
         * within 5 standard deviations of the mean. The switch workload uses
         * {@code |v| = |x - mu| / (x + mu)} uniform in [0, 0.6] with mu log-uniform
         * in [10, 1e6]. */
        @Param({"poisson", "switch"})
        private String workload;

        /** x. */
        private int[] x;
        /** mu. */
        private double[] mu;

        /**
         * @return the values x
         */
        public int[] getX() {
            return x;
        }

        /**
         * @return the means mu
         */
        public double[] getMu() {
            return mu;
        }

        /**
         * Create the data.
         */
        @Setup
        public void setup() {
            final UniformRandomProvider rng = RandomSource.XO_SHI_RO_256_PP.create(123L);
            final int n = 1024;
            x = new int[n];
            mu = new double[n];
            if (POISSON.equals(workload)) {
                final ContinuousDistribution.Sampler s = LogUniformDistribution.of(1, 1e6).createSampler(rng);
                final SharedStateContinuousSampler range = ContinuousUniformSampler.of(rng, -5, 5);
                for (int i = 0; i < n; i++) {
                    final double m = s.sample();
                    final double sd = Math.sqrt(m);
                    x[i] = Math.max(0, (int) Math.round(m + range.sample() * sd));
                    mu[i] = m;
                }
            } else {
                final ContinuousDistribution.Sampler s = LogUniformDistribution.of(10, 1e6).createSampler(rng);
                final SharedStateContinuousSampler range = ContinuousUniformSampler.of(rng, -0.6, 0.6);
                for (int i = 0; i < n; i++) {
                    final double m = s.sample();
                    final double v = range.sample();
                    x[i] = (int) Math.round(m * (1 + v) / (1 - v));
                    mu[i] = m;
                }
            }
        }
    }

    /**
     * Distribution PMF evaluation over the central support.
     */
    @State(Scope.Benchmark)
    public static class PMFData {
        /** The distribution. */
        @Param({"binomial:1000:0.3", "binomial:100000:0.3", "poisson:1000", "poisson:100000",
                "hypergeometric:10000:3000:2000"})
        private String distribution;

        /** The number of standard deviations either side of the mean. */
        @Param({"5", "10"})
        private int window;

        /** The distribution. */
        private DiscreteDistribution dist;
        /** Values within the window around the mean. */
        private int[] x;

        /**
         * @return the distribution
         */
        public DiscreteDistribution getDistribution() {
            return dist;
        }

        /**
         * @return the values within the window around the mean
         */
        public int[] getX() {
            return x;
        }

        /**
         * Create the data.
         */
        @Setup
        public void setup() {
            final String[] p = distribution.split(":");
            final double mean;
            final double sd;
            if ("binomial".equals(p[0])) {
                final int n = Integer.parseInt(p[1]);
                final double pp = Double.parseDouble(p[2]);
                dist = BinomialDistribution.of(n, pp);
            } else if (POISSON.equals(p[0])) {
                dist = PoissonDistribution.of(Double.parseDouble(p[1]));
            } else {
                dist = HypergeometricDistribution.of(Integer.parseInt(p[1]), Integer.parseInt(p[2]),
                    Integer.parseInt(p[3]));
            }
            mean = dist.getMean();
            sd = Math.sqrt(dist.getVariance());
            final int lo = Math.max(dist.getSupportLowerBound(), (int) Math.ceil(mean - window * sd));
            final int hi = Math.min(dist.getSupportUpperBound(), (int) Math.floor(mean + window * sd));
            x = new int[hi - lo + 1];
            for (int i = 0; i < x.length; i++) {
                x[i] = lo + i;
            }
        }
    }

    /**
     * Deviance part using the series for {@code |v| < 0.1}.
     *
     * @param x x
     * @param mu mu
     * @return deviance part
     */
    static double deviance01(int x, double mu) {
        if (Math.abs(x - mu) < 0.1 * (x + mu)) {
            return series(x, mu);
        } else if (x == 0) {
            return mu;
        }
        return x * Math.log(x / mu) + mu - x;
    }

    /**
     * Deviance part using the series for {@code |v| < 0.4}.
     *
     * @param x x
     * @param mu mu
     * @return deviance part
     */
    static double deviance04(int x, double mu) {
        if (Math.abs(x - mu) < 0.4 * (x + mu)) {
            return series(x, mu);
        } else if (x == 0) {
            return mu;
        }
        return x * Math.log(x / mu) + mu - x;
    }

    /**
     * Deviance part using the series for {@code |v| < 0.5}.
     *
     * @param x x
     * @param mu mu
     * @return deviance part
     */
    static double deviance05(int x, double mu) {
        if (Math.abs(x - mu) < 0.5 * (x + mu)) {
            return series(x, mu);
        } else if (x == 0) {
            return mu;
        }
        return x * Math.log(x / mu) + mu - x;
    }

    /**
     * Deviance part using the series for {@code |v| < 0.5} with reciprocals.
     *
     * @param x x
     * @param mu mu
     * @return deviance part
     */
    static double deviance05r(int x, double mu) {
        if (Math.abs(x - mu) < 0.5 * (x + mu)) {
            return seriesRecip(x, mu);
        } else if (x == 0) {
            return mu;
        }
        return x * Math.log(x / mu) + mu - x;
    }

    /**
     * Series expansion of the deviance part.
     *
     * @param x x
     * @param mu mu
     * @return deviance part
     */
    private static double series(int x, double mu) {
        final double d = x - mu;
        double v = d / (x + mu);
        double s1 = v * d;
        double s = Double.NaN;
        double ej = 2.0 * x * v;
        v *= v;
        int j = 1;
        while (s1 != s) {
            s = s1;
            ej *= v;
            s1 = s + ej / ((j * 2) + 1);
            ++j;
        }
        return s1;
    }

    /**
     * Series expansion of the deviance part using precomputed reciprocals.
     *
     * @param x x
     * @param mu mu
     * @return deviance part
     */
    private static double seriesRecip(int x, double mu) {
        final double d = x - mu;
        double v = d / (x + mu);
        double s1 = v * d;
        double s = Double.NaN;
        double ej = 2.0 * x * v;
        v *= v;
        int j = 1;
        while (s1 != s) {
            s = s1;
            ej *= v;
            s1 = s + ej * RECIP[j];
            ++j;
        }
        return s1;
    }

    /**
     * Baseline: sum of x / mu.
     *
     * @param data Data.
     * @return the sum
     */
    @Benchmark
    public double devianceBaseline(DevianceData data) {
        final int[] x = data.getX();
        final double[] mu = data.getMu();
        double s = 0;
        for (int i = 0; i < x.length; i++) {
            s += x[i] / mu[i];
        }
        return s;
    }

    /**
     * Deviance part: series for {@code |v| < 0.1}.
     *
     * @param data Data.
     * @return the sum
     */
    @Benchmark
    public double deviance01(DevianceData data) {
        final int[] x = data.getX();
        final double[] mu = data.getMu();
        double s = 0;
        for (int i = 0; i < x.length; i++) {
            s += deviance01(x[i], mu[i]);
        }
        return s;
    }

    /**
     * Deviance part: series for {@code |v| < 0.4}.
     *
     * @param data Data.
     * @return the sum
     */
    @Benchmark
    public double deviance04(DevianceData data) {
        final int[] x = data.getX();
        final double[] mu = data.getMu();
        double s = 0;
        for (int i = 0; i < x.length; i++) {
            s += deviance04(x[i], mu[i]);
        }
        return s;
    }

    /**
     * Deviance part: series for {@code |v| < 0.5}.
     *
     * @param data Data.
     * @return the sum
     */
    @Benchmark
    public double deviance05(DevianceData data) {
        final int[] x = data.getX();
        final double[] mu = data.getMu();
        double s = 0;
        for (int i = 0; i < x.length; i++) {
            s += deviance05(x[i], mu[i]);
        }
        return s;
    }

    /**
     * Deviance part: series for {@code |v| < 0.5} using reciprocals.
     *
     * @param data Data.
     * @return the sum
     */
    @Benchmark
    public double deviance05r(DevianceData data) {
        final int[] x = data.getX();
        final double[] mu = data.getMu();
        double s = 0;
        for (int i = 0; i < x.length; i++) {
            s += deviance05r(x[i], mu[i]);
        }
        return s;
    }

    /**
     * Log probability mass function over the central support.
     *
     * @param data Data.
     * @return the sum
     */
    @Benchmark
    public double logProbability(PMFData data) {
        final DiscreteDistribution dist = data.getDistribution();
        double s = 0;
        for (final int x : data.getX()) {
            s += dist.logProbability(x);
        }
        return s;
    }
}
