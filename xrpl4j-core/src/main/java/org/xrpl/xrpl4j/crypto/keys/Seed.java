package org.xrpl.xrpl4j.crypto.keys;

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

import com.google.common.annotations.VisibleForTesting;
import com.google.common.base.Preconditions;
import com.google.common.collect.Lists;
import com.google.common.hash.Hashing;
import com.google.common.primitives.UnsignedInteger;
import org.bouncycastle.asn1.x9.X9ECParameters;
import org.bouncycastle.crypto.ec.CustomNamedCurves;
import org.bouncycastle.crypto.params.ECDomainParameters;
import org.bouncycastle.crypto.params.Ed25519PrivateKeyParameters;
import org.bouncycastle.crypto.params.Ed25519PublicKeyParameters;
import org.bouncycastle.math.ec.ECAlgorithms;
import org.bouncycastle.math.ec.ECPoint;
import org.xrpl.xrpl4j.codec.addresses.AddressBase58;
import org.xrpl.xrpl4j.codec.addresses.Base58;
import org.xrpl.xrpl4j.codec.addresses.Decoded;
import org.xrpl.xrpl4j.codec.addresses.KeyType;
import org.xrpl.xrpl4j.codec.addresses.SeedCodec;
import org.xrpl.xrpl4j.codec.addresses.UnsignedByteArray;
import org.xrpl.xrpl4j.codec.addresses.Version;
import org.xrpl.xrpl4j.codec.addresses.exceptions.DecodeException;
import org.xrpl.xrpl4j.crypto.HashingUtils;
import org.xrpl.xrpl4j.crypto.signing.bc.Secp256k1;

import java.math.BigInteger;
import java.util.Arrays;
import java.util.Objects;
import java.util.Optional;

/**
 * A compact value that is used to derive the actual private and public keys for an XRPL account.
 *
 * @see "https://xrpl.org/cryptographic-keys.html#seed"
 */
public interface Seed extends javax.security.auth.Destroyable {

  /**
   * The decoded details of this seed.
   *
   * @return An instance of {@link Decoded}.
   */
  Decoded decodedSeed();

  /**
   * Derive a public/private keypair from a Base58Check encoded 16 byte seed.
   *
   * @return The {@link KeyPair} derived from the seed.
   */
  KeyPair deriveKeyPair();

  /**
   * Construct an Ed25519-compatible {@link Seed} from the supplied {@link Passphrase}.
   *
   * @param passphrase A {@link Passphrase} to generate a seed from.
   *
   * @return A {@link Seed}.
   */
  static Seed ed25519SeedFromPassphrase(final Passphrase passphrase) {
    Objects.requireNonNull(passphrase);

    final byte[] entropyBytes = new byte[16];

    // 16 bytes of deterministic entropy.
    Hashing.sha512()
      .hashBytes(passphrase.value())
      .writeBytesTo(entropyBytes, 0, 16);

    return ed25519SeedFromEntropy(Entropy.of(entropyBytes));
  }

  /**
   * Construct an secp256k1-compatible {@link Seed} from the supplied {@link Passphrase}.
   *
   * @param passphrase A {@link Passphrase} to generate a seed from.
   *
   * @return A {@link Seed}.
   */
  static Seed secp256k1SeedFromPassphrase(final Passphrase passphrase) {
    Objects.requireNonNull(passphrase);

    final byte[] entropyBytes = new byte[16];

    // 16 bytes of deterministic entropy.
    Hashing.sha512()
      .hashBytes(passphrase.value())
      .writeBytesTo(entropyBytes, 0, 16);

    return secp256k1SeedFromEntropy(Entropy.of(entropyBytes));
  }

  /**
   * Construct an ElGamal secp256k1-compatible {@link Seed} from the supplied {@link Passphrase}.
   *
   * @param passphrase A {@link Passphrase} to generate a seed from.
   *
   * @return A {@link Seed}.
   */
  static Seed elGamalSecp256k1SeedFromPassphrase(final Passphrase passphrase) {
    Objects.requireNonNull(passphrase);

    final byte[] entropyBytes = new byte[32];
    try {
      // 32 bytes of deterministic entropy.
      Hashing.sha512()
        .hashBytes(passphrase.value())
        .writeBytesTo(entropyBytes, 0, 32);

      return elGamalSecp256k1SeedFromEntropy(Entropy.of(entropyBytes));
    } finally {
      Arrays.fill(entropyBytes, (byte) 0);
    }
  }

  /**
   * Construct an Ed25519-compatible {@link Seed} using a random {@link Entropy} instance. This random {@link Entropy}
   * is created using {@link Entropy#newInstance()}.
   *
   * @return A {@link Seed}.
   */
  static Seed ed25519Seed() {
    return ed25519SeedFromEntropy(Entropy.newInstance());
  }

  /**
   * Construct an Ed25519-compatible {@link Seed} from the supplied {@link Entropy}.
   *
   * @param entropy A {@link Entropy} to generate a {@link Seed} from.
   *
   * @return A {@link Seed}.
   */
  static Seed ed25519SeedFromEntropy(final Entropy entropy) {
    Objects.requireNonNull(entropy);
    Preconditions.checkArgument(entropy.value().length() == 16, "Entropy must be 16 bytes long.");

    final String base58EncodedSeed = AddressBase58.encode(
      entropy.value(),
      Lists.newArrayList(Version.ED25519_SEED),
      UnsignedInteger.valueOf(entropy.value().length())
    );

    return new DefaultSeed(UnsignedByteArray.of(AddressBase58.decode(base58EncodedSeed)));
  }

  /**
   * Construct a secp256k1-compatible {@link Seed} using a random {@link Entropy} instance. This random {@link Entropy}
   * is created using {@link Entropy#newInstance()}.
   *
   * @return A {@link Seed}.
   */
  static Seed secp256k1Seed() {
    return secp256k1SeedFromEntropy(Entropy.newInstance());
  }

  /**
   * Construct a secp256k1-compatible {@link Seed} from the supplied {@link Entropy}.
   *
   * @param entropy A {@link Entropy} to generate a {@link Seed} from.
   *
   * @return A {@link Seed}.
   */
  static Seed secp256k1SeedFromEntropy(final Entropy entropy) {
    Objects.requireNonNull(entropy);
    Preconditions.checkArgument(entropy.value().length() == 16, "Entropy must be 16 bytes long.");

    final String base58EncodedSeed = AddressBase58.encode(
      entropy.value(),
      Lists.newArrayList(Version.FAMILY_SEED),
      UnsignedInteger.valueOf(entropy.value().length())
    );

    return new DefaultSeed(UnsignedByteArray.of(Base58.decode(base58EncodedSeed)));
  }

  /**
   * Construct a secp256k1-compatible {@link Seed} for ElGamal use from 32 bytes of random {@link Entropy} (created via
   * {@link Entropy#newInstance(int)}).
   *
   * <p>The seed is the raw entropy; it is not reduced to a scalar here. A valid secp256k1 scalar
   * (1 ≤ scalar &lt; curve order n) is produced later during key-pair derivation — see the rejection-sampling loop in
   * {@code deriveScalar}, which hashes the seed and retries until the result is in range. The odds that 32 random bytes
   * fall outside {@code [0, n)} are negligible (~2<sup>-128</sup>), and that case is handled downstream regardless.</p>
   *
   * @return A {@link Seed}.
   */
  static Seed elGamalSecp256k1Seed() {
    return elGamalSecp256k1SeedFromEntropy(Entropy.newInstance(32));
  }

  /**
   * Construct a secp256k1-compatible {@link Seed} from the supplied {@link Entropy} of 32 bytes.
   *
   * @param entropy A {@link Entropy} to generate a {@link Seed} from.
   *
   * @return A {@link Seed}.
   */
  static Seed elGamalSecp256k1SeedFromEntropy(final Entropy entropy) {
    Objects.requireNonNull(entropy);
    Preconditions.checkArgument(entropy.value().length() == 32, "Entropy must be 32 bytes long.");

    final String base58EncodedSeed = AddressBase58.encode(
      entropy.value(),
      Lists.newArrayList(Version.FAMILY_SEED),
      UnsignedInteger.valueOf(entropy.value().length())
    );

    return new DefaultSeed(UnsignedByteArray.of(Base58.decode(base58EncodedSeed)));
  }

  /**
   * Construct a {@link Seed} from the supplied {@code base58EncodedSecret}. Values for this function are most commonly
   * found from an XRP Faucet, for example for the XRP devnet or testnet. On the xrpl.org documentation page, this value
   * is often referred to as an account "secret", but it is actually just a base58-encoded string that contains an
   * encoded 16-bytes of entropy, in addition to other binary padding and identification data.
   *
   * @param base58EncodedSecret A base58-encoded {@link String} that represents an encoded seed.
   *
   * @return A {@link Seed}.
   *
   * @see "https://xrpl.org/xrp-testnet-faucet.html"
   */
  static Seed fromBase58EncodedSecret(final Base58EncodedSecret base58EncodedSecret) {
    Objects.requireNonNull(base58EncodedSecret);

    return new DefaultSeed(base58EncodedSecret.decodedValueBytes());
  }

  /**
   * A default implementation of a {@link Seed}.
   */
  class DefaultSeed implements Seed {

    // This holds all Seed bytes (e.g., entropy bytes, version type, etc).
    private final UnsignedByteArray value;
    private boolean destroyed;

    /**
     * Required-args Constructor. Purposefully package-private for testing purposes only (use a static method instead
     * for construction).
     *
     * @param value This seed's full binary value (including the entropy bytes and keyType).
     */
    @VisibleForTesting
    DefaultSeed(final UnsignedByteArray value) {
      this.value = Objects.requireNonNull(value);
    }

    /**
     * Copy constructor.
     *
     * @param seed This seed's full binary value (including the entropy bytes and keyType).
     */
    @VisibleForTesting
    DefaultSeed(final DefaultSeed seed) {
      Objects.requireNonNull(seed);
      this.value = UnsignedByteArray.of(seed.value.toByteArray());
      this.destroyed = seed.isDestroyed();
    }

    /**
     * The decoded details of this seed.
     *
     * @return An instance of {@link Decoded}.
     */
    public Decoded decodedSeed() {
      final byte[] copiedByteValue = new byte[this.value.length()];
      System.arraycopy(this.value.toByteArray(), 0, copiedByteValue, 0, value.length());

      return SeedCodec.getInstance().decodeSeed(
        Base58.encode(copiedByteValue)
      );
    }

    @Override
    public KeyPair deriveKeyPair() {
      KeyType type = this.decodedSeed().type()
        .orElseThrow(() -> new IllegalArgumentException("Unsupported seed type."));

      switch (type) {
        case ED25519: {
          return Ed25519KeyPairService.deriveKeyPair(this);
        }
        case SECP256K1: {
          return Secp256k1KeyPairService.deriveKeyPair(this);
        }
        default: {
          throw new IllegalArgumentException("Unsupported seed type.");
        }
      }
    }

    @Override
    public final void destroy() {
      this.value.destroy();
      this.destroyed = true;
    }

    @Override
    public final boolean isDestroyed() {
      return this.destroyed;
    }

    @Override
    public boolean equals(Object obj) {
      if (this == obj) {
        return true;
      }
      if (!(obj instanceof Seed)) {
        return false;
      }

      Seed that = (Seed) obj;
      return that.decodedSeed().equals(this.decodedSeed());
    }

    @Override
    public int hashCode() {
      return value.hashCode();
    }

    @Override
    public String toString() {
      return "Seed{" +
        "value=[redacted]" +
        ", destroyed=" + destroyed +
        '}';
    }

    /**
     * Encapsulates algorithms to derive ED25519 keys.
     */
    @VisibleForTesting
    static class Ed25519KeyPairService {

      /**
       * Private, no-args constructor to prevent instantiation.
       */
      private Ed25519KeyPairService() {
      }

      /**
       * Derive a {@link KeyPair} from the supplied {@code seed}.
       *
       * @param seed A {@link Seed}.
       *
       * @return A newly generated {@link KeyPair}.
       */
      public static KeyPair deriveKeyPair(final Seed seed) {
        Objects.requireNonNull(seed);

        final Decoded decoded = seed.decodedSeed();
        if (!decoded.version().equals(Version.ED25519_SEED)) {
          throw new DecodeException("Seed must use ED25519 algorithm. Algorithm was " + decoded.version());
        }

        UnsignedByteArray rawPrivateKey = HashingUtils.sha512Half(decoded.bytes());
        // `rawPrivateKey` will be 32 bytes due to hashing, so no padding required.
        Ed25519PrivateKeyParameters privateKey = new Ed25519PrivateKeyParameters(rawPrivateKey.toByteArray(), 0);

        Ed25519PublicKeyParameters publicKey = privateKey.generatePublicKey();

        // ed25519 public keys in XRPL have a one-byte prefix of `0xED` so that all public keys have 33 bytes (this is
        // to conform with secp256k1 public keys, which are 33 bytes long and have a `0x00` byte prefix.
        final UnsignedByteArray prefixedPublicKey = UnsignedByteArray.of(PublicKey.ED2559_PREFIX)
          .append(UnsignedByteArray.of(publicKey.getEncoded()));

        return KeyPair.builder()
          .privateKey(PrivateKey.fromNaturalBytes(UnsignedByteArray.of(privateKey.getEncoded()), KeyType.ED25519))
          .publicKey(PublicKey.fromBase16EncodedPublicKey(prefixedPublicKey.hexValue()))
          .build();
      }
    }

    /**
     * Encapsulates algorithms to derive ECDSA keys using the secp256k1 curve.
     */
    @VisibleForTesting
    static class Secp256k1KeyPairService {

      /**
       * Static constants for Secp256k1. These are sourced from {@link CustomNamedCurves} (not {@code SECNamedCurves})
       * so that the secret-scalar point multiplications below run on BouncyCastle's fixed-limb {@code SecP256K1Curve}
       * instead of the generic, BigInteger-backed {@code ECCurve.Fp}, whose field arithmetic timing can vary with
       * operand values. The curve is only half of the protection: those multiplications must also go through
       * {@link #multiplyGeneratorBySecret(BigInteger)} so that they use a constant-time multiplier.
       *
       * <p>These deliberately do not reference {@code BcKeyUtils.PARAMS}, even though that constant resolves to the
       * same curve. {@code BcKeyUtils} registers the BouncyCastle JCE provider in a static initializer, and seed-based
       * key derivation does not otherwise load that class. Referencing it here would make deriving a key mutate the
       * JVM-wide security provider list as a side effect.
       */
      static final X9ECParameters EC_PARAMETERS = CustomNamedCurves.getByName("secp256k1");
      static final ECDomainParameters EC_DOMAIN_PARAMETERS = new ECDomainParameters(
        EC_PARAMETERS.getCurve(),
        EC_PARAMETERS.getG(),
        EC_PARAMETERS.getN(),
        EC_PARAMETERS.getH()
      );

      /**
       * Private, no-args constructor to prevent instantiation.
       */
      private Secp256k1KeyPairService() {
      }

      /**
       * Derive a {@link KeyPair} from the supplied {@code seed}.
       *
       * @param seed A {@link Seed}.
       *
       * @return A newly generated {@link KeyPair}.
       */
      public static KeyPair deriveKeyPair(final Seed seed) {
        Objects.requireNonNull(seed);
        // The seed `bytes` here are actually the bytes of the decoded seed, which reduces to just the entropy.
        return deriveKeyPair(seed.decodedSeed().bytes(), 0);
      }

      /**
       * Derive a {@link KeyPair} from the supplied {@code seed} as an {@link UnsignedByteArray}.
       * <p>
       * Note that multiple keypairs can be derived from the same {@code seedBytes} using the secp256k1 algorithm by
       * deriving keys from a {@code seedBytes} and an account index of type {@code UInt32}. However, this use-case is
       * incredibly uncommon, and a vast majority of users use 0 for the account index. Thus, while this function allows
       * for an account index to be supplied, this implementation does not allow for custom account indexes for deriving
       * secp256k1 keys and always uses  value of `0`.
       * </p>
       *
       * @param seedBytes An {@link UnsignedByteArray} of length 16 containing a seedBytes.
       *
       * @return A {@link KeyPair} containing a public/private keypair derived from seedBytes using the secp2561k
       *   algorithm.
       */
      private static KeyPair deriveKeyPair(final UnsignedByteArray seedBytes, final int accountNumber) {
        Objects.requireNonNull(seedBytes);

        // private key needs to be a BigInteger, so we can derive the public key by multiplying G by the private key.
        final BigInteger privateKeyInt = derivePrivateKey(seedBytes, accountNumber);

        // This derivePublicKey will pad to 33 bytes.
        final UnsignedByteArray publicKeyByteArray = derivePublicKey(privateKeyInt);
        // This merely enforces the invariant that should be defined in `derivePublicKey(privateKeyInt);`
        Preconditions.checkArgument(publicKeyByteArray.length() == 33, "Length was " + publicKeyByteArray.length());

        return KeyPair.builder()
          .privateKey(PrivateKey.fromPrefixedBytes(Secp256k1.toUnsignedByteArray(privateKeyInt, 33)))
          .publicKey(PublicKey.builder().value(publicKeyByteArray).build())
          .build();
      }

      /**
       * Derive a public key from the supplied {@code privateKey}.
       *
       * @param privateKey A {@link BigInteger} representing the private key component of a secp256k1 keypair.
       *
       * @return An {@link UnsignedInteger} representing the public key component of a secp256k1 keypair.
       */
      private static UnsignedByteArray derivePublicKey(final BigInteger privateKey) {
        Objects.requireNonNull(privateKey);

        UnsignedByteArray unpaddedBytes = UnsignedByteArray.of(
          multiplyGeneratorBySecret(privateKey).getEncoded(true));

        return Secp256k1.withZeroPrefixPadding(unpaddedBytes, 33); // <-- Ensure returned UBA has 33 bytes.
      }

      /**
       * Multiply the secp256k1 generator point by a secret scalar.
       *
       * <p>This uses {@link ECAlgorithms#multiplySecret(ECPoint, BigInteger)} rather than
       * {@link ECPoint#multiply(BigInteger)}. The latter dispatches to the curve's default multiplier, which for
       * secp256k1 is BouncyCastle's variable-time {@code GLVMultiplier}, so its timing can leak bits of the scalar.
       * {@code multiplySecret} uses BouncyCastle's {@code ECConstantTimeMultiplier}, whose timing is independent of the
       * scalar when the curve has fixed-limb field arithmetic (see {@link #EC_PARAMETERS}).
       *
       * @param secretScalar A {@link BigInteger} secret scalar in the range [0, N-1].
       *
       * @return The {@link ECPoint} that results from multiplying G by {@code secretScalar}.
       */
      private static ECPoint multiplyGeneratorBySecret(final BigInteger secretScalar) {
        return ECAlgorithms.multiplySecret(EC_DOMAIN_PARAMETERS.getG(), secretScalar);
      }

      /**
       * Derive a public key from the supplied {@code seed} and {@code accountNumber}.
       *
       * @param seed          A {@link UnsignedByteArray} representing a seed that can be used to generate an XRPL
       *                      address.
       * @param accountNumber An integer representing the account nunmber.
       *
       * @return An {@link UnsignedInteger} representing the public key component of a secp256k1 keypair.
       */
      private static BigInteger derivePrivateKey(final UnsignedByteArray seed, final int accountNumber) {
        Objects.requireNonNull(seed);
        BigInteger privateGen = deriveScalar(seed);
        if (accountNumber == -1) {
          return privateGen;
        }

        UnsignedByteArray publicGen = UnsignedByteArray
          .of(multiplyGeneratorBySecret(privateGen).getEncoded(true));
        return deriveScalar(publicGen, accountNumber)
          .add(privateGen)
          .mod(EC_DOMAIN_PARAMETERS.getN());
      }

      /**
       * Helper to derive a scalar component for secp256k1.
       *
       * @param seed A {@link UnsignedByteArray} representing a seed.
       *
       * @return An {@link BigInteger} representing a corresponding scalar value.
       */
      private static BigInteger deriveScalar(final UnsignedByteArray seed) {
        Objects.requireNonNull(seed);
        return deriveScalar(seed, Optional.empty());
      }

      /**
       * Helper to derive a scalar component for secp256k1.
       *
       * @param seed          A {@link UnsignedByteArray} representing a seed.
       * @param discriminator An integer used as a discriminator for deriving a scalar.
       *
       * @return An {@link BigInteger} representing a corresponding scalar value.
       */
      private static BigInteger deriveScalar(final UnsignedByteArray seed, final Integer discriminator) {
        Objects.requireNonNull(seed);
        Objects.requireNonNull(discriminator);
        return deriveScalar(seed, Optional.of(discriminator));
      }

      /**
       * Helper to derive a scalar component for secp256k1.
       *
       * @param seed          A {@link UnsignedByteArray} representing a seed.
       * @param discriminator An optionally present {@link Integer} used as a discriminator for deriving a scalar.
       *
       * @return An {@link BigInteger} representing a corresponding scalar value.
       */
      @SuppressWarnings("OptionalUsedAsFieldOrParameterType")
      private static BigInteger deriveScalar(final UnsignedByteArray seed, final Optional<Integer> discriminator) {
        Objects.requireNonNull(seed);
        Objects.requireNonNull(discriminator);

        BigInteger key = null;
        for (long i = 0; i <= 0xFFFFFFFFL; i++) {
          // Rarely loops (secp256k1 order ≈ 2^256, so iteration is needed with negligible probability),
          // but seedCopy must be recreated each iteration to avoid accumulating bytes across retries.
          UnsignedByteArray seedCopy = UnsignedByteArray.of(seed.toByteArray());
          discriminator.map(d -> HashingUtils.addUInt32(seedCopy, d));
          HashingUtils.addUInt32(seedCopy, (int) i);
          UnsignedByteArray hash = HashingUtils.sha512Half(seedCopy);
          key = new BigInteger(1, hash.toByteArray());
          if (key.compareTo(BigInteger.ZERO) > 0 && key.compareTo(EC_DOMAIN_PARAMETERS.getN()) < 0) {
            break;
          }
        }

        return key;
      }
    }

  }
}
