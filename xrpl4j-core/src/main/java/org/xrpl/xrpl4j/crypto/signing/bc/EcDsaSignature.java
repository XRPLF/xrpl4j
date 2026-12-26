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

import com.google.common.base.Preconditions;
import org.bouncycastle.asn1.ASN1Encodable;
import org.bouncycastle.asn1.ASN1InputStream;
import org.bouncycastle.asn1.ASN1Integer;
import org.bouncycastle.asn1.ASN1Primitive;
import org.bouncycastle.asn1.ASN1Sequence;
import org.bouncycastle.asn1.DERSequenceGenerator;
import org.immutables.value.Value;
import org.xrpl.xrpl4j.codec.addresses.UnsignedByteArray;
import org.xrpl.xrpl4j.crypto.keys.bc.BcKeyUtils;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigInteger;
import java.util.Arrays;
import java.util.Objects;

/**
 * A container for EcDSA signature content.
 */
@Value.Immutable
@SuppressWarnings( {"LocalVariableName", "MethodName"})
public interface EcDsaSignature {

  static ImmutableEcDsaSignature.Builder builder() {
    return ImmutableEcDsaSignature.builder();
  }

  /**
   * Create an {@link EcDsaSignature} from a DER encoded byte array signature.
   *
   * <p>The bytes must be the one canonical encoding of a signature, which is the same rule xrpld applies: a
   * definite-length SEQUENCE of exactly two minimally-encoded positive INTEGERs with nothing after it, where
   * {@code r} and {@code s} are below the secp256k1 group order and {@code s} is in the lower half of it. Any other
   * input is rejected, including an encoding from which a lenient parser would recover a valid {@code r} and
   * {@code s} (for example one with trailing bytes, a long-form length, or a padded or negative INTEGER).</p>
   *
   * @param bytes A DER encoded byte array containing a signature.
   *
   * @return An {@link EcDsaSignature}; never {@code null}.
   *
   * @throws IllegalArgumentException if {@code bytes} is not the canonical DER encoding of a signature.
   */
  static EcDsaSignature fromDer(byte[] bytes) {
    Objects.requireNonNull(bytes);

    // A canonical signature is 8 to 72 bytes. Checking this first also bounds how much the parser below is given.
    Preconditions.checkArgument(bytes.length >= 8 && bytes.length <= 72, "Signature is the wrong length.");

    final ASN1Primitive primitive;
    try (ASN1InputStream decoder = new ASN1InputStream(bytes)) {
      primitive = decoder.readObject();
    } catch (IOException | RuntimeException e) {
      // ASN1InputStream is a general BER parser. Besides IOException, it throws unchecked exceptions for some
      // malformed inputs (for example IllegalStateException for a bad segment in a constructed BIT STRING), and
      // which ones is not part of its contract. Nothing but the parse is inside this try block, so every failure
      // here means the same thing: the bytes are not DER.
      throw new IllegalArgumentException("Signature is not valid DER.", e);
    }

    Preconditions.checkArgument(primitive instanceof ASN1Sequence, "Signature is not a DER SEQUENCE.");
    final ASN1Sequence sequence = (ASN1Sequence) primitive;
    Preconditions.checkArgument(sequence.size() == 2, "Signature must contain exactly r and s.");
    final ASN1Encodable encodedR = sequence.getObjectAt(0);
    final ASN1Encodable encodedS = sequence.getObjectAt(1);
    Preconditions.checkArgument(
      encodedR instanceof ASN1Integer && encodedS instanceof ASN1Integer, "r or s have the wrong type."
    );

    // Throws IllegalArgumentException via isStrictlyCanonical() if r or s is out of range.
    final EcDsaSignature signature = EcDsaSignature.builder()
      .r(((ASN1Integer) encodedR).getValue())
      .s(((ASN1Integer) encodedS).getValue())
      .build();

    // The parser above accepts encodings that are not canonical DER (and ignores anything after the SEQUENCE), and
    // isStrictlyCanonical() only sees the re-encoded r and s. Comparing the re-encoding with the input closes that
    // gap: exactly one byte string encodes any given (r, s).
    Preconditions.checkArgument(
      Arrays.equals(signature.der().toByteArray(), bytes), "Signature is not canonically DER encoded."
    );
    return signature;
  }

  /**
   * Create an {@link EcDsaSignature} from {@code r} and {@code s}, replacing {@code s} with {@code n - s} when
   * {@code s} is in the upper half of the secp256k1 group order {@code n}, and otherwise using {@code s} unchanged.
   *
   * <p>Use this for a valid signature whose {@code s} may be in the upper half, for example one from an external
   * signer. Every other rule of {@link #isStrictlyCanonical()} still applies.</p>
   *
   * @param r The r component of the signature.
   * @param s The s component of the signature.
   *
   * @return An {@link EcDsaSignature} whose {@code s} is in the lower half of the group order; never {@code null}.
   *
   * @throws IllegalArgumentException if {@code r} or {@code s} is zero, negative, or not below the group order.
   */
  @SuppressWarnings("ParameterName")
  static EcDsaSignature canonicalize(final BigInteger r, final BigInteger s) {
    Objects.requireNonNull(r);
    Objects.requireNonNull(s);

    final BigInteger order = BcKeyUtils.PARAMS.getN();
    final BigInteger otherS = order.subtract(s);
    final BigInteger lowS = s.compareTo(order) < 0 && s.compareTo(otherS) > 0 ? otherS : s;

    return EcDsaSignature.builder()
      .r(r)
      .s(lowS)
      .build();
  }

  /**
   * The r component of this {@link EcDsaSignature}.
   *
   * @return A {@link BigInteger} denoting the r component of this signature.
   */
  BigInteger r();

  /**
   * The s component of this {@link EcDsaSignature}.
   *
   * @return A {@link BigInteger} denoting the r component of this signature.
   */
  BigInteger s();

  /**
   * Encode this {@link EcDsaSignature} to the ASN.1 DER format.
   *
   * @return An {@link UnsignedByteArray} containing the bytes of the encoded signature.
   */
  @Value.Derived
  default UnsignedByteArray der() {
    // Usually 70-72 bytes.
    ByteArrayOutputStream bos = new ByteArrayOutputStream(72);
    try {
      DERSequenceGenerator seq = new DERSequenceGenerator(bos);
      seq.addObject(new ASN1Integer(r()));
      seq.addObject(new ASN1Integer(s()));
      seq.close();
      return UnsignedByteArray.of(bos.toByteArray());
    } catch (IOException e) {
      throw new RuntimeException(e);
    }
  }

  /**
   * Make sure signature is canonical to protect against signature morphing attacks.
   *
   * <p>Signature should be:
   * {@code <30> <len> [ <02> <lenR> <R> ] [ <02> <lenS> <S> ]} where {@code 6 <= len <= 70} {@code  1 <= lenR <= 33}
   * {@code 1 <= lenS <= 33}
   * </p>
   */
  @Value.Check
  default void isStrictlyCanonical() {
    int sigLen = der().length();

    Preconditions.checkArgument(sigLen >= 8 && sigLen <= 72, "Signature is the wrong length.");
    Preconditions.checkArgument(
      (der().get(0).asInt() == 0x30) && (der().get(1).asInt() == (sigLen - 2)),
      "Signature has the wrong type or length prefix."
    );

    // Find R and check its length
    int rPos = 4;
    int rLen = der().get(rPos - 1).asInt();

    Preconditions.checkArgument(rLen >= 1 && rLen <= 33 && (rLen + 7) <= sigLen, "r is the wrong length.");

    // Find S and check its length
    int sPos = rLen + 6;
    int sLen = der().get(sPos - 1).asInt();
    Preconditions.checkArgument(sLen >= 1 && sLen <= 33 && (rLen + sLen + 6) == sigLen, "s is the wrong length.");

    Preconditions.checkArgument(
      der().get(rPos - 2).asInt() == 0x02 && der().get(sPos - 2).asInt() == 0x02,
      "r or s have the wrong type."
    );

    Preconditions.checkArgument((der().get(rPos).asInt() & 0x80) == 0, "r cannot be negative.");

    Preconditions.checkArgument(der().get(rPos).asInt() != 0 || rLen != 1, "r cannot be 0.");

    Preconditions.checkArgument(der().get(rPos).asInt() != 0 || (der().get(rPos + 1).asInt() & 0x80) != 0,
      "r cannot be padded.");

    Preconditions.checkArgument((der().get(sPos).asInt() & 0x80) == 0, "s cannot be negative.");

    Preconditions.checkArgument(der().get(sPos).asInt() != 0 || sLen != 1, "s cannot be 0.");

    Preconditions.checkArgument(
      der().get(sPos).asInt() != 0 || (der().get(sPos + 1).asInt() & 0x80) != 0,
      "s cannot be padded");

    byte[] rBytes = new byte[rLen];
    byte[] sBytes = new byte[sLen];

    System.arraycopy(der().toByteArray(), rPos, rBytes, 0, rLen);
    System.arraycopy(der().toByteArray(), sPos, sBytes, 0, sLen);

    BigInteger r = new BigInteger(1, rBytes);
    BigInteger s = new BigInteger(1, sBytes);

    BigInteger order = BcKeyUtils.PARAMS.getN();

    Preconditions.checkArgument(r.compareTo(order) <= -1 && s.compareTo(order) <= -1, "r or s greater than modulus");
    Preconditions.checkArgument(
      order.subtract(s).compareTo(s) > -1, "s is not in the lower half of the group order."
    );

  }
}
