package org.xrpl.xrpl4j.crypto.signing.bc;

/*-
 * ========================LICENSE_START=================================
 * xrpl4j :: core
 * %%
 * Copyright (C) 2020 - 2023 XRPL Foundation and its contributors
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

import com.google.common.io.BaseEncoding;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigInteger;

/**
 * Unit tests for {@link EcDsaSignature}.
 */
class EcDsaSignatureTest {

  EcDsaSignature signature;

  @BeforeEach
  void setUp() {
    signature = EcDsaSignature.builder()
      .r(BigInteger.ONE)
      .s(BigInteger.ONE)
      .build();
  }

  @Test
  void fromDer() {
    byte[] derBytes = BaseEncoding.base16().decode("3006020101020101");
    EcDsaSignature signature = EcDsaSignature.fromDer(derBytes);

    assertThat(signature.r()).isEqualTo(BigInteger.ONE);
    assertThat(signature.s()).isEqualTo(BigInteger.ONE);
  }

  @Test
  void der() {
    assertThat(BaseEncoding.base16().encode(signature.der().toByteArray())).isEqualTo("3006020101020101");
  }

  @Test
  void fromDerRoundTripsDer() {
    final byte[] derBytes = BaseEncoding.base16().decode(
      "3045022100B6E15DB54AAC73165BACA1DD90C97215AC578DFF12BFC9DDDB6B178A8544" +
        "368102203F61BEA0B3583D13291D9FCAE8746EF0AB53E178FB9771F52F1ABB7109D38734"
    );

    assertThat(EcDsaSignature.fromDer(derBytes).der().toByteArray()).isEqualTo(derBytes);
  }

  @Test
  void fromDerWithNull() {
    assertThrows(NullPointerException.class, () -> EcDsaSignature.fromDer(null));
  }

  @Test
  void badDerThrowsWhenFormingSignature() {
    assertThrows(
      IllegalArgumentException.class,
      () -> EcDsaSignature.fromDer(new byte[] {1, 2, 3, 4})
    );
  }

  @ParameterizedTest
  @CsvSource(value = {
    "'',Signature is not a DER SEQUENCE.",
    "0500,Signature is not a DER SEQUENCE.",
    "0101FF,Signature is not a DER SEQUENCE.",
    "3000,Signature must contain exactly r and s.",
    "3003020101,Signature must contain exactly r and s.",
    "3009020101020101020101,Signature must contain exactly r and s.",
    "30060101FF0101FF,r or s have the wrong type.",
    "30060201010101FF,r or s have the wrong type.",
    "3006020101,Signature is not valid DER.",
    "30,Signature is not valid DER.",
    "300702020001020101,Signature is not valid DER.",
    "3006020100020101,r cannot be 0.",
    "3006020101020100,s cannot be 0.",
    "30060201FF020101,r cannot be negative.",
    "30060201010201FF,s cannot be negative.",
    "300602010102010100,Signature is not canonically DER encoded.",
    "308106020101020101,Signature is not canonically DER encoded.",
    "30080281010102810101,Signature is not canonically DER encoded.",
    "30800201010201010000,Signature is not canonically DER encoded.",
    "3026022100FFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFEBAAEDCE6AF48A03BBFD25E8CD0364141020101,r or s greater than modulus",
    "3026020101022100FFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFEBAAEDCE6AF48A03BBFD25E8CD0364141,r or s greater than modulus"
  })
  void fromDerThrowsForMalformedOrNonCanonicalDer(String derHex, String expectedMessage) {
    final byte[] derBytes = BaseEncoding.base16().decode(derHex);

    IllegalArgumentException illegalArgumentException = assertThrows(
      IllegalArgumentException.class,
      () -> EcDsaSignature.fromDer(derBytes)
    );
    assertThat(illegalArgumentException.getMessage()).isEqualTo(expectedMessage);
  }

  @Test
  void fromDerThrowsForHighS() {
    // s = n - 1, which is the high-S twin of s = 1.
    final byte[] derBytes = BaseEncoding.base16().decode(
      "3026020101022100FFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFEBAAEDCE6AF48A03BBFD25E8CD0364140"
    );

    IllegalArgumentException illegalArgumentException = assertThrows(
      IllegalArgumentException.class,
      () -> EcDsaSignature.fromDer(derBytes)
    );
    assertThat(illegalArgumentException.getMessage()).isEqualTo("s is not in the lower half of the group order.");
  }

  @Test
  void ecDsaSignatureWithOversizedValuesThrows() {
    // A 34-byte r and a 34-byte s encode to more than 72 bytes.
    IllegalArgumentException illegalArgumentException = assertThrows(
      IllegalArgumentException.class,
      () -> EcDsaSignature.builder()
        .r(BigInteger.ONE.shiftLeft(270))
        .s(BigInteger.ONE.shiftLeft(270))
        .build()
    );
    assertThat(illegalArgumentException.getMessage()).isEqualTo("Signature is the wrong length.");
  }

  @Test
  void ecDsaSignatureWithR0() {
    IllegalArgumentException illegalArgumentException = assertThrows(
      IllegalArgumentException.class,
      () -> EcDsaSignature.builder()
        .r(BigInteger.ZERO)
        .s(BigInteger.ONE)
        .build()
    );
    assertThat(illegalArgumentException.getMessage()).isEqualTo("r cannot be 0.");
  }

  @Test
  void ecDsaSignatureWithS0() {
    IllegalArgumentException illegalArgumentException = assertThrows(
      IllegalArgumentException.class,
      () -> EcDsaSignature.builder()
        .r(BigInteger.ONE)
        .s(BigInteger.ZERO)
        .build()
    );
    assertThat(illegalArgumentException.getMessage()).isEqualTo("s cannot be 0.");
  }

  @Test
  void ecDsaSignatureWithRNegativeThrows() {
    IllegalArgumentException illegalArgumentException = assertThrows(
      IllegalArgumentException.class,
      () -> EcDsaSignature.builder()
        .r(BigInteger.ONE.negate())
        .s(BigInteger.valueOf(2))
        .build()
    );
    assertThat(illegalArgumentException.getMessage()).isEqualTo("r cannot be negative.");
  }

  @Test
  void ecDsaSignatureWithSNegativeThrows() {
    IllegalArgumentException illegalArgumentException = assertThrows(
      IllegalArgumentException.class,
      () -> EcDsaSignature.builder()
        .r(BigInteger.valueOf(2))
        .s(BigInteger.ONE.negate())
        .build()
    );
    assertThat(illegalArgumentException.getMessage()).isEqualTo("s cannot be negative.");
  }
}
