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

import org.bouncycastle.crypto.digests.SHA256Digest;
import org.bouncycastle.crypto.params.ECPrivateKeyParameters;
import org.bouncycastle.crypto.params.ECPublicKeyParameters;
import org.bouncycastle.crypto.params.Ed25519PrivateKeyParameters;
import org.bouncycastle.crypto.params.Ed25519PublicKeyParameters;
import org.bouncycastle.crypto.signers.ECDSASigner;
import org.bouncycastle.crypto.signers.Ed25519Signer;
import org.bouncycastle.crypto.signers.HMacDSAKCalculator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.xrpl.xrpl4j.codec.addresses.UnsignedByteArray;
import org.xrpl.xrpl4j.codec.binary.XrplBinaryCodec;
import org.xrpl.xrpl4j.crypto.HashingUtils;
import org.xrpl.xrpl4j.crypto.keys.PrivateKey;
import org.xrpl.xrpl4j.crypto.keys.PrivateKeyReference;
import org.xrpl.xrpl4j.crypto.keys.PublicKey;
import org.xrpl.xrpl4j.crypto.keys.bc.BcKeyUtils;
import org.xrpl.xrpl4j.crypto.signing.AbstractSignatureService;
import org.xrpl.xrpl4j.crypto.signing.Signature;
import org.xrpl.xrpl4j.crypto.signing.SignatureService;
import org.xrpl.xrpl4j.crypto.signing.SignatureUtils;
import org.xrpl.xrpl4j.model.jackson.ObjectMapperFactory;

import java.math.BigInteger;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * <p>A {@link SignatureService} that uses BouncyCastle internally to sign with an in-memory instance of
 * {@link PrivateKey}.</p>
 *
 * <p>WARNING: This implementation utilizes in-memory private-key material. Consider instead using a
 * {@link SignatureService} that uses instance of {@link PrivateKeyReference} for improved security.</p>
 *
 * @see "https://www.bouncycastle.org/java.html"
 * @see "https://www.bouncycastle.org/fips-java/BCFipsIn100.pdf"
 */
public class BcSignatureService extends AbstractSignatureService<PrivateKey> implements SignatureService<PrivateKey> {

  private static final Logger logger = LoggerFactory.getLogger(BcSignatureService.class);

  private final Supplier<Ed25519Signer> ed25519SignerSupplier;
  private final Supplier<ECDSASigner> ecdsaSignerSupplier;

  /**
   * Required-args Constructor for use in development mode.
   */
  public BcSignatureService() {
    this(
      new SignatureUtils(ObjectMapperFactory.create(), XrplBinaryCodec.getInstance()),
      Ed25519Signer::new,
      () -> new ECDSASigner(new HMacDSAKCalculator(new SHA256Digest()))
    );
  }

  /**
   * Required-args Constructor.
   *
   * @param signatureUtils An {@link SignatureUtils}.
   * @param ed25519Signer  An {@link Ed25519Signer}.
   * @param ecdsaSigner    An {@link ECDSASigner}.
   *
   * @deprecated Prefer {@link #BcSignatureService(SignatureUtils, Supplier, Supplier)}. BouncyCastle signers hold a
   *   reference to the last key they were initialized with, so the signers supplied here keep the most recently used
   *   private key reachable for as long as this service is, even after the caller destroys its {@link PrivateKey}.
   */
  @Deprecated
  public BcSignatureService(
    final SignatureUtils signatureUtils,
    final Ed25519Signer ed25519Signer,
    final ECDSASigner ecdsaSigner
  ) {
    super(signatureUtils);
    Objects.requireNonNull(ed25519Signer);
    Objects.requireNonNull(ecdsaSigner);
    this.ed25519SignerSupplier = () -> ed25519Signer;
    this.ecdsaSignerSupplier = () -> ecdsaSigner;
  }

  /**
   * Required-args Constructor.
   *
   * @param signatureUtils        An {@link SignatureUtils}.
   * @param ed25519SignerSupplier A {@link Supplier} that is invoked once per sign or verify operation. It should
   *                              return a new {@link Ed25519Signer} each time, because a signer holds a reference to
   *                              the last key it was initialized with.
   * @param ecdsaSignerSupplier   A {@link Supplier} that is invoked once per sign or verify operation. It should
   *                              return a new {@link ECDSASigner} each time, because a signer holds a reference to
   *                              the last key it was initialized with.
   */
  public BcSignatureService(
    final SignatureUtils signatureUtils,
    final Supplier<Ed25519Signer> ed25519SignerSupplier,
    final Supplier<ECDSASigner> ecdsaSignerSupplier
  ) {
    super(signatureUtils);
    this.ed25519SignerSupplier = Objects.requireNonNull(ed25519SignerSupplier);
    this.ecdsaSignerSupplier = Objects.requireNonNull(ecdsaSignerSupplier);
  }

  @Override
  protected synchronized Signature edDsaSign(
    final PrivateKey privateKey, final UnsignedByteArray signableTransactionBytes
  ) {
    Objects.requireNonNull(privateKey);
    Objects.requireNonNull(signableTransactionBytes);

    // Obtain a signer for this operation only: BouncyCastle signers hold a reference to the key they were initialized
    // with, so a signer that outlives this call would keep the private key reachable.
    final Ed25519Signer ed25519Signer = ed25519SignerSupplier.get();
    final Ed25519PrivateKeyParameters privateKeyParameters = BcKeyUtils.toEd25519PrivateKeyParams(privateKey);

    final byte[] signableBytes = signableTransactionBytes.toByteArray();

    ed25519Signer.reset();
    ed25519Signer.init(true, privateKeyParameters);
    ed25519Signer.update(signableBytes, 0, signableBytes.length);

    final UnsignedByteArray sigBytes = UnsignedByteArray.of(ed25519Signer.generateSignature());
    return Signature.builder()
      .value(sigBytes)
      .build();

    // Note: Ed25519PrivateKeyParameters does not provide a destroy function, so its copy of the key cannot be zeroed.
    // It becomes eligible for GC once this function exits, provided the signer above is not retained.
  }

  @SuppressWarnings("checkstyle:LocalVariableName")
  @Override
  protected synchronized Signature ecDsaSign(final PrivateKey privateKey, final UnsignedByteArray transactionBytes) {
    Objects.requireNonNull(privateKey);
    Objects.requireNonNull(transactionBytes);

    final UnsignedByteArray messageHash = HashingUtils.sha512Half(transactionBytes);

    final ECPrivateKeyParameters ecPrivateKeyParams = BcKeyUtils.toEcPrivateKeyParams(privateKey);

    // See the note in `edDsaSign` for why the signer is obtained per operation.
    final ECDSASigner ecdsaSigner = ecdsaSignerSupplier.get();
    ecdsaSigner.init(true, ecPrivateKeyParams);
    final BigInteger[] signatures = ecdsaSigner.generateSignature(messageHash.toByteArray());
    final BigInteger r = signatures[0];
    BigInteger s = signatures[1];
    final BigInteger otherS = BcKeyUtils.PARAMS.getN().subtract(s);
    if (s.compareTo(otherS) > 0) {
      s = otherS;
    }

    final EcDsaSignature sig = EcDsaSignature.builder()
      .r(r)
      .s(s)
      .build();

    UnsignedByteArray sigBytes = sig.der();
    return Signature.builder()
      .value(sigBytes)
      .build();
  }

  @Override
  protected synchronized boolean edDsaVerify(
    final PublicKey publicKey, final UnsignedByteArray transactionBytes, final Signature signature
  ) {
    Objects.requireNonNull(publicKey);
    Objects.requireNonNull(transactionBytes);
    Objects.requireNonNull(signature);

    final Ed25519PublicKeyParameters bcPublicKey = BcKeyUtils.toEd25519PublicKeyParameters(publicKey);

    final Ed25519Signer ed25519Signer = ed25519SignerSupplier.get();
    ed25519Signer.reset();
    ed25519Signer.init(false, bcPublicKey);
    ed25519Signer.update(transactionBytes.toByteArray(), 0, transactionBytes.length());

    return ed25519Signer.verifySignature(signature.value().toByteArray());
  }


  @Override
  protected synchronized boolean ecDsaVerify(
    final PublicKey publicKey, final UnsignedByteArray transactionBytes, final Signature signature
  ) {
    Objects.requireNonNull(publicKey);
    Objects.requireNonNull(transactionBytes);
    Objects.requireNonNull(signature);

    final ECPublicKeyParameters bcPublicKey = BcKeyUtils.toEcPublicKeyParameters(publicKey);
    UnsignedByteArray messageHash = HashingUtils.sha512Half(transactionBytes);
    final EcDsaSignature sig;
    try {
      sig = EcDsaSignature.fromDer(signature.value().toByteArray());
    } catch (IllegalArgumentException e) {
      // Malformed or non-canonical signature bytes are an invalid signature, not an error. The signature may come
      // from an untrusted source, so log at debug, and log only the reason: no stack trace and no signature bytes.
      // When the bytes are not DER at all, the cause is BouncyCastle's own exception, which says what was wrong.
      // Its toString() is used because some of those exceptions (such as EOFException) carry no message.
      if (e.getCause() != null) {
        logger.debug("Rejecting secp256k1 signature: {} Cause: {}", e.getMessage(), e.getCause().toString());
      } else {
        logger.debug("Rejecting secp256k1 signature: {}", e.getMessage());
      }
      return false;
    }

    final ECDSASigner ecdsaSigner = ecdsaSignerSupplier.get();
    ecdsaSigner.init(false, bcPublicKey);
    return ecdsaSigner.verifySignature(messageHash.toByteArray(), sig.r(), sig.s());
  }

  @Override
  public PublicKey derivePublicKey(final PrivateKey privateKey) {
    Objects.requireNonNull(privateKey);
    return BcKeyUtils.toPublicKey(privateKey);
  }

}
