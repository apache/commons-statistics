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

import java.math.BigDecimal;
import java.math.BigInteger;
import org.apache.commons.math3.fraction.BigFraction;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Test for {@link SaddlePointExpansionUtils}.
 */
class SaddlePointExpansionUtilsTest {
    /**
     * Numerators of the even Bernoulli numbers {@code B_{2n}}.
     * Taken from: A000367 Numerators of Bernoulli numbers B_2n.
     * https://oeis.org/A000367/b000367.txt
     * Truncated at n=30.
     */
    private static final String[] NUM = {
        "1",
        "1",
        "-1",
        "1",
        "-1",
        "5",
        "-691",
        "7",
        "-3617",
        "43867",
        "-174611",
        "854513",
        "-236364091",
        "8553103",
        "-23749461029",
        "8615841276005",
        "-7709321041217",
        "2577687858367",
        "-26315271553053477373",
        "2929993913841559",
        "-261082718496449122051",
        "1520097643918070802691",
        "-27833269579301024235023",
        "596451111593912163277961",
        "-5609403368997817686249127547",
        "495057205241079648212477525",
        "-801165718135489957347924991853",
        "29149963634884862421418123812691",
        "-2479392929313226753685415739663229",
        "84483613348880041862046775994036021",
        "-1215233140483755572040304994079820246041491",
    };

    /**
     * Denominators of the even Bernoulli numbers {@code B_{2n}}.
     * Taken from: A002445 Denominators of Bernoulli numbers B_{2n}
     * https://oeis.org/A002445/b002445.txt
     * Truncated at n=30.
     */
    private static final int[] DENOM = {
        1,
        6,
        30,
        42,
        30,
        66,
        2730,
        6,
        510,
        798,
        330,
        138,
        2730,
        6,
        870,
        14322,
        510,
        6,
        1919190,
        6,
        13530,
        1806,
        690,
        282,
        46410,
        66,
        1590,
        798,
        870,
        354,
        56786730,
    };

    /** Bernoulli numbers B_{2n}. */
    private static final BigFraction[] B2N;

    /**
     * Stirling errors computed using mpmath 1.4.1.
     * This is the definition in Loader (2000):
     * {@code d(n) = log(n!) - log(sqrt(2 pi n) (n/e)^n)}.
     * <pre>
     * from mpmath import mp, log, factorial, pi, nstr
     * mp.dps=100; mp.pretty=True
     * print('null,')
     * for n in range(1, 101):
     *   print(f'new BigDecimal("{nstr(log(factorial(n)) - (0.5*log(2*pi * n) + n * log(n) - n), 25)}"),')
     * </pre>
     */
    private static final BigDecimal[] ERR = {
        null,
        new BigDecimal("0.08106146679532725821967026"),
        new BigDecimal("0.04134069595540929409382208"),
        new BigDecimal("0.02767792568499833914878929"),
        new BigDecimal("0.02079067210376509311152277"),
        new BigDecimal("0.01664469118982119216319487"),
        new BigDecimal("0.01387612882307074799874573"),
        new BigDecimal("0.01189670994589177009505572"),
        new BigDecimal("0.01041126526197209649747857"),
        new BigDecimal("0.009255462182712732917728637"),
        new BigDecimal("0.008330563433362871256469319"),
        new BigDecimal("0.007573675487951840794972024"),
        new BigDecimal("0.006942840107209529865664153"),
        new BigDecimal("0.006408994188004207068439631"),
        new BigDecimal("0.005951370112758847735624416"),
        new BigDecimal("0.00555473355196280137103869"),
        new BigDecimal("0.005207655919609640440717997"),
        new BigDecimal("0.004901395948434737860716818"),
        new BigDecimal("0.004629153749334028592427213"),
        new BigDecimal("0.004385560249232324268287736"),
        new BigDecimal("0.004166319691996922457462923"),
        new BigDecimal("0.003967954218640859617287637"),
        new BigDecimal("0.003787618068444434577866677"),
        new BigDecimal("0.003622960224683094707381198"),
        new BigDecimal("0.003472021382978766962945115"),
        new BigDecimal("0.003333155636728092875807019"),
        new BigDecimal("0.003204970228055038011184157"),
        new BigDecimal("0.003086278682608777063256241"),
        new BigDecimal("0.002976063983550408826021163"),
        new BigDecimal("0.002873449362352466387552351"),
        new BigDecimal("0.002777674929752693603594904"),
        new BigDecimal("0.002688078828531142867802099"),
        new BigDecimal("0.002604081919251656422419193"),
        new BigDecimal("0.002525175249756784364002446"),
        new BigDecimal("0.002450909735438118343141977"),
        new BigDecimal("0.002380887608234111985727839"),
        new BigDecimal("0.002314755290514683866814115"),
        new BigDecimal("0.002252197424337523742169285"),
        new BigDecimal("0.002192931843287834061023698"),
        new BigDecimal("0.00213670531775250019580838"),
        new BigDecimal("0.002083289938302421748749125"),
        new BigDecimal("0.00203248002825663066928827"),
        new BigDecimal("0.001984089497245795550019025"),
        new BigDecimal("0.001937949563995799461991535"),
        new BigDecimal("0.001893906789600634536900658"),
        new BigDecimal("0.001851821372993179516432272"),
        new BigDecimal("0.00181156566871963062698312"),
        new BigDecimal("0.001773022893912853868077303"),
        new BigDecimal("0.001736085996876597314982286"),
        new BigDecimal("0.001700656664196061708191726"),
        new BigDecimal("0.001666644446983365509949325"),
        new BigDecimal("0.001633965989907857695481447"),
        new BigDecimal("0.001602544349176320672132218"),
        new BigDecimal("0.001572308387716159704965855"),
        new BigDecimal("0.001543192237554763675285769"),
        new BigDecimal("0.001515134820843602919723965"),
        new BigDecimal("0.001488079422197137383510052"),
        new BigDecimal("0.001461973306045267715378856"),
        new BigDecimal("0.001436767373567118932068468"),
        new BigDecimal("0.001412415854510449022614604"),
        new BigDecimal("0.001388876029827013264717463"),
        new BigDecimal("0.001366107981587896049039896"),
        new BigDecimal("0.001344074367099040456088328"),
        new BigDecimal("0.001322740214528256115665122"),
        new BigDecimal("0.001302072737691049536271145"),
        new BigDecimal("0.001282041167932156806185175"),
        new BigDecimal("0.001262616601289715384777593"),
        new BigDecimal("0.001243771859345481473982102"),
        new BigDecimal("0.001225481362352321033918753"),
        new BigDecimal("0.001207721013393527450973009"),
        new BigDecimal("0.001190468092470846417417016"),
        new BigDecimal("0.001173701159542375886638442"),
        new BigDecimal("0.001157399965640261426278584"),
        new BigDecimal("0.00114154537129345280693219"),
        new BigDecimal("0.001126119271564537855340464"),
        new BigDecimal("0.001111104527083370403350203"),
        new BigDecimal("0.00109648490052518277540346"),
        new BigDecimal("0.001082244998038253004347995"),
        new BigDecimal("0.001068370215176956357540908"),
        new BigDecimal("0.001054846686941007759552698"),
        new BigDecimal("0.001041661241561619068541631"),
        new BigDecimal("0.001028801357710777509444776"),
        new BigDecimal("0.001016255124841439713759211"),
        new BigDecimal("0.001004011206394598916929085"),
        new BigDecimal("0.0009920588056343286411640862"),
        new BigDecimal("0.0009803876338943896040830856"),
        new BigDecimal("0.0009689878810401172028346289"),
        new BigDecimal("0.0009578501879673551525467463"),
        new BigDecimal("0.000946965620976403329312854"),
        new BigDecimal("0.0009363256478735119597724018"),
        new BigDecimal("0.0009259221156655620451306884"),
        new BigDecimal("0.000915747229725383337708477"),
        new BigDecimal("0.0009057935343158172002230678"),
        new BigDecimal("0.0008960538943702565049180445"),
        new BigDecimal("0.0008865214784360980671210614"),
        new BigDecimal("0.0008771897426954219505455294"),
        new BigDecimal("0.0008680524159843522109234754"),
        new BigDecimal("0.0008591034857390314029509476"),
        new BigDecimal("0.0008503371848020240593922501"),
        new BigDecimal("0.0008417479790283124464925688"),
        new BigDecimal("0.0008333305556349146833812417"),
    };

    /** The final term required to converge the Euler-Maclaurin series. */
    private static int convergedK;

    static {
        // Load the Bernoulli numbers
        B2N = new BigFraction[NUM.length];
        for (int i = 0; i < B2N.length; i++) {
            B2N[i] = new BigFraction(new BigInteger(NUM[i]), BigInteger.valueOf(DENOM[i]));
        }
    }

    /**
     * Compute the Euler-Maclaurin (EM) approximation for the natural logarithm of the
     * Stirling expansion error. This series is divergent. The algorithm will stop
     * when terms are larger, or when terms are too small for the specified relative error.
     * The series is not a good approximation to the expansion error in double precision
     * when {@code n < 6}.
     *
     * @param n Value at which the series is evaluated
     * @param b Convergence relative error as 2^-b
     * @return log(Stirling expansion error)
     */
    private static BigFraction stirlingErrorEM(int n, int b) {
        // Stirling's approximation
        // https://en.wikipedia.org/wiki/Stirling%27s_approximation
        // Use the Euler-Maclaurin series to compute the argument
        // of the exponential function.
        // 1/12n - 1/360n^3 + 1/1260n^5 - 1/1680n^7 + ...
        // The k-th coefficient (for the reciprocal of the (2k - 1)-th power of n)
        // is calculated using the Bernoulli number
        // c_k = B_{2k} / (2k(2k-1)

        // n^{2k}
        BigInteger n2k = BigInteger.valueOf(n);
        BigInteger n2 = BigInteger.valueOf((long) n * n);
        BigInteger stop = BigInteger.ONE.shiftLeft(b);

        BigFraction error = B2N[1].divide(2L * n);
        BigFraction lastT = error;
        convergedK = B2N.length - 1;
        for (int k = 2; k < B2N.length; k++) {
            // Update the power
            n2k = n2k.multiply(n2);
            // c_k = B_{2k} / (2k(2k-1)
            BigFraction ck = B2N[k].divide(2L * k * (2L * k - 1));
            // Compute the term
            BigFraction t = ck.divide(n2k);
            // Error in truncating the series is always of the opposite sign
            // and at most the same magnitude as the first omitted term.
            // Stop when the term is too small to change the result.
            // |t| < error * 2^-b
            // The series is not convergent. Stop at the first term that is larger.
            BigFraction ta = t.abs();
            if (ta.compareTo(lastT) > 0 || ta.multiply(stop).compareTo(error) < 0) {
                convergedK = k - 1;
                break;
            }
            error = error.add(t);
            lastT = ta;
        }

        return error;
    }

    @ParameterizedTest
    @CsvSource({
        "8, 11",
        "9, 10",
        "10, 9",
        "11, 8",
        "13, 7",
        "18, 6",
        // This is the number of terms in the SaddlePointExpansionUtils
        // polynomial evaluated using Horner's method
        "28, 5",
        "56, 4",
        "201, 3",
    })
    void testStirlingErrorEMConvergence(int n, int k) {
        // Compute the Euler-Maclaurin series until it converges at double precision
        stirlingErrorEM(n, 53);
        Assertions.assertEquals(k, convergedK);
        // Check that more terms are required for n-1
        stirlingErrorEM(n - 1, 53);
        Assertions.assertTrue(k < convergedK);
    }

    /**
     * Test the deviance part at {@code x = 0}: {@code D0(0, mu) = mu}.
     * This is the limit of {@code x log(x / mu) + mu - x} as {@code x -> 0}.
     *
     * @param mu Mean
     */
    @ParameterizedTest
    @ValueSource(doubles = {0, 1e-300, 0.25, 1, 10.5, 1e10, Double.MAX_VALUE})
    void testDeviancePartX0(double mu) {
        Assertions.assertEquals(mu, SaddlePointExpansionUtils.getDeviancePart(0, mu));
    }

    @Test
    void testStirlingErrors() {
        final ExtendedPrecisionTest.RMS rms = new ExtendedPrecisionTest.RMS();
        final DoubleTolerance tol = DoubleTolerances.ulps(1);
        for (int n = 1; n < ERR.length; n++) {
            double s = SaddlePointExpansionUtils.getStirlingError(n);
            double e = ERR[n].doubleValue();
            TestUtils.assertEquals(e, s, tol);
            ExtendedPrecisionTest.addError(s, ERR[n], e, rms);
        }
        // Error with precomputed table size:
        // n=15 124.003324574657 14.53453333723538
        // n=30 1.159887681657976 0.41016960032839983
        Assertions.assertTrue(rms.getMax() < 1.2);
        Assertions.assertTrue(rms.getRMS() < 0.45);
    }
}
