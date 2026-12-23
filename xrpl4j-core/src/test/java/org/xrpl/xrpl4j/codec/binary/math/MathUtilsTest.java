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

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.xrpl.xrpl4j.model.transactions.CurrencyAmount.MAX_XRP;
import static org.xrpl.xrpl4j.model.transactions.CurrencyAmount.MAX_XRP_IN_DROPS;

import com.google.common.primitives.UnsignedLong;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.math.BigInteger;

class MathUtilsTest {

  @Test
  void getExponent() {
    assertThat(MathUtils.getExponent(new BigDecimal("0"))).isEqualTo(0);
    assertThat(MathUtils.getExponent(new BigDecimal("2"))).isEqualTo(0);
    assertThat(MathUtils.getExponent(new BigDecimal("-2"))).isEqualTo(0);
    assertThat(MathUtils.getExponent(new BigDecimal("2.2"))).isEqualTo(0);
    assertThat(MathUtils.getExponent(new BigDecimal("20"))).isEqualTo(1);
    assertThat(MathUtils.getExponent(new BigDecimal("20.2"))).isEqualTo(1);
    assertThat(MathUtils.getExponent(new BigDecimal("0.1"))).isEqualTo(-1);
    assertThat(MathUtils.getExponent(new BigDecimal("0.11"))).isEqualTo(-1);
    assertThat(MathUtils.getExponent(new BigDecimal("0.011"))).isEqualTo(-2);
  }

  @Test
  void toPaddedBigInteger() {
    assertThat(MathUtils.toPaddedBigInteger(new BigDecimal("1"), 1)).isEqualTo(BigInteger.valueOf(1));
    assertThat(MathUtils.toPaddedBigInteger(new BigDecimal("1"), 2)).isEqualTo(BigInteger.valueOf(10));
    assertThat(MathUtils.toPaddedBigInteger(new BigDecimal("1.0"), 2)).isEqualTo(BigInteger.valueOf(10));
    assertThat(MathUtils.toPaddedBigInteger(new BigDecimal("1.1"), 2)).isEqualTo(BigInteger.valueOf(11));
    assertThat(MathUtils.toPaddedBigInteger(new BigDecimal("1.1"), 3)).isEqualTo(BigInteger.valueOf(110));
    assertThat(MathUtils.toPaddedBigInteger(new BigDecimal("1111111111111111.0"), 16))
      .isEqualTo(new BigInteger("1111111111111111"));
  }

  @Test
  void testToUnsignedLongSafe() {
    assertThrows(
      NullPointerException.class,
      () -> MathUtils.toUnsignedLongSafe(null)
    );

    assertThrows(
      IllegalArgumentException.class,
      () -> MathUtils.toUnsignedLongSafe(BigInteger.valueOf(-1))
    );

    assertThat(MathUtils.toUnsignedLongSafe(BigInteger.ZERO)).isEqualTo(UnsignedLong.ZERO);
    assertThat(MathUtils.toUnsignedLongSafe(BigInteger.ONE)).isEqualTo(UnsignedLong.ONE);
    assertThat(MathUtils.toUnsignedLongSafe(BigInteger.valueOf(MAX_XRP))).isEqualTo(UnsignedLong.valueOf(MAX_XRP));
    assertThat(MathUtils.toUnsignedLongSafe(BigInteger.valueOf(MAX_XRP_IN_DROPS)))
      .isEqualTo(UnsignedLong.valueOf(MAX_XRP_IN_DROPS));
    assertThat(MathUtils.toUnsignedLongSafe(UnsignedLong.MAX_VALUE.bigIntegerValue()))
      .isEqualTo(UnsignedLong.MAX_VALUE);
    assertThat(MathUtils.toUnsignedLongSafe(UnsignedLong.MAX_VALUE.bigIntegerValue().add(BigInteger.ONE)))
      .isEqualTo(UnsignedLong.MAX_VALUE);
  }

  @Test
  void testMin() {
    // Null checks
    assertThrows(NullPointerException.class, () -> MathUtils.min(null));
    assertThrows(NullPointerException.class, () -> MathUtils.max(BigInteger.ZERO, (BigInteger[]) null));
    assertThrows(NullPointerException.class, () -> MathUtils.max(BigInteger.ZERO, (BigInteger) null));

    assertThat(MathUtils.min(BigInteger.valueOf(-1), BigInteger.ZERO)).isEqualTo(BigInteger.valueOf(-1));
    assertThat(MathUtils.min(BigInteger.ZERO, BigInteger.ZERO)).isEqualTo(BigInteger.ZERO);
    assertThat(MathUtils.min(BigInteger.ZERO, BigInteger.ONE)).isEqualTo(BigInteger.ZERO);
    assertThat(MathUtils.min(BigInteger.ONE, BigInteger.ZERO)).isEqualTo(BigInteger.ZERO);
    assertThat(MathUtils.min(BigInteger.ONE, BigInteger.ONE)).isEqualTo(BigInteger.ONE);
    assertThat(MathUtils.min(BigInteger.ONE)).isEqualTo(BigInteger.ONE);
    assertThat(MathUtils.min(BigInteger.ZERO, BigInteger.valueOf(MAX_XRP_IN_DROPS))).isEqualTo(BigInteger.ZERO);
    assertThat(MathUtils.min(BigInteger.valueOf(MAX_XRP_IN_DROPS), BigInteger.ONE)).isEqualTo(BigInteger.ONE);
  }

  @Test
  void testMax() {
    // Null checks
    assertThrows(NullPointerException.class, () -> MathUtils.max(null));
    assertThrows(NullPointerException.class, () -> MathUtils.max(BigInteger.ZERO, (BigInteger[]) null));
    assertThrows(NullPointerException.class, () -> MathUtils.max(BigInteger.ZERO, (BigInteger) null));

    assertThat(MathUtils.max(BigInteger.valueOf(-1), BigInteger.ZERO)).isEqualTo(BigInteger.ZERO);
    assertThat(MathUtils.max(BigInteger.ZERO, BigInteger.ZERO)).isEqualTo(BigInteger.ZERO);
    assertThat(MathUtils.max(BigInteger.ZERO, BigInteger.ONE)).isEqualTo(BigInteger.ONE);
    assertThat(MathUtils.max(BigInteger.ONE, BigInteger.ZERO)).isEqualTo(BigInteger.ONE);
    assertThat(MathUtils.max(BigInteger.ONE, BigInteger.ONE)).isEqualTo(BigInteger.ONE);
    assertThat(MathUtils.max(BigInteger.ONE)).isEqualTo(BigInteger.ONE);
    assertThat(MathUtils.max(BigInteger.ZERO, BigInteger.valueOf(MAX_XRP_IN_DROPS)))
      .isEqualTo(BigInteger.valueOf(MAX_XRP_IN_DROPS));
    assertThat(MathUtils.max(BigInteger.valueOf(MAX_XRP_IN_DROPS), BigInteger.ONE))
      .isEqualTo(BigInteger.valueOf(MAX_XRP_IN_DROPS));
  }

  @Test
  void testDivideBigDecimalsToBigInteger() {
    final BigDecimal nullBigDecimal = null;
    assertThrows(
      NullPointerException.class,
      () -> MathUtils.divideToBigInteger(nullBigDecimal, BigDecimal.ONE)
    );
    assertThrows(
      NullPointerException.class,
      () -> MathUtils.divideToBigInteger(BigDecimal.ONE, nullBigDecimal)
    );

    assertThrows(
      IllegalArgumentException.class,
      () -> MathUtils.divideToBigInteger(BigDecimal.ONE, BigDecimal.valueOf(-1))
    );

    assertThat(MathUtils.divideToBigInteger(BigDecimal.valueOf(-1), BigDecimal.ONE)).isEqualTo(BigInteger.valueOf(-1));
    assertThat(MathUtils.divideToBigInteger(BigDecimal.ONE, BigDecimal.valueOf(2))).isEqualTo(BigInteger.ONE);
    assertThat(MathUtils.divideToBigInteger(BigDecimal.ONE, BigDecimal.valueOf(4))).isEqualTo(BigInteger.ZERO);
    assertThat(MathUtils.divideToBigInteger(BigDecimal.ONE, BigDecimal.TEN)).isEqualTo(BigInteger.ZERO);
    assertThat(MathUtils.divideToBigInteger(BigDecimal.TEN, BigDecimal.valueOf(2))).isEqualTo(BigInteger.valueOf(5));
    assertThat(MathUtils.divideToBigInteger(new BigDecimal(UnsignedLong.MAX_VALUE.bigIntegerValue()), BigDecimal.ONE))
      .isEqualTo(UnsignedLong.MAX_VALUE.bigIntegerValue());
    assertThat(MathUtils.divideToBigInteger(
      new BigDecimal(UnsignedLong.MAX_VALUE.bigIntegerValue()),
      new BigDecimal(UnsignedLong.MAX_VALUE.bigIntegerValue()))
    ).isEqualTo(BigInteger.ONE);
  }

  @Test
  void testDivideBigIntegersToBigInteger() {
    final BigInteger nullBigInteger = null;
    assertThrows(
      NullPointerException.class,
      () -> MathUtils.divideToBigInteger(nullBigInteger, BigInteger.ONE)
    );
    assertThrows(
      NullPointerException.class,
      () -> MathUtils.divideToBigInteger(BigInteger.ONE, nullBigInteger)
    );

    assertThrows(
      IllegalArgumentException.class,
      () -> MathUtils.divideToBigInteger(BigInteger.ONE, BigInteger.valueOf(-1))
    );

    assertThat(MathUtils.divideToBigInteger(BigInteger.valueOf(-1), BigInteger.ONE)).isEqualTo(BigInteger.valueOf(-1));
    assertThat(MathUtils.divideToBigInteger(BigInteger.ONE, BigInteger.valueOf(2))).isEqualTo(BigInteger.ONE);
    assertThat(MathUtils.divideToBigInteger(BigInteger.ONE, BigInteger.valueOf(4))).isEqualTo(BigInteger.ZERO);
    assertThat(MathUtils.divideToBigInteger(BigInteger.ONE, BigInteger.TEN)).isEqualTo(BigInteger.ZERO);
    assertThat(MathUtils.divideToBigInteger(BigInteger.TEN, BigInteger.valueOf(2))).isEqualTo(BigInteger.valueOf(5));
    assertThat(MathUtils.divideToBigInteger(UnsignedLong.MAX_VALUE.bigIntegerValue(), BigInteger.ONE))
      .isEqualTo(UnsignedLong.MAX_VALUE.bigIntegerValue());
    assertThat(MathUtils.divideToBigInteger(
      UnsignedLong.MAX_VALUE.bigIntegerValue(),
      UnsignedLong.MAX_VALUE.bigIntegerValue())
    ).isEqualTo(BigInteger.ONE);
  }

  @Test
  void testMultiplyToBigInteger() {
    assertThrows(
      NullPointerException.class,
      () -> MathUtils.multiplyToBigInteger(null, BigDecimal.ONE)
    );
    assertThrows(
      NullPointerException.class,
      () -> MathUtils.multiplyToBigInteger(BigInteger.ONE, null)
    );

    assertThat(MathUtils.multiplyToBigInteger(BigInteger.valueOf(-1), BigDecimal.ONE))
      .isEqualTo(BigInteger.valueOf(-1));
    assertThat(MathUtils.multiplyToBigInteger(BigInteger.ONE, BigDecimal.valueOf(2))).isEqualTo(BigInteger.valueOf(2));
    assertThat(MathUtils.multiplyToBigInteger(BigInteger.ONE, BigDecimal.valueOf(4))).isEqualTo(BigInteger.valueOf(4));
    assertThat(MathUtils.multiplyToBigInteger(BigInteger.ONE, BigDecimal.TEN)).isEqualTo(BigInteger.TEN);
    assertThat(MathUtils.multiplyToBigInteger(BigInteger.TEN, BigDecimal.valueOf(2))).isEqualTo(BigInteger.valueOf(20));
    assertThat(MathUtils.multiplyToBigInteger(UnsignedLong.MAX_VALUE.bigIntegerValue(), BigDecimal.ONE))
      .isEqualTo(UnsignedLong.MAX_VALUE.bigIntegerValue());
    assertThat(MathUtils.multiplyToBigInteger(
      UnsignedLong.MAX_VALUE.bigIntegerValue(),
      new BigDecimal(UnsignedLong.MAX_VALUE.bigIntegerValue())
    )).isEqualTo(new BigInteger("340282366920938463426481119284349108225"));
  }
}
