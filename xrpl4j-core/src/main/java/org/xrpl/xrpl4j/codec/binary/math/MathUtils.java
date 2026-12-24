package org.xrpl.xrpl4j.codec.binary.math;

/*-
 * ========================LICENSE_START=================================
 * xrpl4j :: binary-codec
 * %%
 * Copyright (C) 2020 - 2022 XRPL Foundation and its contributors
 * %%
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 * 
 *      http://www.apache.org/licenses/LICENSE-2.0
 * 
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 * =========================LICENSE_END==================================
 */

import com.google.common.base.Preconditions;
import com.google.common.base.Strings;
import com.google.common.primitives.UnsignedLong;
import org.xrpl.xrpl4j.model.immutables.FluentCompareTo;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.RoundingMode;
import java.util.Arrays;
import java.util.Objects;

/**
 * Utility functions for XRPL-related math operations.
 */
public class MathUtils {

  private static final BigInteger MAX_UNSIGNED_LONG = UnsignedLong.MAX_VALUE.bigIntegerValue();

  /**
   * Get the exponent value for {@code value}.
   *
   * @param value A {@link BigDecimal} to obtain the exponent from.
   *
   * @return An int representing the exponent value of {@code value}.
   */
  public static int getExponent(BigDecimal value) {
    return value.precision() - value.scale() - 1;
  }

  /**
   * XRPL amounts are right-padded with 0s, so both 1, 10, 100 are converted to 10000000000000000, which, when combined
   * with the exponent field can be used to reconstruct the actual decimal value. The resulting value will have {@code
   * expectedDigits}. Examples:
   * <ul>
   *   <li>{@code toPaddedBigInteger(1, 4)} yields 1000</li>
   *   <li>{@code toPaddedBigInteger(1.23, 4)} yields 1230</li>
   *   <li>{@code toPaddedBigInteger(0.1234, 4)} yields 1234</li>
   *   <li>{@code toPaddedBigInteger(0.1234, 3)} throws an IllegalArgumentException as the numberToPad cannot fit in
   *   3 digits.</li>
   * </ul>
   *
   * @param numberToPad    A {@link BigDecimal} to pad.
   * @param expectedDigits An int representing the total number of digits that {@code numberToPad} is expected to have.
   *
   * @return A {@link BigInteger} that is correctly padded.
   * @throws IllegalArgumentException if {@code numberToPad} does not have a total digit count equal to {@code
   *                                  expectedDigits}.
   */
  public static BigInteger toPaddedBigInteger(final BigDecimal numberToPad, int expectedDigits) {
    Objects.requireNonNull(numberToPad);

    String unscaled = numberToPad.abs().stripTrailingZeros().unscaledValue().toString();
    if (unscaled.length() > expectedDigits) {
      throw new IllegalArgumentException(numberToPad + " has more than " + expectedDigits + " digits");
    }
    return new BigInteger(Strings.padEnd(unscaled, expectedDigits, '0'));
  }

  /**
   * Convert a {@link BigInteger} into an {@link UnsignedLong} without overflowing. If the input overflows, return
   * {@link UnsignedLong#MAX_VALUE} instead.
   *
   * @param value A {@link BigInteger} to convert.
   *
   * @return An equivalent {@code value} as an {@link UnsignedLong}, or {@link UnsignedLong#MAX_VALUE} if the input
   *   would overflow during conversion.
   */
  public static UnsignedLong toUnsignedLongSafe(final BigInteger value) {
    Objects.requireNonNull(value);
    return UnsignedLong.valueOf(min(value, MAX_UNSIGNED_LONG));
  }

  /**
   * Pick the smaller of the two supplied inputs.
   *
   * @param input1      A {@link BigInteger} to potentially choose as the min (i.e., smallest) value.
   * @param otherInputs A potentially empty array of {@link BigInteger}'s to compare and potentially choose from.
   *
   * @return The smallest value of any supplied inputs, or {@code input1} if that is the only supplied input.
   */
  public static BigInteger min(final BigInteger input1, final BigInteger... otherInputs) {
    Objects.requireNonNull(input1);
    Objects.requireNonNull(otherInputs);

    return Arrays.stream(otherInputs).min(BigInteger::compareTo).orElse(input1).min(input1);
  }

  /**
   * Pick the larger of the two supplied inputs.
   *
   * @param input1      A {@link BigInteger} to potentially choose as the max (i.e., largest) value.
   * @param otherInputs A potentially empty array of {@link BigInteger}'s to compare and potentially choose from.
   *
   * @return The largest value of any supplied inputs, or {@code input1} if that is the only supplied input.
   */
  public static BigInteger max(final BigInteger input1, final BigInteger... otherInputs) {
    Objects.requireNonNull(input1);
    Objects.requireNonNull(otherInputs);

    return Arrays.stream(otherInputs).max(BigInteger::compareTo).orElse(input1).max(input1);
  }

  /**
   * Divides two {@link BigDecimal} numbers and then converts the result into a rounded {@link BigInteger}.
   *
   * @param numerator   A {@link BigInteger} numerator for purposes of division.
   * @param denominator A {@link BigInteger} denominator for purposes of division.
   *
   * @return A {@link BigInteger} result.
   */
  public static BigInteger divideToBigInteger(final BigDecimal numerator, final BigDecimal denominator) {
    Objects.requireNonNull(numerator);
    Objects.requireNonNull(denominator);
    Preconditions.checkArgument(FluentCompareTo.is(denominator).greaterThan(BigDecimal.ZERO));
    return numerator.divide(denominator, 0, RoundingMode.HALF_UP).toBigIntegerExact();
  }

  /**
   * Divides two {@link BigInteger} numbers and then converts the result into a rounded {@link BigInteger}.
   *
   * @param numerator   A {@link BigInteger} numerator for purposes of division.
   * @param denominator A {@link BigInteger} denominator for purposes of division.
   *
   * @return A {@link BigInteger} result.
   */
  public static BigInteger divideToBigInteger(final BigInteger numerator, final BigInteger denominator) {
    return divideToBigInteger(new BigDecimal(numerator), new BigDecimal(denominator));
  }

  /**
   * Multiply input1 {@link BigInteger} by input1 {@link BigDecimal} and then return the result as input1 rounded
   * {@link BigInteger}.
   *
   * @param input1 The first {@link BigInteger}.
   * @param input2 The second {@link BigInteger}.
   *
   * @return The multiplied amount.
   */
  public static BigInteger multiplyToBigInteger(final BigInteger input1, final BigDecimal input2) {
    Objects.requireNonNull(input1);
    Objects.requireNonNull(input2);
    return new BigDecimal(input1).multiply(input2).setScale(0, RoundingMode.HALF_UP).toBigIntegerExact();
  }

}
