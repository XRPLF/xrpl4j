package org.xrpl.xrpl4j.crypto.keys.bc;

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
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;

import com.google.common.io.BaseEncoding;
import org.bouncycastle.crypto.params.ECPrivateKeyParameters;
import org.bouncycastle.crypto.params.ECPublicKeyParameters;
import org.bouncycastle.crypto.params.Ed25519PrivateKeyParameters;
import org.bouncycastle.crypto.params.Ed25519PublicKeyParameters;
import org.bouncycastle.math.ec.ECAlgorithms;
import org.bouncycastle.math.ec.ECPoint;
import org.bouncycastle.math.ec.custom.sec.SecP256K1Curve;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.xrpl.xrpl4j.codec.addresses.Base58;
import org.xrpl.xrpl4j.codec.addresses.KeyType;
import org.xrpl.xrpl4j.codec.addresses.UnsignedByteArray;
import org.xrpl.xrpl4j.codec.addresses.UnsignedByteTestUtils;
import org.xrpl.xrpl4j.crypto.keys.PrivateKey;
import org.xrpl.xrpl4j.crypto.keys.PublicKey;

import java.math.BigInteger;

/**
 * Unit tests for {@link BcKeyUtils}.
 */
class BcKeyUtilsTest {

  // BouncyCastle Encoding
  private static final String EC_PRIVATE_KEY_HEX = "D12D2FACA9AD92828D89683778CB8DFCCDBD6C9E92F6AB7D6065E8AACC1FF6D6";
  private static final BigInteger EC_PRIVATE_KEY_BIGINTEGER = new BigInteger(EC_PRIVATE_KEY_HEX, 16);
  private static final String EC_PUBLIC_KEY_HEX = "03661BA57FED0D115222E30FE7E9509325EE30E7E284D3641E6FB5E67368C2DB18";

  private static final String ED_PRIVATE_KEY_HEX = "B224AFDCCEC7AA4E245E35452585D4FBBE37519BCA3929578BFC5BBD4640E163";
  private static final String ED_PUBLIC_KEY_HEX = "94F8F262A639D6C88B9EFC29F4AA8B1B8E0B7D9143A17733179A388FD26CC3AE";

  @Test
  void edPrivateKeyParametersToPrivateKeyAndBack() {
    Ed25519PrivateKeyParameters ed25519PrivateKeyParameters = new Ed25519PrivateKeyParameters(
      BaseEncoding.base16().decode(ED_PRIVATE_KEY_HEX), 0
    );

    // To PrivateKey
    PrivateKey privateKey = BcKeyUtils.toPrivateKey(ed25519PrivateKeyParameters);
    assertThat(Base58.encode(privateKey.prefixedBytes().toByteArray()))
      .isEqualTo("pDcQTi2uFBAzQ7cY2mYQtk9QuQBoLU6rJypEf8EYPQoouh");
    assertThat(BaseEncoding.base16().encode(privateKey.prefixedBytes().toByteArray()))
      .isEqualTo("ED" + ED_PRIVATE_KEY_HEX);

    // Convert back
    Ed25519PrivateKeyParameters converted = BcKeyUtils.toEd25519PrivateKeyParams(privateKey);
    assertThat(converted).usingRecursiveComparison().isEqualTo(ed25519PrivateKeyParameters);
  }

  @Test
  void paramsUseFixedLimbCurve() {
    // See https://github.com/XRPLF/xrpl4j/issues/847: secret-scalar multiplications must run on BouncyCastle's custom
    // fixed-limb curve rather than the generic BigInteger-backed `ECCurve.Fp`, because BouncyCastle's constant-time
    // multiplier only has value-independent timing when the field arithmetic beneath it is fixed-limb. On the generic
    // curve, BigInteger operations take time that varies with the operand values, which can leak bits of the scalar
    // (i.e., the private key) through a timing side channel.
    assertThat(BcKeyUtils.PARAMS.getCurve()).isInstanceOf(SecP256K1Curve.class);
    assertThat(BcKeyUtils.PARAMS.getG().getCurve()).isInstanceOf(SecP256K1Curve.class);
  }

  @Test
  void toPublicKeyUsesConstantTimeMultiplier() {
    // The fixed-limb curve alone is not enough: `ECPoint.multiply()` dispatches to the curve's default multiplier
    // (`GLVMultiplier` for secp256k1), which is variable-time. Secret scalars must instead go through
    // `ECAlgorithms.multiplySecret()`, which uses BouncyCastle's `ECConstantTimeMultiplier`.
    ECPrivateKeyParameters ecPrivateKeyParameters = new ECPrivateKeyParameters(
      EC_PRIVATE_KEY_BIGINTEGER, BcKeyUtils.PARAMS
    );
    // Computed with the curve's default multiplier, outside the static mock, as the expected value.
    ECPoint expectedPoint = BcKeyUtils.PARAMS.getG().multiply(EC_PRIVATE_KEY_BIGINTEGER);

    try (MockedStatic<ECAlgorithms> mocked = mockStatic(ECAlgorithms.class, CALLS_REAL_METHODS)) {
      ECPublicKeyParameters publicKeyParameters = BcKeyUtils.toPublicKey(ecPrivateKeyParameters);

      mocked.verify(() -> ECAlgorithms.multiplySecret(any(ECPoint.class), any(BigInteger.class)), times(1));
      assertThat(publicKeyParameters.getQ()).isEqualTo(expectedPoint);
    }
  }

  @Test
  void ecPrivateKeyParametersToPrivateKeyAndBack() {
    ECPrivateKeyParameters ecPrivateKeyParameters = new ECPrivateKeyParameters(
      EC_PRIVATE_KEY_BIGINTEGER, BcKeyUtils.PARAMS
    );

    // To PrivateKey
    PrivateKey privateKey = BcKeyUtils.toPrivateKey(ecPrivateKeyParameters);
    assertThat(Base58.encode(privateKey.prefixedBytes().toByteArray()))
      .isEqualTo("rEnYwxojogCYKG3F5Bf7zvcZjo76pEqKwG9wGH14JngcV");
    assertThat(BaseEncoding.base16().encode(privateKey.prefixedBytes().toByteArray()))
      .isEqualTo("00D12D2FACA9AD92828D89683778CB8DFCCDBD6C9E92F6AB7D6065E8AACC1FF6D6");
    assertThat(BcKeyUtils.toEcPrivateKeyParams(privateKey)).usingRecursiveComparison()
      .isEqualTo(ecPrivateKeyParameters);

    // Convert back
    ECPrivateKeyParameters converted = BcKeyUtils.toEcPrivateKeyParams(privateKey);
    assertThat(converted).usingRecursiveComparison().isEqualTo(ecPrivateKeyParameters);
  }

  @Test
  void edPublicKeyParametersToPublicKeyAndBack() {
    Ed25519PublicKeyParameters ed25519PublicKeyParameters = new Ed25519PrivateKeyParameters(
      BaseEncoding.base16().decode(ED_PRIVATE_KEY_HEX), 0
    ).generatePublicKey();

    PublicKey publicKey = BcKeyUtils.toPublicKey(ed25519PublicKeyParameters);
    assertThat(publicKey.base16Value()).isEqualTo("ED" + ED_PUBLIC_KEY_HEX);

    Ed25519PublicKeyParameters converted = BcKeyUtils.toEd25519PublicKeyParameters(publicKey);
    assertThat(converted).usingRecursiveComparison().isEqualTo(ed25519PublicKeyParameters);
  }

  @Test
  void ecPublicKeyParametersToPublicKeyAndBack() {
    ECPrivateKeyParameters ecPrivateKeyParameters = new ECPrivateKeyParameters(
      EC_PRIVATE_KEY_BIGINTEGER, BcKeyUtils.PARAMS
    );
    ECPoint ecPoint = BcKeyUtils.PARAMS.getG().multiply(ecPrivateKeyParameters.getD());
    ECPublicKeyParameters ecPublicKeyParameters = new ECPublicKeyParameters(ecPoint, BcKeyUtils.PARAMS);

    PublicKey publicKey = BcKeyUtils.toPublicKey(ecPublicKeyParameters);
    assertThat(publicKey.base16Value()).isEqualTo(EC_PUBLIC_KEY_HEX);

    ECPublicKeyParameters converted = BcKeyUtils.toEcPublicKeyParameters(publicKey);
    assertThat(converted).usingRecursiveComparison().isEqualTo(ecPublicKeyParameters);
  }

  @Test
  void toPublicKeyEc() {
    ECPrivateKeyParameters ecPrivateKeyParameters = new ECPrivateKeyParameters(
      EC_PRIVATE_KEY_BIGINTEGER, BcKeyUtils.PARAMS
    );
    PrivateKey ecPrivateKey = BcKeyUtils.toPrivateKey(ecPrivateKeyParameters);

    // To Public Key
    PublicKey publicKey = BcKeyUtils.toPublicKey(ecPrivateKey);
    assertThat(publicKey.base16Value()).isEqualTo(EC_PUBLIC_KEY_HEX);
  }

  @Test
  void toPublicKeyEd() {
    Ed25519PrivateKeyParameters ed25519PrivateKeyParameters = new Ed25519PrivateKeyParameters(
      BaseEncoding.base16().decode(ED_PRIVATE_KEY_HEX), 0
    );
    PrivateKey edPrivateKey = BcKeyUtils.toPrivateKey(ed25519PrivateKeyParameters);

    // To Public Key
    PublicKey publicKey = BcKeyUtils.toPublicKey(edPrivateKey);
    assertThat(publicKey.base16Value()).isEqualTo("ED" + ED_PUBLIC_KEY_HEX);
  }

  @Test
  void toEd25519PrivateKeyParamsDestroysIntermediateKeyCopy() {
    final PrivateKey privateKey = spy(PrivateKey.fromNaturalBytes(
      UnsignedByteArray.of(BaseEncoding.base16().decode(ED_PRIVATE_KEY_HEX)), KeyType.ED25519
    ));
    final UnsignedByteArray naturalBytesCopy = UnsignedByteArray.of(BaseEncoding.base16().decode(ED_PRIVATE_KEY_HEX));
    doReturn(naturalBytesCopy).when(privateKey).naturalBytes();

    final Ed25519PrivateKeyParameters converted = BcKeyUtils.toEd25519PrivateKeyParams(privateKey);

    // The converted parameters must still hold the key...
    assertThat(BaseEncoding.base16().encode(converted.getEncoded())).isEqualTo(ED_PRIVATE_KEY_HEX);
    // ...but the intermediate copy handed out by the PrivateKey must not.
    assertThat(naturalBytesCopy.isDestroyed()).isTrue();
    assertThat(naturalBytesCopy.length()).isZero();
  }

  @Test
  void toEcPrivateKeyParamsDestroysIntermediateKeyCopy() {
    final PrivateKey privateKey = spy(PrivateKey.fromNaturalBytes(
      UnsignedByteArray.of(BaseEncoding.base16().decode(EC_PRIVATE_KEY_HEX)), KeyType.SECP256K1
    ));
    final UnsignedByteArray naturalBytesCopy = UnsignedByteArray.of(BaseEncoding.base16().decode(EC_PRIVATE_KEY_HEX));
    doReturn(naturalBytesCopy).when(privateKey).naturalBytes();

    final ECPrivateKeyParameters converted = BcKeyUtils.toEcPrivateKeyParams(privateKey);

    // The converted parameters must still hold the key...
    assertThat(converted.getD()).isEqualTo(EC_PRIVATE_KEY_BIGINTEGER);
    // ...but the intermediate copy handed out by the PrivateKey must not.
    assertThat(naturalBytesCopy.isDestroyed()).isTrue();
    assertThat(naturalBytesCopy.length()).isZero();
  }

  ///////////////////
  // Off-curve secp256k1 public keys (https://github.com/XRPLF/xrpl4j/issues/726)
  ///////////////////

  // The secp256k1 field prime `p`.
  private static final String SECP256K1_FIELD_PRIME_HEX =
    "FFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFEFFFFFC2F";

  @Test
  void toEcPublicKeyParametersWithCompressedPointNotOnCurve() {
    // x = 5 has no corresponding y on secp256k1, because 5^3 + 7 = 132 is not a quadratic residue mod p.
    final String xHex = "0000000000000000000000000000000000000000000000000000000000000005";

    assertThatThrownBy(() -> BcKeyUtils.toEcPublicKeyParameters(PublicKey.fromBase16EncodedPublicKey("02" + xHex)))
      .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> BcKeyUtils.toEcPublicKeyParameters(PublicKey.fromBase16EncodedPublicKey("03" + xHex)))
      .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void toEcPublicKeyParametersWithCompressedCoordinateOutsideField() {
    // An x-coordinate equal to the field prime is not a field element.
    PublicKey publicKey = PublicKey.fromBase16EncodedPublicKey("02" + SECP256K1_FIELD_PRIME_HEX);

    assertThatThrownBy(() -> BcKeyUtils.toEcPublicKeyParameters(publicKey))
      .isInstanceOf(IllegalArgumentException.class);
  }

  /////////
  // Shared-prefix aliasing regression (PublicKey.ED2559_PREFIX must never be stored inside a PublicKey's value)
  /////////

  @AfterEach
  void restorePublicKeyPrefix() {
    UnsignedByteTestUtils.reset(PublicKey.ED2559_PREFIX, 0xED);
  }

  @Test
  void toPublicKeyEdDoesNotShareEd25519PrefixInstance() {
    Ed25519PublicKeyParameters ed25519PublicKeyParameters = new Ed25519PublicKeyParameters(
      BaseEncoding.base16().decode(ED_PUBLIC_KEY_HEX), 0
    );
    PublicKey publicKey = BcKeyUtils.toPublicKey(ed25519PublicKeyParameters);
    assertThat(publicKey.value().get(0)).isNotSameAs(PublicKey.ED2559_PREFIX);
    assertThat(publicKey.value().get(0)).isEqualTo(PublicKey.ED2559_PREFIX);
  }

  @Test
  void destroyingToPublicKeyEdValueLeavesSharedPrefixIntact() {
    Ed25519PublicKeyParameters ed25519PublicKeyParameters = new Ed25519PublicKeyParameters(
      BaseEncoding.base16().decode(ED_PUBLIC_KEY_HEX), 0
    );
    UnsignedByteArray value = BcKeyUtils.toPublicKey(ed25519PublicKeyParameters).value();
    value.destroy();

    assertThat(PublicKey.ED2559_PREFIX.asInt()).isEqualTo(0xED);
    assertThat(PublicKey.ED2559_PREFIX.isDestroyed()).isFalse();
    assertThat(BcKeyUtils.toPublicKey(ed25519PublicKeyParameters).base16Value()).isEqualTo("ED" + ED_PUBLIC_KEY_HEX);
  }
}
