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

import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.CaffeineSpec;
import com.github.benmanes.caffeine.cache.LoadingCache;
import com.google.common.annotations.VisibleForTesting;
import com.google.common.base.Preconditions;
import com.google.common.collect.Sets;
import com.google.common.hash.Hashing;
import org.bouncycastle.crypto.digests.SHA256Digest;
import org.bouncycastle.crypto.signers.ECDSASigner;
import org.bouncycastle.crypto.signers.Ed25519Signer;
import org.bouncycastle.crypto.signers.HMacDSAKCalculator;
import org.xrpl.xrpl4j.codec.addresses.KeyType;
import org.xrpl.xrpl4j.crypto.ServerSecret;
import org.xrpl.xrpl4j.crypto.ServerSecretSupplier;
import org.xrpl.xrpl4j.crypto.keys.KeyPair;
import org.xrpl.xrpl4j.crypto.keys.Passphrase;
import org.xrpl.xrpl4j.crypto.keys.PrivateKey;
import org.xrpl.xrpl4j.crypto.keys.PrivateKeyReference;
import org.xrpl.xrpl4j.crypto.keys.PublicKey;
import org.xrpl.xrpl4j.crypto.keys.Seed;
import org.xrpl.xrpl4j.crypto.keys.bc.BcKeyUtils;
import org.xrpl.xrpl4j.crypto.signing.Signature;
import org.xrpl.xrpl4j.crypto.signing.SignatureService;
import org.xrpl.xrpl4j.crypto.signing.SignatureUtils;
import org.xrpl.xrpl4j.crypto.signing.SingleSignedTransaction;
import org.xrpl.xrpl4j.model.client.channels.UnsignedClaim;
import org.xrpl.xrpl4j.model.transactions.Address;
import org.xrpl.xrpl4j.model.transactions.Batch;
import org.xrpl.xrpl4j.model.transactions.LoanSet;
import org.xrpl.xrpl4j.model.transactions.Signer;
import org.xrpl.xrpl4j.model.transactions.Transaction;

import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Objects;
import java.util.Set;

/**
 * An implementation of {@link SignatureService} that uses an in-memory secret value to deterministically create a seed
 * value that can then be used to generate XRPL private keys. This implementation keeps a cache of instances of
 * {@link SignatureService} that it delegates to based upon the {@link PrivateKeyReference} supplied on each call.
 *
 * <p>WARNING: This implementation stores private seed-generation material in-memory. Depending on your security
 * requirements, consider a different implementation of {@link SignatureService}.</p>
 */
public class BcDerivedKeySignatureService implements SignatureService<PrivateKeyReference> {

  private static final byte[] EMPTY_BYTE_ARRAY = new byte[0];

  private final LoadingCache<PrivateKeyReference, BcSingleKeyTransactionSigner> transactionSignerCache;

  private final ServerSecretSupplier serverSecretSupplier;

  // Used to convert each key identifier to bytes when deriving a seed.
  private final Charset keyIdentifierCharset;

  // Supplied to the loading cache on each create.
  private final BcSignatureService commonBcSignatureService;

  /**
   * Required-args Constructor.
   *
   * @param serverSecretSupplier A {@link ServerSecretSupplier} that can be used to generate seed values.
   */
  public BcDerivedKeySignatureService(final ServerSecretSupplier serverSecretSupplier) {
    this(
      serverSecretSupplier,
      CaffeineSpec.parse("maximumSize=10000,expireAfterWrite=30s")
    );
  }

  /**
   * Required-args Constructor that encodes each key identifier as UTF-8.
   *
   * @param serverSecretSupplier A {@link ServerSecretSupplier} that can be used to generate seed values.
   * @param caffeineSpec         A {@link CaffeineSpec} that can be initialized externally to configure the Caffeine
   *                             cache constructed by this service.
   */
  public BcDerivedKeySignatureService(
    final ServerSecretSupplier serverSecretSupplier,
    final CaffeineSpec caffeineSpec
  ) {
    this(serverSecretSupplier, caffeineSpec, StandardCharsets.UTF_8);
  }

  /**
   * Required-args Constructor that allows the charset used to encode each key identifier to be specified.
   *
   * <p>Prefer the constructors that default to UTF-8. This constructor exists for deployments that derived keys with a
   * version of this library that encoded key identifiers using the JVM's default charset, and that use identifiers
   * containing non-ASCII characters. Such a deployment only derives the same keys as before by supplying the default
   * charset of the JVM that originally derived them (for example, {@code Charset.forName("windows-1252")}).</p>
   *
   * @param serverSecretSupplier A {@link ServerSecretSupplier} that can be used to generate seed values.
   * @param caffeineSpec         A {@link CaffeineSpec} that can be initialized externally to configure the Caffeine
   *                             cache constructed by this service.
   * @param keyIdentifierCharset The {@link Charset} used to convert each
   *                             {@link PrivateKeyReference#keyIdentifier()} to bytes when deriving a seed. Changing
   *                             this value changes the keys derived for identifiers that the two charsets encode
   *                             differently. Signing with, or deriving a key for, an identifier that this charset
   *                             cannot encode throws an {@link IllegalArgumentException}.
   */
  public BcDerivedKeySignatureService(
    final ServerSecretSupplier serverSecretSupplier,
    final CaffeineSpec caffeineSpec,
    final Charset keyIdentifierCharset
  ) {
    this.keyIdentifierCharset = Objects.requireNonNull(keyIdentifierCharset);
    this.serverSecretSupplier = Objects.requireNonNull(serverSecretSupplier);
    this.transactionSignerCache = Caffeine.from(Objects.requireNonNull(caffeineSpec))
      .build(this::constructTransactionSigner);

    this.commonBcSignatureService = new BcSignatureService(
      SignatureUtils.getInstance(),
      Ed25519Signer::new,
      () -> new ECDSASigner(new HMacDSAKCalculator(new SHA256Digest()))
    );
  }

  @Override
  public PublicKey derivePublicKey(final PrivateKeyReference privateKeyable) {
    Objects.requireNonNull(privateKeyable);
    return this.getTransactionSigner(privateKeyable).getPublicKey();
  }

  @Override
  public <T extends Transaction> SingleSignedTransaction<T> sign(
    final PrivateKeyReference privateKeyReference, final T transaction
  ) {
    Objects.requireNonNull(privateKeyReference);
    Objects.requireNonNull(transaction);

    return this.getTransactionSigner(privateKeyReference).sign(transaction);
  }

  @Override
  public Signature sign(final PrivateKeyReference privateKeyReference, final UnsignedClaim unsignedClaim) {
    return getTransactionSigner(privateKeyReference).sign(unsignedClaim);
  }

  @Override
  public <T extends Transaction> Signature multiSign(
    final PrivateKeyReference privateKeyReference, final T transaction
  ) {
    Objects.requireNonNull(privateKeyReference);
    Objects.requireNonNull(transaction);
    return getTransactionSigner(privateKeyReference).multiSign(transaction);
  }

  @Override
  public Signature signInner(
    final PrivateKeyReference privateKeyable, final Batch batchTransaction, final Address batchSignerAddress
  ) {
    Objects.requireNonNull(privateKeyable);
    Objects.requireNonNull(batchTransaction);
    Objects.requireNonNull(batchSignerAddress);
    return getTransactionSigner(privateKeyable).signInner(batchTransaction, batchSignerAddress);
  }

  @Override
  public Signature multiSignInner(final PrivateKeyReference privateKeyable, final Batch batchTransaction,
    final Address batchSignerAddress) {
    Objects.requireNonNull(privateKeyable);
    Objects.requireNonNull(batchTransaction);
    Objects.requireNonNull(batchSignerAddress);
    return getTransactionSigner(privateKeyable).multiSignInner(batchTransaction, batchSignerAddress);
  }

  @Override
  public Signature counterpartySign(final PrivateKeyReference privateKeyReference, final LoanSet transaction) {
    Objects.requireNonNull(privateKeyReference);
    Objects.requireNonNull(transaction);
    return getTransactionSigner(privateKeyReference).counterpartySign(transaction);
  }

  @Override
  public Signature counterpartyMultiSign(final PrivateKeyReference privateKeyReference, final LoanSet transaction) {
    Objects.requireNonNull(privateKeyReference);
    Objects.requireNonNull(transaction);
    return getTransactionSigner(privateKeyReference).counterpartyMultiSign(transaction);
  }

  @Override
  public <T extends Transaction> Signature sponsorSign(
    final PrivateKeyReference privateKeyReference, final T transaction
  ) {
    Objects.requireNonNull(privateKeyReference);
    Objects.requireNonNull(transaction);
    return getTransactionSigner(privateKeyReference).sponsorSign(transaction);
  }

  @Override
  public <T extends Transaction> Signature sponsorMultiSign(
    final PrivateKeyReference privateKeyReference, final T transaction
  ) {
    Objects.requireNonNull(privateKeyReference);
    Objects.requireNonNull(transaction);
    return getTransactionSigner(privateKeyReference).sponsorMultiSign(transaction);
  }

  @Override
  public <T extends Transaction> Signer multiSignToSigner(PrivateKeyReference privateKeyable, T transaction) {
    return getTransactionSigner(privateKeyable).multiSignToSigner(transaction);
  }

  @Override
  public <T extends Transaction> boolean verify(
    final Signer signer, final T unsignedTransaction
  ) {
    Objects.requireNonNull(signer);
    Objects.requireNonNull(unsignedTransaction);

    return this.commonBcSignatureService.verify(signer, unsignedTransaction);
  }

  @Override
  public <T extends Transaction> boolean verifyMultiSigned(
    final Set<Signer> signerSet,
    final T unsignedTransaction,
    final int minSigners
  ) {
    Objects.requireNonNull(signerSet);
    Objects.requireNonNull(unsignedTransaction);
    Preconditions.checkArgument(minSigners > 0, "Valid multisigned transactions must have at least 1 signer");

    final long numValidSignatures = signerSet.stream()
      // Check signature against all public keys, hoping for a valid verification against one.
      .map(signer -> this.commonBcSignatureService.verifyMultiSigned(
          Sets.newHashSet(signer), unsignedTransaction, 1
        )
      )
      .filter($ -> $) // Only count it if it's 'true'
      .count();

    return numValidSignatures >= minSigners;
  }

  //////////////////
  // Private Helpers
  //////////////////

  /**
   * Construct a new {@link BcSingleKeyTransactionSigner} using the provided {@code privateKeyReference}.
   *
   * @param privateKeyReference A {@link PrivateKeyReference} with information about a private key.
   *
   * @return A {@link BcSingleKeyTransactionSigner}.
   */
  @VisibleForTesting
  final BcSingleKeyTransactionSigner constructTransactionSigner(final PrivateKeyReference privateKeyReference) {
    Objects.requireNonNull(privateKeyReference);

    final KeyPair keyPair;
    if (KeyType.ED25519 == privateKeyReference.keyType()) {
      final Seed seed = this.generateEd25519XrplSeed(privateKeyReference.keyIdentifier());
      keyPair = seed.deriveKeyPair();
    } else if (KeyType.SECP256K1 == privateKeyReference.keyType()) {
      final Seed seed = this.generateSecp256k1Seed(privateKeyReference.keyIdentifier());
      keyPair = seed.deriveKeyPair();
    } else {
      throw new IllegalArgumentException("Invalid KeyType: " + privateKeyReference.keyType());
    }

    return new BcSingleKeyTransactionSigner(keyPair.privateKey(), commonBcSignatureService);
  }

  /**
   * Deterministically generate a {@link Seed} based upon the supplied XRPL account identifier and a server-secret that
   * is loaded into memory.
   *
   * @param accountIdentifier A {@link String} that is combined with an in-memory server secret to deterministically
   *                          generate a seed for entropy. This value is encoded using the charset supplied to
   *                          this service (UTF-8 by default), never the JVM's default charset.
   *
   * @return A {@link Seed} that can be used to generate an XRPL public/private key pair.
   *
   * @see "https://xrpl.org/cryptographic-keys.html#key-derivation"
   */
  @VisibleForTesting
  final Seed generateEd25519XrplSeed(final String accountIdentifier) {
    Objects.requireNonNull(accountIdentifier);

    // Note: `serverSecretSupplier` is caller-owned and may return the same underlying ServerSecret instance (or the
    // same backing byte[]) on every invocation. This method therefore never calls `destroy()` on the object that
    // `serverSecretSupplier` returns -- doing so would permanently zero out a shared secret the very first time it's
    // used. Instead, this method extracts a private, local copy of the secret bytes (via `ServerSecret#value()`,
    // which itself returns a defensive copy) and zeroes only that local copy once it's no longer needed.
    final ServerSecret serverSecret = serverSecretSupplier.get();
    final byte[] serverSecretBytes = serverSecret.value();
    byte[] passphraseBytes = EMPTY_BYTE_ARRAY; // <-- to avoid an NPE in the "finally" block.
    try {
      passphraseBytes = Hashing.hmacSha512(
          serverSecretBytes // <-- This is equivalent to the `passphraseBytes` in the xrpl.org docs.
        )
        .hashBytes(encodeKeyIdentifier(accountIdentifier))
        .asBytes();
      return Seed.ed25519SeedFromPassphrase(Passphrase.of(passphraseBytes));
    } finally {
      // Zero-out all bytes in both local arrays so secret material exists in-memory for as little time as possible.
      Arrays.fill(serverSecretBytes, (byte) 0);
      Arrays.fill(passphraseBytes, (byte) 0);
    }
  }

  /**
   * Deterministically generate a {@link Seed} based upon the supplied XRPL account identifier and a server-secret that
   * is loaded into memory.
   *
   * @param accountIdentifier A {@link String} that is combined with an in-memory server secret to deterministically
   *                          generate a seed for entropy. This value is encoded using the charset supplied to
   *                          this service (UTF-8 by default), never the JVM's default charset.
   *
   * @return A {@link Seed} that can be used to generate an XRPL public/private key pair.
   *
   * @see "https://xrpl.org/cryptographic-keys.html#key-derivation"
   */
  @VisibleForTesting
  final Seed generateSecp256k1Seed(final String accountIdentifier) {
    Objects.requireNonNull(accountIdentifier);

    // Note: `serverSecretSupplier` is caller-owned and may return the same underlying ServerSecret instance (or the
    // same backing byte[]) on every invocation. This method therefore never calls `destroy()` on the object that
    // `serverSecretSupplier` returns -- doing so would permanently zero out a shared secret the very first time it's
    // used. Instead, this method extracts a private, local copy of the secret bytes (via `ServerSecret#value()`,
    // which itself returns a defensive copy) and zeroes only that local copy once it's no longer needed.
    final ServerSecret serverSecret = serverSecretSupplier.get();
    final byte[] serverSecretBytes = serverSecret.value();
    byte[] passphraseBytes = EMPTY_BYTE_ARRAY; // <-- to avoid an NPE in the "finally" block.
    try {
      passphraseBytes = Hashing.hmacSha512(
          serverSecretBytes // <-- This is equivalent to the `passphraseBytes` in the xrpl.org docs.
        )
        .hashBytes(encodeKeyIdentifier(accountIdentifier))
        .asBytes();
      return Seed.secp256k1SeedFromPassphrase(Passphrase.of(passphraseBytes));
    } finally {
      // Zero-out all bytes in both local arrays so secret material exists in-memory for as little time as possible.
      Arrays.fill(serverSecretBytes, (byte) 0);
      Arrays.fill(passphraseBytes, (byte) 0);
    }
  }

  /**
   * Convert a key identifier to bytes using this service's charset, rejecting any identifier that the charset cannot
   * represent exactly. {@link String#getBytes(Charset)} would instead replace each unencodable character with the
   * charset's replacement byte (usually {@code ?}), so that distinct identifiers would derive the same key.
   *
   * @param keyIdentifier A {@link String} to encode.
   *
   * @return A byte array containing the encoded identifier.
   *
   * @throws IllegalArgumentException if {@code keyIdentifier} cannot be encoded using this service's charset.
   */
  private byte[] encodeKeyIdentifier(final String keyIdentifier) {
    try {
      final ByteBuffer encoded = keyIdentifierCharset.newEncoder()
        .onMalformedInput(CodingErrorAction.REPORT)
        .onUnmappableCharacter(CodingErrorAction.REPORT)
        .encode(CharBuffer.wrap(keyIdentifier));
      final byte[] bytes = new byte[encoded.remaining()];
      encoded.get(bytes);
      return bytes;
    } catch (CharacterCodingException e) {
      // The identifier is deliberately left out of the message.
      throw new IllegalArgumentException(
        "keyIdentifier contains characters that cannot be encoded as " + keyIdentifierCharset.name(), e
      );
    }
  }

  /**
   * Helper method to return an instance of {@link BcSingleKeyTransactionSigner} or else throw an exception.
   *
   * @param privateKeyReference The {@link PrivateKeyReference} of the key to return.
   *
   * @return A {@link BcSingleKeyTransactionSigner}.
   */
  private BcSingleKeyTransactionSigner getTransactionSigner(final PrivateKeyReference privateKeyReference) {
    Objects.requireNonNull(privateKeyReference);

    // Try to load from the loading cache...
    return this.transactionSignerCache.get(privateKeyReference);
  }

  /**
   * <p>A transaction signer that uses BouncyCastle internally with a single private key.</p>
   *
   * <p>WARNING: This implementation utilizes in-memory private-key material. Consider using an alternative
   * implementation that relies upon {@link PrivateKeyReference} instead for improved security.</p>
   */
  private static class BcSingleKeyTransactionSigner {

    private final PrivateKey privateKey;
    private final BcSignatureService bcSignatureService;

    public BcSingleKeyTransactionSigner(final PrivateKey privateKey, final BcSignatureService bcSignatureService) {
      this.privateKey = Objects.requireNonNull(privateKey);
      this.bcSignatureService = Objects.requireNonNull(bcSignatureService);
    }

    public final <T extends Transaction> SingleSignedTransaction<T> sign(final T transaction) {
      return bcSignatureService.sign(this.privateKey, transaction);
    }

    public Signature sign(final UnsignedClaim unsignedClaim) {
      Objects.requireNonNull(unsignedClaim);
      return bcSignatureService.sign(this.privateKey, unsignedClaim);
    }

    public <T extends Transaction> Signature multiSign(final T transaction) {
      return bcSignatureService.multiSign(this.privateKey, transaction);
    }

    // @deprecated See comment in `TransactionSigner#multiSignToSigner`.
    @Deprecated
    public <T extends Transaction> Signer multiSignToSigner(T transaction) {
      return bcSignatureService.multiSignToSigner(this.privateKey, transaction);
    }

    public final Signature signInner(final Batch transaction, final Address batchSignerAddress) {
      return bcSignatureService.signInner(this.privateKey, transaction, batchSignerAddress);
    }

    public final Signature multiSignInner(final Batch transaction, final Address batchSignerAddress) {
      return bcSignatureService.multiSignInner(this.privateKey, transaction, batchSignerAddress);
    }

    public final Signature counterpartySign(final LoanSet transaction) {
      return bcSignatureService.counterpartySign(this.privateKey, transaction);
    }

    public final Signature counterpartyMultiSign(final LoanSet transaction) {
      return bcSignatureService.counterpartyMultiSign(this.privateKey, transaction);
    }

    public <T extends Transaction> Signature sponsorSign(final T transaction) {
      return bcSignatureService.sponsorSign(this.privateKey, transaction);
    }

    public <T extends Transaction> Signature sponsorMultiSign(final T transaction) {
      return bcSignatureService.sponsorMultiSign(this.privateKey, transaction);
    }

    public PublicKey getPublicKey() {
      return BcKeyUtils.toPublicKey(this.privateKey);
    }
  }

}
