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
import static org.xrpl.xrpl4j.crypto.TestConstants.EC_PUBLIC_KEY;
import static org.xrpl.xrpl4j.crypto.TestConstants.ED_PUBLIC_KEY;
import static org.xrpl.xrpl4j.crypto.TestConstants.getEcPrivateKey;
import static org.xrpl.xrpl4j.crypto.TestConstants.getEdPrivateKey;

import ch.qos.logback.classic.Level;
import com.google.common.collect.Sets;
import com.google.common.io.BaseEncoding;
import com.google.common.primitives.UnsignedInteger;
import org.bouncycastle.asn1.ASN1Encodable;
import org.bouncycastle.asn1.ASN1Integer;
import org.bouncycastle.asn1.DERSequence;
import org.bouncycastle.crypto.signers.ECDSASigner;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.slf4j.LoggerFactory;
import org.xrpl.xrpl4j.codec.addresses.UnsignedByteArray;
import org.xrpl.xrpl4j.crypto.HashingUtils;
import org.xrpl.xrpl4j.crypto.keys.KeyPair;
import org.xrpl.xrpl4j.crypto.keys.Passphrase;
import org.xrpl.xrpl4j.crypto.keys.PrivateKey;
import org.xrpl.xrpl4j.crypto.keys.PublicKey;
import org.xrpl.xrpl4j.crypto.keys.Seed;
import org.xrpl.xrpl4j.crypto.keys.bc.BcKeyUtils;
import org.xrpl.xrpl4j.crypto.signing.Signature;
import org.xrpl.xrpl4j.model.transactions.Address;
import org.xrpl.xrpl4j.model.transactions.Payment;
import org.xrpl.xrpl4j.model.transactions.Signer;
import org.xrpl.xrpl4j.model.transactions.XrpCurrencyAmount;

import java.io.IOException;
import java.math.BigInteger;
import java.util.Arrays;
import java.util.Random;

/**
 * Known-answer and negative-rejection unit tests for the secp256k1 and Ed25519 sign and verify paths in
 * {@link BcSignatureService}. Both signing paths are deterministic (RFC 8032 for Ed25519, RFC 6979 nonces with a low-S
 * result for secp256k1), so any implementation signing the same message with the same key produces the same bytes.
 * The expected signatures are the values this library produces, cross-checked against two independent
 * implementations as described on the constants below.
 */
class BcSignatureServiceKnownAnswerTest {

  private static final UnsignedByteArray MESSAGE = UnsignedByteArray.of(
    BaseEncoding.base16().decode("00112233445566778899AABBCCDDEEFF")
  );

  private static final UnsignedByteArray TAMPERED_MESSAGE = UnsignedByteArray.of(
    BaseEncoding.base16().decode("00112233445566778899AABBCCDDEE00")
  );

  // Signatures over MESSAGE by TestConstants.ED_PRIVATE_KEY_HEX and TestConstants.EC_PRIVATE_KEY_HEX. Both were
  // reproduced byte-for-byte with xrpl-py 5.2.0 (xrpl.core.keypairs.sign) and ripple-keypairs 3.1.0 (sign), each
  // given the message bytes and the prefixed private key hex ("ED" + key for Ed25519, "00" + key for secp256k1).
  private static final String ED_SIGNATURE_HEX =
    "08853EBC6EB6781A203F72163CC9D47F72C69D9C134BD7D26D4FAC05D6D5D27B" +
      "08586F125997CAC00D9AF8D2BD52C4BED19D46690BC53636B75FB27E697F8604";

  private static final String EC_SIGNATURE_HEX =
    "3045022100B6E15DB54AAC73165BACA1DD90C97215AC578DFF12BFC9DDDB6B178A8544" +
      "368102203F61BEA0B3583D13291D9FCAE8746EF0AB53E178FB9771F52F1ABB7109D38734";

  private BcSignatureService signatureService;

  private PrivateKey edPrivateKey;
  private PrivateKey ecPrivateKey;

  private PublicKey wrongEdPublicKey;
  private PublicKey wrongEcPublicKey;

  @BeforeEach
  public void setUp() {
    this.signatureService = new BcSignatureService();

    this.edPrivateKey = getEdPrivateKey();
    this.ecPrivateKey = getEcPrivateKey();

    this.wrongEdPublicKey = Seed.ed25519SeedFromPassphrase(Passphrase.of("wrong")).deriveKeyPair().publicKey();
    this.wrongEcPublicKey = Seed.secp256k1SeedFromPassphrase(Passphrase.of("wrong")).deriveKeyPair().publicKey();
  }

  @Test
  void ed25519SignProducesKnownAnswerAndVerifies() {
    Signature signature = signatureService.edDsaSign(edPrivateKey, MESSAGE);

    assertThat(signature.value().hexValue()).isEqualTo(ED_SIGNATURE_HEX);
    assertThat(signatureService.edDsaVerify(ED_PUBLIC_KEY, MESSAGE, signature)).isTrue();
  }

  @Test
  void secp256k1SignProducesKnownAnswerAndVerifies() {
    Signature signature = signatureService.ecDsaSign(ecPrivateKey, MESSAGE);

    assertThat(signature.value().hexValue()).isEqualTo(EC_SIGNATURE_HEX);
    assertThat(signatureService.ecDsaVerify(EC_PUBLIC_KEY, MESSAGE, signature)).isTrue();
  }

  @Test
  void ed25519VerifyRejectsTamperedMessage() {
    Signature signature = signatureService.edDsaSign(edPrivateKey, MESSAGE);

    assertThat(signatureService.edDsaVerify(ED_PUBLIC_KEY, TAMPERED_MESSAGE, signature)).isFalse();
  }

  @Test
  void secp256k1VerifyRejectsTamperedMessage() {
    Signature signature = signatureService.ecDsaSign(ecPrivateKey, MESSAGE);

    assertThat(signatureService.ecDsaVerify(EC_PUBLIC_KEY, TAMPERED_MESSAGE, signature)).isFalse();
  }

  @Test
  void ed25519VerifyRejectsWrongPublicKey() {
    Signature signature = signatureService.edDsaSign(edPrivateKey, MESSAGE);

    assertThat(signatureService.edDsaVerify(wrongEdPublicKey, MESSAGE, signature)).isFalse();
  }

  @Test
  void secp256k1VerifyRejectsWrongPublicKey() {
    Signature signature = signatureService.ecDsaSign(ecPrivateKey, MESSAGE);

    assertThat(signatureService.ecDsaVerify(wrongEcPublicKey, MESSAGE, signature)).isFalse();
  }

  @Test
  void ed25519VerifyRejectsMalformedSignature() {
    Signature malformedSignature = Signature.builder()
      .value(UnsignedByteArray.of(new byte[] {0x01, 0x02, 0x03}))
      .build();

    assertThat(signatureService.edDsaVerify(ED_PUBLIC_KEY, MESSAGE, malformedSignature)).isFalse();
  }

  @Test
  void secp256k1VerifyReturnsFalseForNonIntegerSequence() {
    Signature malformedSignature = Signature.builder()
      .value(UnsignedByteArray.of(BaseEncoding.base16().decode("30060101FF0101FF")))
      .build();

    assertThat(signatureService.ecDsaVerify(EC_PUBLIC_KEY, MESSAGE, malformedSignature)).isFalse();
  }

  @Test
  void secp256k1VerifyReturnsFalseForHighSTwin() throws IOException {
    Signature signature = signatureService.ecDsaSign(ecPrivateKey, MESSAGE);
    EcDsaSignature lowS = EcDsaSignature.fromDer(signature.value().toByteArray());
    BigInteger highS = BcKeyUtils.PARAMS.getN().subtract(lowS.s());

    // The high-S twin is mathematically valid, so only the canonicality check can reject it.
    ECDSASigner rawVerifier = new ECDSASigner();
    rawVerifier.init(false, BcKeyUtils.toEcPublicKeyParameters(EC_PUBLIC_KEY));
    assertThat(rawVerifier.verifySignature(HashingUtils.sha512Half(MESSAGE).toByteArray(), lowS.r(), highS))
      .isTrue();

    assertThat(signatureService.ecDsaVerify(EC_PUBLIC_KEY, MESSAGE, derSignature(lowS.r(), highS))).isFalse();
  }

  @ParameterizedTest
  @ValueSource(strings = {
    "", // empty
    "00", // end-of-contents tag
    "0500", // top-level NULL
    "0101FF", // top-level BOOLEAN
    "020101", // top-level INTEGER
    "3000", // empty SEQUENCE
    "3003020101", // SEQUENCE with one INTEGER
    "3009020101020101020101", // SEQUENCE with three INTEGERs
    "30060101FF0101FF", // SEQUENCE of two BOOLEANs
    "3006020101", // truncated: declared length exceeds the available bytes
    "30", // truncated: tag only
    "3006020100020101", // r is zero
    "3006020101020100", // s is zero
    "30060201FF020101", // r is negative
    "30060201010201FF", // s is negative
    "300702020001020101", // r is padded
    "300702010102020001", // s is padded
    "3006020101020101" + "00", // trailing byte after the SEQUENCE
    "308106020101020101", // long-form SEQUENCE length
    "30080281010102810101", // long-form INTEGER lengths
    "3080020101020101" + "0000", // indefinite-length SEQUENCE
    "23800301010000", // top-level indefinite-length BIT STRING with a malformed segment
    "2380030101000000", // the same, long enough to reach the parser
    "300823800301010000", // SEQUENCE holding an indefinite-length BIT STRING with a malformed segment
    // r equal to the group order
    "3026022100FFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFEBAAEDCE6AF48A03BBFD25E8CD0364141020101",
    // s equal to the group order
    "3026020101022100FFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFEBAAEDCE6AF48A03BBFD25E8CD0364141"
  })
  void secp256k1VerifyReturnsFalseForMalformedOrNonCanonicalSignature(String signatureHex) {
    assertThat(signatureService.ecDsaVerify(EC_PUBLIC_KEY, MESSAGE, signatureOfHex(signatureHex))).isFalse();
  }

  /**
   * Each of these re-encodes the valid signature's own {@code r} and {@code s} in a form that is not the single
   * canonical DER encoding. A lenient parser recovers the same {@code r} and {@code s} from every one of them, so
   * only a check of the encoding itself can reject them.
   */
  @ParameterizedTest
  @ValueSource(strings = {
    "TRAILING_BYTE", "LONG_FORM_LENGTH", "INDEFINITE_LENGTH", "THIRD_ELEMENT", "R_WITHOUT_LEADING_ZERO",
    "R_WITH_EXTRA_LEADING_ZERO"
  })
  void secp256k1VerifyReturnsFalseForAlternateEncodingOfValidSignature(String encoding) {
    // EC_SIGNATURE_HEX is 30 45 | 02 21 00 <r: 32 bytes, high bit set> | 02 20 <s: 32 bytes>.
    final String body = EC_SIGNATURE_HEX.substring(4);
    final String unpaddedR = EC_SIGNATURE_HEX.substring(10, 74);
    final String encodedS = EC_SIGNATURE_HEX.substring(74);

    final String alternateHex;
    switch (encoding) {
      case "TRAILING_BYTE":
        alternateHex = EC_SIGNATURE_HEX + "00";
        break;
      case "LONG_FORM_LENGTH":
        alternateHex = "308145" + body;
        break;
      case "INDEFINITE_LENGTH":
        alternateHex = "3080" + body + "0000";
        break;
      case "THIRD_ELEMENT":
        alternateHex = "3048" + body + "020101";
        break;
      case "R_WITHOUT_LEADING_ZERO":
        // Without its leading zero byte, r is a negative INTEGER.
        alternateHex = "3044" + "0220" + unpaddedR + encodedS;
        break;
      case "R_WITH_EXTRA_LEADING_ZERO":
        alternateHex = "3046" + "02220000" + unpaddedR + encodedS;
        break;
      default:
        throw new IllegalArgumentException(encoding);
    }

    assertThat(signatureService.ecDsaVerify(EC_PUBLIC_KEY, MESSAGE, signatureOfHex(EC_SIGNATURE_HEX))).isTrue();
    assertThat(signatureService.ecDsaVerify(EC_PUBLIC_KEY, MESSAGE, signatureOfHex(alternateHex))).isFalse();
  }

  @Test
  void secp256k1VerifyReturnsFalseForDeeplyNestedSignature() {
    // 100,000 nested indefinite-length SEQUENCEs: far longer than any canonical signature, and the kind of input
    // that is expensive for a recursive parser.
    final byte[] nested = new byte[200_000];
    for (int i = 0; i < nested.length; i += 2) {
      nested[i] = 0x30;
      nested[i + 1] = (byte) 0x80;
    }

    assertThat(signatureService.ecDsaVerify(EC_PUBLIC_KEY, MESSAGE, signatureOf(nested))).isFalse();
  }

  @Test
  void secp256k1VerifyReturnsFalseForAlteredR() throws IOException {
    EcDsaSignature valid = EcDsaSignature.fromDer(BaseEncoding.base16().decode(EC_SIGNATURE_HEX));

    // r + 1 is still below the group order and s is untouched, so the altered signature is canonical.
    Signature altered = derSignature(valid.r().add(BigInteger.ONE), valid.s());

    assertThat(signatureService.ecDsaVerify(EC_PUBLIC_KEY, MESSAGE, altered)).isFalse();
  }

  @Test
  void secp256k1VerifyReturnsFalseForAlteredS() throws IOException {
    EcDsaSignature valid = EcDsaSignature.fromDer(BaseEncoding.base16().decode(EC_SIGNATURE_HEX));

    // s - 1 is still in the low half of the group order, so the altered signature is canonical.
    Signature altered = derSignature(valid.r(), valid.s().subtract(BigInteger.ONE));

    assertThat(signatureService.ecDsaVerify(EC_PUBLIC_KEY, MESSAGE, altered)).isFalse();
  }

  @Test
  void secp256k1VerifyNeverThrowsForArbitraryBytes() {
    // BcSignatureService logs each rejection at debug, which would add a line per iteration to the build output.
    final ch.qos.logback.classic.Logger serviceLogger =
      (ch.qos.logback.classic.Logger) LoggerFactory.getLogger(BcSignatureService.class);
    final Level originalLevel = serviceLogger.getLevel();
    serviceLogger.setLevel(Level.INFO);
    try {
      assertVerifyNeverThrowsForArbitraryBytes();
    } finally {
      serviceLogger.setLevel(originalLevel);
    }
  }

  private void assertVerifyNeverThrowsForArbitraryBytes() {
    final byte[] valid = BaseEncoding.base16().decode(EC_SIGNATURE_HEX);
    final Random random = new Random(895);

    for (int i = 0; i < 30_000; i++) {
      final byte[] candidate;
      if (i % 3 == 0) {
        // Random bytes behind a SEQUENCE tag, so that the parser gets past the first byte.
        candidate = new byte[random.nextInt(80)];
        random.nextBytes(candidate);
        if (candidate.length > 0) {
          candidate[0] = 0x30;
        }
      } else if (i % 3 == 1) {
        // A SEQUENCE of acceptable length with a correct length byte, filled mostly with ASN.1 tag and length
        // bytes (constructed and indefinite-length forms included), so that the parser descends into the content.
        final byte[] structural = {0x02, 0x03, 0x04, 0x23, 0x24, 0x30, 0x31, (byte) 0x80, (byte) 0x81, 0x00, 0x01};
        candidate = new byte[8 + random.nextInt(65)];
        for (int j = 0; j < candidate.length; j++) {
          if (random.nextInt(4) == 0) {
            candidate[j] = (byte) random.nextInt(256);
          } else {
            candidate[j] = structural[random.nextInt(structural.length)];
          }
        }
        candidate[0] = 0x30;
        candidate[1] = (byte) (candidate.length - 2);
      } else {
        // The valid signature with one to three bytes replaced.
        candidate = valid.clone();
        final int replacements = 1 + random.nextInt(3);
        for (int j = 0; j < replacements; j++) {
          candidate[random.nextInt(candidate.length)] = (byte) random.nextInt(256);
        }
      }

      assertThat(signatureService.ecDsaVerify(EC_PUBLIC_KEY, MESSAGE, signatureOf(candidate)))
        .as("signature %s", BaseEncoding.base16().encode(candidate))
        .isEqualTo(Arrays.equals(candidate, valid));
    }
  }

  @Test
  void ed25519VerifyReturnsFalseForEveryFlippedBit() {
    final byte[] valid = BaseEncoding.base16().decode(ED_SIGNATURE_HEX);

    for (int bit = 0; bit < valid.length * 8; bit++) {
      final byte[] flipped = valid.clone();
      flipped[bit / 8] ^= (byte) (1 << (bit % 8));

      assertThat(signatureService.edDsaVerify(ED_PUBLIC_KEY, MESSAGE, signatureOf(flipped)))
        .as("bit %s", bit)
        .isFalse();
    }
  }

  @ParameterizedTest
  @ValueSource(ints = {0, 1, 32, 63, 65, 128})
  void ed25519VerifyReturnsFalseForWrongLengthSignature(int length) {
    // Keep the leading bytes of the valid signature, so that only the length is wrong.
    final byte[] valid = BaseEncoding.base16().decode(ED_SIGNATURE_HEX);

    assertThat(signatureService.edDsaVerify(ED_PUBLIC_KEY, MESSAGE, signatureOf(Arrays.copyOf(valid, length))))
      .isFalse();
  }

  @Test
  void ed25519VerifyReturnsFalseForNonCanonicalS() {
    // S + L satisfies the same verification equation as S, so only a range check on S can reject it.
    final byte[] valid = BaseEncoding.base16().decode(ED_SIGNATURE_HEX);
    final BigInteger groupOrder = BigInteger.ONE.shiftLeft(252)
      .add(new BigInteger("27742317777372353535851937790883648493"));
    final BigInteger shiftedS = new BigInteger(1, reverse(Arrays.copyOfRange(valid, 32, 64))).add(groupOrder);
    assertThat(shiftedS.bitLength()).isLessThanOrEqualTo(256);

    // S is little-endian in the signature.
    final byte[] bigEndianS = shiftedS.toByteArray();
    final byte[] nonCanonical = Arrays.copyOf(valid, 64);
    Arrays.fill(nonCanonical, 32, 64, (byte) 0);
    for (int i = 0; i < 32 && i < bigEndianS.length; i++) {
      nonCanonical[32 + i] = bigEndianS[bigEndianS.length - 1 - i];
    }

    assertThat(signatureService.edDsaVerify(ED_PUBLIC_KEY, MESSAGE, signatureOf(nonCanonical))).isFalse();
  }

  @ParameterizedTest
  @ValueSource(strings = {"HIGH_S", "0500", "3003020101", ""})
  void verifyMultiSignedCountsOnlyValidSignersWhenOneSignatureIsInvalid(String badSignature) throws IOException {
    final Payment payment = Payment.builder()
      .account(Address.of("rwGWYtRR6jJJJq7FKQg74YwtkiPyUqJ466"))
      .destination(Address.of("rD8ATvjj9mfnFuYYTGRNb9DygnJW9JNN1C"))
      .amount(XrpCurrencyAmount.ofDrops(12345))
      .fee(XrpCurrencyAmount.ofDrops(30))
      .sequence(UnsignedInteger.ONE)
      .build();

    final KeyPair alice = Seed.secp256k1SeedFromPassphrase(Passphrase.of("alice")).deriveKeyPair();
    final KeyPair bob = Seed.ed25519SeedFromPassphrase(Passphrase.of("bob")).deriveKeyPair();
    final KeyPair carol = Seed.secp256k1SeedFromPassphrase(Passphrase.of("carol")).deriveKeyPair();

    final Signer aliceSigner = signer(alice, signatureService.multiSign(alice.privateKey(), payment));
    final Signer bobSigner = signer(bob, signatureService.multiSign(bob.privateKey(), payment));

    final Signature carolSignature;
    if (badSignature.equals("HIGH_S")) {
      final EcDsaSignature valid = EcDsaSignature.fromDer(
        signatureService.multiSign(carol.privateKey(), payment).value().toByteArray()
      );
      carolSignature = derSignature(valid.r(), BcKeyUtils.PARAMS.getN().subtract(valid.s()));
    } else {
      carolSignature = signatureOfHex(badSignature);
    }
    final Signer carolSigner = signer(carol, carolSignature);

    // Two valid signatures meet a quorum of two, whatever the third signer supplied and wherever it sits in the set.
    assertThat(signatureService.verifyMultiSigned(
      Sets.newLinkedHashSet(Arrays.asList(aliceSigner, bobSigner, carolSigner)), payment, 2
    )).isTrue();
    assertThat(signatureService.verifyMultiSigned(
      Sets.newLinkedHashSet(Arrays.asList(carolSigner, aliceSigner, bobSigner)), payment, 2
    )).isTrue();

    // One valid signature does not.
    assertThat(signatureService.verifyMultiSigned(
      Sets.newLinkedHashSet(Arrays.asList(aliceSigner, carolSigner)), payment, 2
    )).isFalse();
    assertThat(signatureService.verifyMultiSigned(
      Sets.newLinkedHashSet(Arrays.asList(aliceSigner, bobSigner, carolSigner)), payment, 3
    )).isFalse();

    // The single-signer check reports the bad signature as invalid.
    assertThat(signatureService.verify(carolSigner, payment)).isFalse();
  }

  private static Signer signer(KeyPair keyPair, Signature signature) {
    return Signer.builder()
      .signingPublicKey(keyPair.publicKey())
      .transactionSignature(signature)
      .build();
  }

  private static Signature signatureOf(byte[] bytes) {
    return Signature.builder().value(UnsignedByteArray.of(bytes)).build();
  }

  private static Signature signatureOfHex(String hex) {
    return signatureOf(BaseEncoding.base16().decode(hex));
  }

  private static Signature derSignature(BigInteger sigR, BigInteger sigS) throws IOException {
    return signatureOf(
      new DERSequence(new ASN1Encodable[] {new ASN1Integer(sigR), new ASN1Integer(sigS)}).getEncoded()
    );
  }

  private static byte[] reverse(byte[] bytes) {
    final byte[] reversed = new byte[bytes.length];
    for (int i = 0; i < bytes.length; i++) {
      reversed[i] = bytes[bytes.length - 1 - i];
    }
    return reversed;
  }

  @Test
  void ed25519KeyDerivationRoundTrip() {
    KeyPair keyPair = Seed.ed25519SeedFromPassphrase(Passphrase.of("hello")).deriveKeyPair();

    assertThat(keyPair.publicKey()).isEqualTo(ED_PUBLIC_KEY);
    assertThat(signatureService.derivePublicKey(keyPair.privateKey())).isEqualTo(keyPair.publicKey());
  }

  @Test
  void secp256k1KeyDerivationRoundTrip() {
    KeyPair keyPair = Seed.secp256k1SeedFromPassphrase(Passphrase.of("hello")).deriveKeyPair();

    assertThat(keyPair.publicKey()).isEqualTo(EC_PUBLIC_KEY);
    assertThat(signatureService.derivePublicKey(keyPair.privateKey())).isEqualTo(keyPair.publicKey());
  }
}
