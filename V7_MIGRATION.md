# Version 6 to Version 7 Migration Guide

This guide outlines the breaking changes between v6.x.x and v7.0.0 and provides an upgrade path for applications using
xrpl4j.

## Overview

Version 7.0.0 introduces several breaking changes:

1. **Issue Model Refactor** — `Issue` has been refactored from a concrete immutable into a polymorphic interface with
   three subtypes (`XrpIssue`, `IouIssue`, `MptIssue`) to support the
   [Single Asset Vault](https://github.com/XRPLF/XRPL-Standards/tree/master/XLS-0065-single-asset-vault) amendment.
2. **Transaction Signing API Refactor** — `SignatureUtils.addSignatureToTransaction()` and
   `SignatureUtils.addMultiSignaturesToTransaction()` have been removed. Transaction signing now uses Immutables-generated
   `withTransactionSignature()` and `withSigners()` methods on `Transaction`, and validation has moved to `@Check`
   methods on `SingleSignedTransaction` and `MultiSignedTransaction`.
3. **Transaction Fee Model Refactor** — `Transaction.fee()` is no longer a required field; it now defaults to zero
   drops. A new fee-computation API (`FeeParams`, `FeeTerm`, `FeeBreakdown`, and an expanded `FeeUtils`) replaces the
   old per-transaction-type `computeFee()` helpers for computing an accurate fee. To guard against the new default, all
   `TransactionSigner` methods that sign an outer transaction (`sign()`, `multiSign()`, `sponsorSign()`,
   `counterpartySign()`) now reject a transaction whose `fee()` is still zero.
4. **`MetaMpTokenIssuanceObject.mpTokenMetadata()` type change** — now returns `Optional<MpTokenMetadata>` instead of
   `Optional<String>`.
5. **`ValidatedLedger.age()` type change** — now returns `Optional<UnsignedInteger>` instead of `UnsignedInteger`,
   since rippled omits this field when it cannot compute a valid age.
6. **`ObjectMapperFactory` no longer overrides `ZonedDateTime` handling globally** — the xrpld-specific `ZonedDateTime`
   handling is now bound only to the xrpld date fields that need it.
7. **`Batch.batchSigners()` validation now matches XLS-56 exactly.**
8. **`NfTokenOfferFlags`: `BUY_TOKEN`/`lsfBuyToken()` and `AUTHORIZED`/`lsfAuthorized()` removed.**
9. **`ObjectMapperFactory` no longer configures mapper-wide features** — behaviors now live on `Xrpl4jModule` and
   on the xrpl4j types themselves.
10. **`BinaryParser` and `BinarySerializer` throw `IllegalArgumentException`** instead of `Error` on a reserved VL first
    byte and on encode overflow.
11. **`BinaryParser` variable-length constants renamed.**
12. **`BinaryParser` rejects VL lengths above 918,744.**
13. **XRP drops amounts now reject non-standard formats** — strings such as `"1e6"`, `"1.0"`, and `"0001000000"` throw
    `MismatchedInputException` instead of being coerced.
14. **`BinaryParser.read()` throws `IllegalArgumentException` on truncated input** instead of
    `IndexOutOfBoundsException` or `StringIndexOutOfBoundsException`.
15. **`Permission.handle()` and `Permission.map()` take an `UnknownPermission` handler** — two-argument calls no
    longer compile.
16. **`BinaryParser.peek()` and `BinaryParser.skip()` validate against the end of the buffer** and throw
    `IllegalArgumentException` instead of failing with `StringIndexOutOfBoundsException` or moving the cursor out of
    range.
17. **`PrivateKey` rejects out-of-range secp256k1 keys** — constructing a secp256k1 `PrivateKey` from zero or from a
    value at or above the curve order throws `IllegalArgumentException`.
18. **secp256k1 signature verification returns `false` for malformed or non-canonical signatures** instead of
    throwing, and accepts only the canonical DER encoding of a signature.
19. **Deprecated `Secp256k1.EC_PARAMETERS` and `Secp256k1.EC_DOMAIN_PARAMETERS` removed** — use `BcKeyUtils.PARAMS`,
    whose curve is BouncyCastle's fixed-limb `SecP256K1Curve` rather than the generic `ECCurve.Fp`.
20. **XChainBridge support removed** — the XChain transactions, ledger objects, flags, wrappers and attestation
    signing methods are gone, because xrpld removed the `XChainBridge` amendment.
21. **`UnsignedByteArray` no longer shares `UnsignedByte` instances with its inputs** — `slice()` returns an independent
    copy instead of a live view, `new UnsignedByteArray(List)` copies the list instead of wrapping it, and
    `getUnsignedBytes()` returns a read-only view.
22. **Hex parsing accepts only ASCII hex digits** — `UnsignedByte.of(String)`, `UnsignedByteArray.fromHex()`,
    `ByteUtils.parse()` and `BinaryParser` throw `NumberFormatException` for any character outside `0-9`, `a-f` and
    `A-F`.
23. **`BcSignatureService` takes signer `Supplier`s instead of signer instances** — the constructor that accepted an
    `Ed25519Signer` and an `ECDSASigner` is removed.
24. **`BinaryParser.readFieldHeader()` and `AmountType` throw `IllegalArgumentException`** instead of `Error` on an
    out-of-range field header and on an out-of-range IOU amount.
25. **Binary codec accepts symbols in 3-character currency codes** — `CurrencyType` now allows the symbols
    `<>(){}[]|?!@#$%^&*` that xrpld allows, so a code such as `$$$` encodes and decodes as 3 characters instead of hex.
26. **`SubmitMultiSignedResult.transaction()` renamed to `transactionResult()`** — the accessor and its builder method
    are renamed to match `SubmitResult`; the JSON property is still `tx_json`.
27. **`"-0"` XRP and MPT amounts encode as canonical positive zero** — the binary codec no longer encodes a zero
    amount with the sign bit cleared, and an MPT zero with the sign bit cleared decodes to `"0"`.
28. **`XrplClient.isFinal()` returns `NOT_FINAL` when the transaction lookup is inconclusive** — only a `txnNotFound`
    error from the server is treated as "not found", and the protected `XrplClient.getValidatedTransaction()` now
    throws `JsonRpcClientErrorException` for any other failure.
29. **JSON keys are matched case-sensitively and duplicate keys are rejected** — a key such as `destination` no longer
    binds to `Destination`, and a JSON object that repeats a key throws `JsonProcessingException` in both
    `ObjectMapperFactory.create()` and `XrplBinaryCodec`.
30. **`XrplBinaryCodec.decode` rejects structurally invalid objects** — a top-level object end marker, a duplicated
    field, an array end marker inside an object, a non-object array element, and a nested object or array with no end
    marker now throw `IllegalArgumentException`.
31. **`BinaryParser` no longer wraps `IllegalArgumentException`** — `readFieldValue` and `readType` let it propagate,
    so `XrplBinaryCodec.decode` reports invalid input with the original exception.

v7.0.0 also adds support for closed-ended Vaults and the rest of Lending Protocol V1.1. Those are additions rather
than breaking changes, and are described in
[New in v7.0.0: Single Asset Vault and Lending Protocol V1.1](#new-in-v700-single-asset-vault-and-lending-protocol-v11).

## Breaking Changes

### 1. Issue Model

#### Issue is now an interface

`Issue` was previously an `@Value.Immutable` with a `builder()` method, a `currency()` field, and an optional
`issuer()` field. It is now a plain interface with three concrete implementations: `XrpIssue`, `IouIssue`, and
`MptIssue`. The `Issue` interface provides `handle()` and `map()` methods for type-safe polymorphic dispatch across the
three subtypes.

#### Issue.builder() removed

`Issue.builder()` and `ImmutableIssue.Builder` no longer exist. Use the concrete subtype builders instead.

**Migration:**

```java
// Before (v6.x.x): XRP Issue
Issue xrp = Issue.builder().currency("XRP").build();

// After (v7.0.0): XRP Issue
Issue xrp = Issue.XRP; // or XrpIssue.XRP

// Before (v6.x.x): IOU Issue
Issue usd = Issue.builder()
    .currency("USD")
    .issuer(issuerAddress)
    .build();

// After (v7.0.0): IOU Issue
Issue usd = IouIssue.builder()
    .currency("USD")
    .issuer(issuerAddress)
    .build();
```

You can now also create MPT issues:

```java
// New in v7.0.0: MPT Issue
Issue mpt = MptIssue.builder()
    .mptIssuanceId(mptIssuanceId)
    .build();
```

#### Issue.currency() and Issue.issuer() removed

The `currency()` and `issuer()` accessors are no longer on the `Issue` interface. They have moved to the concrete
subtypes where they apply:

- `XrpIssue.currency()` — always returns `"XRP"`
- `IouIssue.currency()` — returns the currency code
- `IouIssue.issuer()` — returns the issuer `Address`
- `MptIssue.mptIssuanceId()` — returns the `MpTokenIssuanceId`

**Migration:**

Use the `handle()` or `map()` methods to work with `Issue` instances polymorphically. For example, in v6.x.x you could
access currency and issuer directly from an `AmmObject`:

```java
// Before (v6.x.x)
Issue issue = ammObject.asset();
String currency = issue.currency();
Optional<Address> issuer = issue.issuer();
```

In v7.0.0, objects like `VaultObject` can hold any asset type (XRP, IOU, or MPT). Use `handle()` to dispatch based on
the concrete type:

```java
// After (v7.0.0)
Issue issue = vaultObject.asset();
issue.handle(
  // Handle XRP
  xrpIssue -> {
    String currency = xrpIssue.currency(); // "XRP"
  },
  // Handle IOU
  iouIssue -> {
    String currency = iouIssue.currency();
    Address issuer = iouIssue.issuer();
  },
  // Handle MPT
  mptIssue -> {
    MpTokenIssuanceId issuanceId = mptIssue.mptIssuanceId();
  }
);
```

Or use `map()` to transform an `Issue` into a value:

```java
Issue issue = vaultObject.asset();
String description = issue.map(
  xrpIssue -> "XRP",
  iouIssue -> iouIssue.currency() + "/" + iouIssue.issuer(),
  mptIssue -> "MPT:" + mptIssue.mptIssuanceId()
);
```

#### JSON Serialization

JSON serialization and deserialization remain compatible. The `IssueDeserializer` automatically selects the correct
subtype based on the JSON structure:

- `{"currency": "XRP"}` → `XrpIssue`
- `{"currency": "USD", "issuer": "rG1QQv2nh2gr7RCZ1P8YYcBUKCCN633jCn"}` → `IouIssue`
- `{"mpt_issuance_id": "00000001A407AF5856CFF3379945D823561023E8E5CED9C9"}` → `MptIssue`

### 2. Transaction Signing API

The transaction signing internals have been refactored to eliminate per-transaction-type switch statements in
`SignatureUtils`. This change leverages Immutables-generated builder methods on the `Transaction` interface.

#### `SignatureUtils.addSignatureToTransaction()` removed

This method contained a large switch statement with explicit handling for every transaction type. It has been removed.
The signing flow now uses `Transaction.withTransactionSignature()` directly.

**Migration:**

If you were calling `addSignatureToTransaction()` directly (uncommon — this was primarily used internally by
`AbstractTransactionSigner`):

```java
// Before (v6.x.x)
SingleSignedTransaction<Payment> signed = signatureUtils.addSignatureToTransaction(payment, signature);

// After (v7.0.0)
Transaction signedTx = payment.withTransactionSignature(signature);
SingleSignedTransaction<Payment> signed = SingleSignedTransaction.<Payment>builder()
    .unsignedTransaction(payment)
    .signature(signature)
    .signedTransaction((Payment) signedTx)
    .build();
```

#### `SignatureUtils.addMultiSignaturesToTransaction()` removed

This method has also been removed. Use `Transaction.withSigners()` instead.

**Migration:**

```java
// Before (v6.x.x)
Transaction multiSigned = signatureUtils.addMultiSignaturesToTransaction(transaction, signerWrappers);

// After (v7.0.0)
Transaction multiSigned = transaction.withSigners(signerWrappers);
```

#### New `Transaction` interface methods

Two new methods have been added to the `Transaction` interface. Immutables generates concrete implementations of these
for every transaction subclass:

- `Transaction withTransactionSignature(Signature signature)` — returns a copy of the transaction with the signature
  applied.
- `Transaction withSigners(Iterable<? extends SignerWrapper> signers)` — returns a copy of the transaction with the
  specified signers applied.

### 3. Transaction Fee Model

`Transaction.fee()` and the fee-computation helpers have been reworked to support the new fee rules introduced by
Batch, LoanSet/LoanPay, sponsored transactions, and confidential MPT transactions, none of which the old
per-transaction-type `computeFee()` methods could price correctly.

#### `Transaction.fee()` is no longer a required field

Previously, building any `Transaction` without calling `.fee(...)` threw an `IllegalStateException` at `build()` time.
`fee()` is now annotated `@Value.Default` and defaults to `XrpCurrencyAmount.ofDrops(0)`, consistent with how
`sequence()` already defaulted to zero. This lets you build a transaction first and compute its fee afterward with the
new `FeeUtils` API, but it also means a transaction that never had its fee set will silently build with `Fee: 0`
instead of failing fast.

**Migration:**

If you had code relying on the old fail-fast behavior (for example, a test asserting that a missing `fee()` throws),
switch it to assert on a field that is still required, or explicitly assert `transaction.fee()` equals zero:

```java
// Before (v6.x.x): omitting fee() threw IllegalStateException
assertThrows(IllegalStateException.class, () -> Payment.builder()
    .account(account)
    .destination(destination)
    .amount(amount)
    .build());

// After (v7.0.0): omitting fee() no longer throws; it defaults instead
Payment payment = Payment.builder()
    .account(account)
    .destination(destination)
    .amount(amount)
    .build();
assertThat(payment.fee()).isEqualTo(XrpCurrencyAmount.ofDrops(0));
```

As a safety net for this relaxed validation, every `TransactionSigner` method that signs an outer transaction (e.g., on
`BcSignatureService`) now throws `IllegalArgumentException` if `transaction.fee()` is still zero when signing. This
covers `sign()`, `multiSign()`, `sponsorSign()`, `sponsorMultiSign()`, `counterpartySign()`, and
`counterpartyMultiSign()`. Compute a real fee (see below) before signing. Only `signInner()` and
`multiSignInner()` are exempt, because a Batch inner transaction is required to carry a `Fee` of exactly zero.

#### New fee-computation API: `FeeParams`, `FeeTerm`, `FeeBreakdown`

`FeeUtils` gains `computeFee(FeeParams)`, which takes the transaction itself (via `FeeParams`) and prices it exactly,
including Batch (per-inner and per-signer costs), LoanSet/LoanPay, sponsored transactions, and confidential MPT
transactions. `computeNetworkFees(FeeResult)` and `computeMultisigNetworkFees(FeeResult, SignerListObject)` are now
`@Deprecated` in favor of it: they return only a flat, per-base-fee estimate, so they silently under-charge any
transaction that costs more than one base fee. A few transaction types also had their own narrow `computeFee()` static
method (e.g. `EscrowFinish.computeFee(XrpCurrencyAmount, Fulfillment)`); those are now deprecated in favor of
`FeeUtils.computeFee(FeeParams)` as well.

**Migration:**

```java
// Before (v6.x.x): a flat, per-base-fee estimate that ignores the transaction; multi-signing required a separate
// call plus a SignerListObject fetched from the ledger just to get a signer count
ComputedNetworkFees fees = signerList.isPresent()
    ? FeeUtils.computeMultisigNetworkFees(feeResult, signerList.get())
    : FeeUtils.computeNetworkFees(feeResult);
XrpCurrencyAmount fee = fees.feeLow();

// After (v7.0.0): one call, accurate for this specific transaction; pass signersCount directly instead of
// fetching a SignerListObject
FeeParams feeParams = FeeParams.of(feeResult, payment)
    .signersCount(UnsignedInteger.valueOf(2)) // omit for a single-signed transaction
    .build();
ComputedNetworkFees fees = FeeUtils.computeFee(feeParams);
XrpCurrencyAmount fee = fees.feeLow();
```

`ComputedNetworkFees` also gains an auxiliary `feeBreakdown()` field: an optionally-present `FeeBreakdown` populated by
`computeFee(FeeParams)` (empty when the fees came from the per-base-fee `computeNetworkFees(FeeResult)` instead).
Inspect `feeBreakdown().get().summary()` while developing to see which parts of a computed fee were assumed defaults
versus derived facts.

### 4. `MetaMpTokenIssuanceObject.mpTokenMetadata()` type change

The return type of `MetaMpTokenIssuanceObject.mpTokenMetadata()` changed from `Optional<String>` to
`Optional<MpTokenMetadata>`. This aligns the meta object with `MpTokenIssuanceObject`.

**Migration:**

```java
// Before (v6.x.x)
Optional<String> metadata = metaMpTokenIssuanceObject.mpTokenMetadata();

// After (v7.0.0)
Optional<MpTokenMetadata> metadata = metaMpTokenIssuanceObject.mpTokenMetadata();
// To get the raw hex string:
Optional<String> hexString = metadata.map(MpTokenMetadata::value);
```

### 5. `ValidatedLedger.age()` type change

The return type of `ServerInfo.ValidatedLedger#age()` changed from `UnsignedInteger` to `Optional<UnsignedInteger>`.
rippled omits the `age` field from `closed_ledger` and `validated_ledger` in `server_info` responses when it cannot
compute a valid age — for example while the server is syncing, disconnected, or reconnecting. Previously, xrpl4j
modeled `age` as required, so `XrplClient.serverInformation()` would throw a `JsonRpcClientErrorException` in exactly
those situations, making it unusable as a health check during incomplete synchronization.

**Migration:**

```java
// Before (v6.x.x)
UnsignedInteger age = validatedLedger.age();

// After (v7.0.0)
Optional<UnsignedInteger> age = validatedLedger.age();

// Idiomatic ways to use the optional value:
// Option 1: Check if present and use it
if (validatedLedger.age().isPresent()) {
    UnsignedInteger ageValue = validatedLedger.age().get();
    // Use ageValue here
}

// Option 2: Use ifPresent for a functional style
validatedLedger.age().ifPresent(ageValue -> {
    // Use ageValue here
});

// Option 3: Provide a default value
UnsignedInteger ageValue = validatedLedger.age().orElse(UnsignedInteger.ZERO);
```

### 6. `ObjectMapperFactory` no longer overrides `ZonedDateTime` handling globally

Through `6.1.0-rc.x` and `7.0.0-rc.x`, the mapper returned by `ObjectMapperFactory.create()` registered an
xrpld-specific `ZonedDateTime` serializer and deserializer for the whole mapper, and it has always disabled
`SerializationFeature.WRITE_DATES_AS_TIMESTAMPS`. Both settings applied to every `ZonedDateTime` the mapper touched,
including types you own that share an object graph with xrpl4j types (for example, a DTO holding a
`TransactionResult`).

In v7.0.0 the xrpld-specific serializer and deserializer are bound only to the xrpld date fields that need them
(`LedgerHeader.closeTimeHuman()`, `ServerInfo.time()`, and `AmmInfoAuctionSlot.expiration()`), and
`WRITE_DATES_AS_TIMESTAMPS` is left at Jackson's default. xrpl4j's own JSON output is unchanged. For your own
`java.time` fields handled by the factory mapper:

- Serialization now follows Jackson's default, which writes `ZonedDateTime` and `Instant` as numeric timestamps
  (e.g., `1704164645.000000000`) rather than ISO-8601 strings.
- Deserialization of ISO-8601 strings (e.g., `"2024-01-02T03:04:05Z"`) works again; the xrpld format
  (`"2024-Jan-02 03:04:05.000000000 UTC"`) is no longer accepted for unannotated fields.

**Migration:**

If you relied on ISO-8601 output for your own types, use a separate mapper for them, or annotate the field:

```java
@JsonFormat(shape = JsonFormat.Shape.STRING)
ZonedDateTime createdAt();
```

If you need xrpld's human-readable format on a field you own, bind the xrpl4j serializers explicitly, exactly as the
xrpl4j model does:

```java
@JsonFormat(pattern = "yyyy-MMM-dd HH:mm:ss.SSSSSSSSS z", locale = "en_US")
@JsonSerialize(using = ZonedDateTimeSerializer.class)
@JsonDeserialize(using = ZonedDateTimeDeserializer.class)
ZonedDateTime closeTime();
```

### 7. `Batch.batchSigners()` validation now matches XLS-56 exactly

Two construction-time rules in `Batch` changed to match XLS-56 §2.3 and xrpld:

- **Extra BatchSigners are now rejected.** When `BatchSigners` is non-empty it must contain exactly the accounts in
  `Batch.requiredSigners()`: each inner transaction's `Account` (or its `Delegate`), a `Sponsor` that carries a
  `SponsorSignature`, and a `LoanSet` `Counterparty`, excluding the outer account. Previously an entry for any other
  account was accepted at construction time and rejected by xrpld with `temBAD_SIGNER` at submission.
- **The outer account may now appear as a nested multi-signer.** Previously `Batch` rejected any BatchSigner whose
  nested `Signers` array contained the outer account. xrpld only forbids the outer account from being a BatchSigner
  `Account`; a nested signer is simply a member of that account's SignerList. Validated ledger Batches with this shape
  could not be deserialized before this change.

**Migration:**

```java
// Before (v6.x.x): a co-signer added as its own BatchSigner entry — now throws IllegalArgumentException.
Batch.builder()
  .batchSigners(
    BatchSignerWrapper.of(BatchSigner.builder().account(innerAccount).signers(innerSigners).build()),
    BatchSignerWrapper.of(BatchSigner.builder().account(coSigner).signingPublicKey(k).transactionSignature(s).build())
  )
  ...

// After (v7.0.0): a co-signer belongs inside the nested Signers of the account it signs for.
Batch.builder()
  .batchSigners(
    BatchSignerWrapper.of(BatchSigner.builder()
      .account(innerAccount)
      .signers(SignerWrapper.of(coSignerSigner), SignerWrapper.of(otherSigner))
      .build())
  )
  ...
```

### 8. `NfTokenOfferFlags`: `BUY_TOKEN`/`lsfBuyToken()` and `AUTHORIZED`/`lsfAuthorized()` removed

`NfTokenOfferFlags.BUY_TOKEN` and `lsfBuyToken()` have been removed, with no aliases left in their place. Bit
`0x00000001` (`lsfSellNFToken` on the ledger) was previously — incorrectly — modeled as "buy"; it is now modeled
correctly as `SELL_NFTOKEN` / `lsfSellNfToken()`, matching the actual ledger semantics (the bit means the offer is a
**sell** offer, not a buy offer).

**Migration:**

```java
// Before (v6.x.x): checked whether an offer was a buy offer
boolean isBuyOffer = offer.flags().lsfBuyToken();

// After (v7.0.0): the bit means "sell", so a buy-offer check is now the negation
boolean isBuyOffer = !offer.flags().lsfSellNfToken();
```

`NfTokenOfferFlags.AUTHORIZED` (`0x00000002`) and `lsfAuthorized()` have also been removed. `rippled` defines exactly
one flag on the `NFTokenOffer` ledger entry — `lsfSellNFToken` — in
[`include/xrpl/protocol/LedgerFormats.h`](https://github.com/XRPLF/rippled/blob/2039a45119eb0a31e4f14380a4d2886b74da4650/include/xrpl/protocol/LedgerFormats.h#L206-L207).
There is no `lsfAuthorized` flag on that object, so `lsfAuthorized()` returned `false` for every offer the ledger
actually produces.

**Migration:**

```java
// Before (v6.x.x): always false for real ledger data
boolean approvedByIssuer = offer.flags().lsfAuthorized();

// After (v7.0.0): no equivalent — the NFTokenOffer ledger entry carries no such flag.
```

### 9. `ObjectMapperFactory` no longer configures mapper-wide features

Previously, the mapper returned by `ObjectMapperFactory.create()` set several features for every type it handled:

| Setting | Previous value | Jackson default |
|---|---|---|
| `serializationInclusion` | `NON_EMPTY` | `ALWAYS` |
| `DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES` | `false` | `true` |
| `MapperFeature.ACCEPT_CASE_INSENSITIVE_PROPERTIES` | enabled | disabled |
| `JsonGenerator.Feature.WRITE_BIGDECIMAL_AS_PLAIN` | `true` | `false` |
| `SerializationFeature.WRITE_DURATIONS_AS_TIMESTAMPS` | `false` | `true` |

In v7.0.0 the factory configures none of these. The behaviors xrpl4j's own types rely on are instead supplied by
`Xrpl4jModule` through a package-scoped `AnnotationIntrospector` that applies only to classes under
`org.xrpl.xrpl4j`: `NON_EMPTY` inclusion, ignoring unknown properties, and plain-notation rendering of `BigDecimal`
values. xrpl4j's JSON output is therefore unchanged. Case-insensitive property matching is the exception: it is no
longer applied to any type, including xrpl4j's own (see
[section 29](#29-json-keys-are-matched-case-sensitively-and-duplicate-keys-are-rejected)).
(`WRITE_DURATIONS_AS_TIMESTAMPS` is dropped outright; xrpl4j has no `Duration` fields.)

For your own types handled by the factory mapper, Jackson's defaults now apply:

- `null` and empty properties are written rather than omitted.
- Unknown properties in input cause an `UnrecognizedPropertyException` rather than being ignored.
- Property names are matched case-sensitively.
- `BigDecimal` may be written in exponent notation, and `Duration` is written as a numeric timestamp.

**Migration:**

If your own types relied on the previous behavior, either handle them with a separate mapper, or annotate them:

```java
@JsonInclude(JsonInclude.Include.NON_EMPTY)
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonFormat(with = JsonFormat.Feature.ACCEPT_CASE_INSENSITIVE_PROPERTIES)
public class MyDto { ... }
```

If you build your own mapper and register `Xrpl4jModule` on it, note that the module now carries the inclusion,
unknown-property and `BigDecimal` behaviors for xrpl4j types itself. You still need `Jdk8Module`, `GuavaModule`, `JavaTimeModule`, and
`CryptoConditionsModule(Encoding.HEX)` registered for xrpl4j types to work, as `ObjectMapperFactory.create()` does.

### 10. `BinaryParser` and `BinarySerializer` throw `IllegalArgumentException` on reserved VL first byte and encode overflow

`BinaryParser.readVariableLengthLength` previously threw `new Error("Invalid variable length indicator")` for a
reserved first byte (`0xFF`). Because it was an `Error` rather than an exception, it escaped the `catch (Exception e)`
blocks in `BinaryParser.readFieldValue` and `readType`, propagated uncaught through `XrplBinaryCodec.decode`, and
callers that catch `RuntimeException` never saw it. `BinarySerializer.encodeVariableLength` had the same pattern
(`new Error("Overflow error")`) for payloads longer than 918,744 bytes. Both sites now throw
`IllegalArgumentException` with the same messages.

A direct caller of either method sees the `IllegalArgumentException` on the stack. `XrplBinaryCodec.decode` also
surfaces it directly, because `readFieldValue` and `readType` no longer wrap an `IllegalArgumentException` (see
section 31). On the encode path, `XrplBinaryCodec.encode` surfaces the overflow `IllegalArgumentException` directly.

**Migration (direct caller):**

```java
// Before (v6.x.x):
try {
  parser.readVariableLengthLength();
} catch (Error e) {
  // handle reserved VL first byte
}

// After (v7.0.0):
try {
  parser.readVariableLengthLength();
} catch (IllegalArgumentException e) {
  // handle reserved VL first byte
}
```

### 11. `BinaryParser` variable-length constants renamed

`BinaryParser` declared three public constants for the variable-length (VL) prefix boundaries, and two of their names
did not match their values. They have been removed. `BinaryParser`, `BinarySerializer` and the tests now share one set
of accurately named constants.

| Removed                  | Value | Use instead               |
|--------------------------|-------|---------------------------|
| `MAX_SINGLE_BYTE_LENGTH` | 192   | `MAX_ONE_BYTE_LENGTH`     |
| `MAX_DOUBLE_BYTE_LENGTH` | 12481 | `MIN_THREE_BYTE_LENGTH`   |
| `MAX_SECOND_BYTE_VALUE`  | 240   | `MAX_TWO_BYTE_FIRST_BYTE` |

Despite its name, `MAX_DOUBLE_BYTE_LENGTH` was the smallest length that needs a 3-byte prefix. The largest length that
fits in a 2-byte prefix is the new `MAX_TWO_BYTE_LENGTH` (12480).

`MIN_TWO_BYTE_LENGTH` (193) and `MAX_THREE_BYTE_LENGTH` (918744) are also new.

**Migration:**

```java
// Before (v6.x.x)
int threshold = BinaryParser.MAX_DOUBLE_BYTE_LENGTH;

// After (v7.0.0): same value, accurate name
int threshold = BinaryParser.MIN_THREE_BYTE_LENGTH;
```

### 12. `BinaryParser` rejects VL lengths above 918,744

A 3-byte VL prefix can state lengths up to 929,984, but the XRPL binary format caps VL fields at 918,744, and
`BinarySerializer` already refused to encode anything longer. `BinaryParser.readVariableLengthLength()` now throws
`IllegalArgumentException` for a 3-byte prefix above 918,744 instead of returning the length, so decoding a blob that
contains one fails. xrpld has rejected these prefixes on decode since 3.4.0.

A direct caller sees the `IllegalArgumentException` itself, and so does a caller of `XrplBinaryCodec.decode` (see
section 31). Because the parser now rejects these prefixes first, a decode can no longer reach `BinarySerializer`'s
encode-overflow check for them.

### 13. XRP drops amounts now reject non-standard formats

Deserializers for drops-denominated fields (`XrpCurrencyAmount`, scalar `CurrencyAmount` fields such as
`Payment.amount()`/`sendMax()`, and `SetFee.baseFeeDrops()`) previously relied on Jackson's lenient
numeric coercion (`getValueAsLong()`, `TextNode.asLong()`), which silently accepted non-standard strings and
coerced them into a drops value that may not match what a caller had already validated against the raw input.
Strings such as `"1e6"`, `"1.0"`, `"+5"`, and `"0001000000"`, and float JSON tokens such as `1000000.0`, now throw
`MismatchedInputException` instead of being parsed. This includes strings that were previously read as zero drops,
such as `"abc"` and `""`. Boolean tokens on scalar `CurrencyAmount` fields (e.g. `"Amount": true`) are rejected too.
Bare JSON integers (e.g. `"Amount": 10`) are still accepted and read the same as the equivalent string.

The legacy pre-XRPFees `SetFee.BaseFee` field is a hex string. It now must be a string token of 1-16 ASCII hex digits
whose value does not exceed the maximum number of drops; anything else (non-string tokens, non-ASCII digits,
over-long or over-max values) throws `MismatchedInputException`.

The `"unavailable"` literal is now accepted only for `delivered_amount`; on any other drops field it throws.

This also changes `TransactionMetadata.deliveredAmount()` for the `"unavailable"` sentinel that xrpld reports for
pre-2014 payments whose delivered amount cannot be determined: it now deserializes to `Optional.empty()` instead
of `Optional.of(XrpCurrencyAmount.ofDrops(0))`. Because of this, an empty `deliveredAmount()` no longer implies that
the transaction is not a payment: it can also mean the amount is unavailable.

**Migration:**

```java
// Before (v6.x.x): non-standard strings were silently coerced
Payment payment = objectMapper.readValue(json, Payment.class); // "Amount": "1e6" -> 1,000,000 drops

// After (v7.0.0): non-standard strings are rejected
assertThatThrownBy(() -> objectMapper.readValue(json, Payment.class))
  .isInstanceOf(MismatchedInputException.class);

// Before (v6.x.x): "unavailable" delivered_amount read as zero drops
CurrencyAmount delivered = metadata.deliveredAmount().get(); // XrpCurrencyAmount.ofDrops(0)

// After (v7.0.0): "unavailable" delivered_amount is empty
assertThat(metadata.deliveredAmount()).isEmpty();
```

### 14. `BinaryParser.read()` throws `IllegalArgumentException` on truncated input

`BinaryParser.read(int bytesToRead)` previously threw `IndexOutOfBoundsException` from
`cursor >= hex.length()` when the cursor had already run past the end of the buffer, and otherwise fell through
into `peek()` and surfaced a `StringIndexOutOfBoundsException` from `String.substring()` when the requested
length overran the remaining input. Both paths are now a single up-front check that throws
`IllegalArgumentException` and names the shortfall:

```
tried to read <bytesToRead> byte(s) but only <remainingBytes> remain
```

This is the same exception type that `BinaryParser` throws for the malformed VL prefixes in sections 10 and 12.

A side effect of folding the two checks into one: `read(0)` at the end of the buffer (or on an empty
buffer) used to throw `IndexOutOfBoundsException` and now returns an empty `UnsignedByteArray`.

`read()` with a negative `bytesToRead` used to return an empty `UnsignedByteArray` without moving the cursor. It now
throws `IllegalArgumentException`, as `skip()` does for a negative argument (see section 16).

A read that fails the check also leaves the cursor where it was. Previously, a read that overran the
remaining input moved the cursor past every byte that was left before it threw, so after
`new BinaryParser("00").read(2)` throws, `hasMore()` now returns `true` where it used to return `false`.

**Migration:**

```java
// Before (v6.x.x):
try {
  parser.read(n);
} catch (IndexOutOfBoundsException e) {
  // handle truncated input
}

// After (v7.0.0):
try {
  parser.read(n);
} catch (IllegalArgumentException e) {
  // handle truncated input
}
```

Callers that caught the previously surfaced `StringIndexOutOfBoundsException` from mid-buffer truncation
should also switch to `IllegalArgumentException`.

### 15. `Permission.handle()` and `Permission.map()` take an `UnknownPermission` handler

`Permission` (introduced in `6.1.0-rc.2`, `@Beta`) gains a third concrete subtype, `UnknownPermission`, which holds a
`PermissionValue` string that xrpl4j does not recognize as either a `TransactionType` or a `GranularPermission`.
`PermissionDeserializer` now falls back to `UnknownPermission` instead of throwing an `IllegalArgumentException`, so a
`DelegateSet` transaction or `Delegate` ledger object that references a transaction type newer than the xrpl4j model
no longer makes the enclosing transaction or metadata unparseable. `PermissionSerializer` writes the raw value back
unchanged.

To make that third case exhaustive, `Permission.handle()` and `Permission.map()` now require a third `Consumer` or
`Function` for `UnknownPermission`. Two-argument calls no longer compile.

**Migration:**

```java
// Before (v6.1.0-rc.2)
permission.handle(
  transactionTypePermission -> { /* ... */ },
  granularPermissionValue -> { /* ... */ }
);

String value = permission.map(
  transactionTypePermission -> transactionTypePermission.value(),
  granularPermissionValue -> granularPermissionValue.value()
);

// After (v7.0.0)
permission.handle(
  transactionTypePermission -> { /* ... */ },
  granularPermissionValue -> { /* ... */ },
  unknownPermission -> { /* ... */ }
);

String value = permission.map(
  transactionTypePermission -> transactionTypePermission.value(),
  granularPermissionValue -> granularPermissionValue.value(),
  unknownPermission -> unknownPermission.value()
);
```

If you previously caught the deserialization exception to detect an unrecognized permission, dispatch on
`UnknownPermission` instead. Note that `DelegateSet` still rejects an `UnknownPermission` whose value parses as an
integer, so an unknown permission cannot be used to encode a numeric permission code that bypasses the name-based
validation.

### 16. `BinaryParser.peek()` and `BinaryParser.skip()` validate against the end of the buffer

`BinaryParser.peek()` previously had no bounds check. With the cursor at the end of the buffer it threw a
`StringIndexOutOfBoundsException` from `String.substring()`. It now throws `IllegalArgumentException`:

```
tried to peek 1 byte(s) but only 0 remain
```

Two types peek while decoding, so this is the exception that truncated input now produces at those points:

- `AmountType.fromParser` peeks the first byte of an amount. An `Amount`-typed field header with no value after it
  ends up here.
- `PathType.fromParser` peeks after each hop. A path set that is cut off right after a hop ends up here.

`XrplBinaryCodec.decode` throws the same `IllegalArgumentException` directly (see section 31).

`BinaryParser.skip(int bytesToSkip)` previously moved the cursor by whatever it was given. It could move the cursor
past the end of the buffer, or backwards for a negative argument. It now throws `IllegalArgumentException` in both
cases and leaves the cursor where it was:

```
tried to skip <bytesToSkip> byte(s) but only <remainingBytes> remain
bytesToSkip must not be negative, but was <bytesToSkip>
```

Skipping exactly to the end of the buffer is still allowed, and so is `skip(0)`.

**Migration:**

```java
// Before (v6.x.x):
try {
  parser.peek();
} catch (StringIndexOutOfBoundsException e) {
  // handle truncated input
}

// After (v7.0.0):
try {
  parser.peek();
} catch (IllegalArgumentException e) {
  // handle truncated input
}
```

Code that used `skip` with a negative argument to rewind the parser has no replacement; build a new `BinaryParser`
over the same hex instead. Code that skipped past the end and relied on a later `read` to fail should expect the
`IllegalArgumentException` from `skip` itself.

### 17. `PrivateKey` rejects out-of-range secp256k1 keys

A secp256k1 private key is a scalar in the range `[1, N-1]`, where `N` is the order of the curve
(`0xFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFEBAAEDCE6AF48A03BBFD25E8CD0364141`). `PrivateKey` previously accepted any 32 bytes
for a secp256k1 key and left the range check to whichever signing or key-derivation code later consumed the key.
`PrivateKey.fromNaturalBytes()`, `PrivateKey.fromPrefixedBytes()`, and the deprecated `PrivateKey.of()` now throw
`IllegalArgumentException` when the key type is secp256k1 and the value is zero or is greater than or equal to `N`:

```
secp256k1 private keys must be in the range [1, N-1], where N is the order of the secp256k1 curve.
```

ed25519 keys are unaffected, because every 32-byte value is a valid ed25519 private key. Keys derived from a `Seed`
are always in range, so this only affects callers that supply raw secp256k1 key bytes.

**Migration:**

No change is needed for valid keys. Code that builds a secp256k1 `PrivateKey` from untrusted or placeholder bytes
(for example, an all-zero or all-`0xFF` value in a test fixture) must supply an in-range value, or handle the
exception:

```java
// Before (v6.x.x): succeeds, and fails later (or not at all) when the key is used.
PrivateKey privateKey = PrivateKey.fromNaturalBytes(untrustedBytes, KeyType.SECP256K1);

// After (v7.0.0):
try {
  PrivateKey privateKey = PrivateKey.fromNaturalBytes(untrustedBytes, KeyType.SECP256K1);
} catch (IllegalArgumentException e) {
  // handle an invalid secp256k1 private key
}
```

### 18. secp256k1 signature verification returns `false` for malformed or non-canonical signatures

Verifying a secp256k1 signature through `BcSignatureService` or `BcDerivedKeySignatureService` (`verify()` and
`verifyMultiSigned()`) previously threw an unchecked exception for most invalid signature encodings. Which
exception depended on the bytes: `IllegalArgumentException` for a well-formed but non-canonical signature (for
example a high-S value), and `ClassCastException`, `ArrayIndexOutOfBoundsException`, `NullPointerException`, or a
`RuntimeException` wrapping an `IOException` for bytes that are not a DER signature at all. All of these now
return `false`.

For `verifyMultiSigned()`, this means one signer with an unparseable signature no longer makes the whole call
throw. That signer is counted as invalid, and the result depends on whether the remaining signers meet
`minSigners`.

Verification is also stricter about the encoding. A signature is accepted only if its bytes are the single
canonical DER encoding of `r` and `s`, which is the rule xrpld applies. Previously, a valid `r` and `s` wrapped
in a different encoding verified as `true`: trailing bytes after the SEQUENCE, a long-form length, extra elements
after `s`, or an `r` or `s` missing its leading `0x00` byte. xrpld rejects all of these, and `verify()` now
returns `false` for them.

Signing is unchanged, and Ed25519 verification already returned `false` for malformed signatures.

`EcDsaSignature.fromDer(byte[])` follows the same rules. It never returns `null` (it used to for a SEQUENCE
whose elements were not INTEGERs) and throws `IllegalArgumentException` for every input that is not a canonical
DER signature, in place of the mix of exception types listed above.

**Migration:**

```java
// Before (v6.x.x):
boolean valid;
try {
  valid = signatureService.verify(signer, transaction);
} catch (IllegalArgumentException e) {
  valid = false; // non-canonical signature
}

// After (v7.0.0):
boolean valid = signatureService.verify(signer, transaction);
```

Code that relied on the exception to tell a non-canonical signature apart from a signature that does not match
should call `EcDsaSignature.fromDer()` on the signature bytes first; it throws `IllegalArgumentException` with a
message naming the rule that failed.

### 19. Deprecated `Secp256k1.EC_PARAMETERS` and `Secp256k1.EC_DOMAIN_PARAMETERS` removed

The deprecated `Secp256k1.EC_PARAMETERS` and `Secp256k1.EC_DOMAIN_PARAMETERS` constants have been removed. Use
`BcKeyUtils.PARAMS` (an `ECDomainParameters`) instead. The rest of the `Secp256k1` interface (`SECP256K1_PREFIX`,
`toUnsignedByteArray()`, and `withZeroPrefixPadding()`) is unchanged.

**Migration:**

```java
// Before (v6.x.x)
ECDomainParameters params = Secp256k1.EC_DOMAIN_PARAMETERS;
X9ECParameters x9Params = Secp256k1.EC_PARAMETERS;

// After (v7.0.0)
ECDomainParameters params = BcKeyUtils.PARAMS;
X9ECParameters x9Params = CustomNamedCurves.getByName("secp256k1"); // only if an X9ECParameters is really needed
```

The replacement is not the same curve object type. The removed constants were built from BouncyCastle's
`SECNamedCurves`, whose `getCurve()` returns a generic `ECCurve.Fp` (`BigInteger` field arithmetic).
`BcKeyUtils.PARAMS` uses BouncyCastle's `SecP256K1Curve` (fixed-limb field arithmetic), which is faster and is the
curve on which BouncyCastle's constant-time scalar multiplication has value-independent timing. Seed-based secp256k1
key derivation in `Seed` now runs on this curve too.

The two curves describe the same group, so derived keys, addresses, signatures, and point encodings are identical, and
`ECCurve.equals()` / `ECPoint.equals()` return `true` across them. Most callers only need the rename. Two patterns need
more care:

- `SecP256K1Curve` extends `ECCurve.AbstractFp`, not `ECCurve.Fp`, so casting `BcKeyUtils.PARAMS.getCurve()` to
  `ECCurve.Fp` throws `ClassCastException`.
- `ECPoint.add()` and `ECPoint.subtract()` throw `ClassCastException` when one point comes from `BcKeyUtils.PARAMS` and
  the other from a generic curve such as `SECNamedCurves.getByName("secp256k1")`. Import the foreign point first:

```java
ECPoint imported = BcKeyUtils.PARAMS.getCurve().importPoint(otherPoint);
ECPoint sum = BcKeyUtils.PARAMS.getG().multiply(k).add(imported);
```

### 20. XChainBridge support removed

xrpld removed the `XChainBridge` amendment ([XRPLF/rippled#8255](https://github.com/XRPLF/rippled/pull/8255)). It was
never enabled on Mainnet, Testnet or Devnet. Most XChain types in xrpl4j were marked `@Beta`, but
`XChainModifyBridgeFlags`, the codec's `XChainBridgeType`, and the `XChainClaimId` and `XChainCount` Jackson serializers
were not. The following are removed:

- Transactions `XChainAccountCreateCommit`, `XChainAddAccountCreateAttestation`, `XChainAddClaimAttestation`,
  `XChainClaim`, `XChainCommit`, `XChainCreateBridge`, `XChainCreateClaimId` and `XChainModifyBridge`, their
  `TransactionType` constants, and `XChainModifyBridgeFlags`.
- Ledger objects `BridgeObject`, `XChainOwnedClaimIdObject` and `XChainOwnedCreateAccountClaimIdObject`, their
  `LedgerEntryType` and `MetaLedgerEntryType` constants, and their `Meta*` counterparts.
- In `model.ledger`: `Attestation`, `AttestationClaim` and `AttestationCreateAccount`; and `XChainClaimAttestation`,
  `XChainClaimProofSig`, `XChainCreateAccountAttestation` and `XChainCreateAccountProofSig` with their `Meta*`
  counterparts.
- `XChainBridge`, `XChainClaimId` and `XChainCount` in `model.transactions`, and the `XChainClaimIdSerializer`,
  `XChainClaimIdDeserializer`, `XChainCountSerializer` and `XChainCountDeserializer` Jackson modules.
- The codec's `XChainBridge` JSON type and `XChainBridgeType`.
- `LedgerEntryRequestParams.bridge(...)`, `bridgeAccount()` and `bridge()`.
- `TransactionSigner.sign(P, Attestation)` and `SignatureUtils.toSignableBytes(Attestation)`.

Two behaviours change:

- `LedgerEntryType.forValue()` throws `IllegalArgumentException` for `"Bridge"`, `"XChainOwnedClaimID"` and
  `"XChainOwnedCreateAccountClaimID"`.
- These ledger entries now deserialize as `UnknownLedgerObject` from `account_objects` and `ledger_entry`.

**Migration:** delete code that uses these types. A custom `TransactionSigner` or `SignatureService` implementation must
also delete its `sign(P, Attestation)` override, since the interface no longer declares it.

### 21. `UnsignedByteArray` no longer shares `UnsignedByte` instances with its inputs

`UnsignedByte` is mutable: `destroy()` zeroes it. `UnsignedByteArray` used to store the `UnsignedByte` instances it was
given, so destroying one array could zero bytes that another array, or a shared constant such as
`PrivateKey.ED2559_PREFIX`, still used. Every method that stores an `UnsignedByte` in an array, or builds a new array
from an existing one, now copies it. No signature changed, so nothing fails at compile time. Three changes can alter the
behavior of existing code:

- `slice(int, int)` returned a live view of its parent. Writing to the slice with `set()`, or calling `destroy()` on it,
  changed the parent. It now returns an independent copy, and the parent is unaffected. The reverse also holds:
  calling `destroy()` on the parent no longer zeroes a slice taken from it. Code that keeps a slice of secret material
  must destroy that slice as well as the parent.
- `new UnsignedByteArray(List<UnsignedByte>)` wrapped the caller's list. Elements added to or removed from that list
  afterwards showed up in the array. The constructor now copies the list and each element.
- `getUnsignedBytes()` returned the array's backing list, so a caller could add, remove or replace elements through it.
  It now returns a read-only view, and those calls throw `UnsupportedOperationException`. Change the array with
  `append()` or `set()` instead.

`of(UnsignedByte...)`, `append(UnsignedByte)`, `append(UnsignedByteArray)`, `set(int, UnsignedByte)` and `reverse()`
copy in the same way, so the instance stored in the array is no longer the instance that was passed in.

`get(int)` is unchanged. It returns the array's own `UnsignedByte`, not a copy, so destroying the returned byte zeroes
that byte in the array. The elements of the `getUnsignedBytes()` view are the array's own instances in the same way.

**Migration:**

```java
// Before (v6.x.x): destroying a slice wiped those bytes in the parent
keyBytes.slice(0, 16).destroy();

// After (v7.0.0): a slice is a copy, so destroy the parent itself
keyBytes.destroy();

// Before (v6.x.x): destroying the parent also wiped a slice that was kept
UnsignedByteArray firstHalf = keyBytes.slice(0, 16);
keyBytes.destroy();

// After (v7.0.0): the slice holds its own copy of the bytes, so destroy both
UnsignedByteArray firstHalf = keyBytes.slice(0, 16);
keyBytes.destroy();
firstHalf.destroy();

// Before (v6.x.x): a write through a slice changed the parent
buffer.slice(4, 8).set(0, UnsignedByte.of(0x01));

// After (v7.0.0): write to the parent at the absolute index
buffer.set(4, UnsignedByte.of(0x01));

// Before (v6.x.x): elements could be added through the backing list
bytes.getUnsignedBytes().add(UnsignedByte.of(0x01));

// After (v7.0.0): the list is read-only, so append to the array
bytes.append(UnsignedByte.of(0x01));
```

### 22. Hex parsing accepts only ASCII hex digits

`UnsignedByte.of(String)` parsed each digit with `BigInteger`, which accepts every character that Unicode classifies as
a digit, such as fullwidth `Ａ` (U+FF21) and Arabic-Indic `٣` (U+0663). `UnsignedByteArray.fromHex()` also upper-cased
its input first, which turned some non-hex characters into hex digits: `ﬀ` (U+FB00) upper-cases to `FF`, so the
one-character string `"ﬀ"` decoded to the byte `0xFF`.

Both now accept only the ASCII characters `0-9`, `a-f` and `A-F`, and throw `NumberFormatException` for anything else.
The same applies to everything that parses hex through them: `ByteUtils.parse()`, `BinaryParser.peek()` and
`BinaryParser.read()`, and so `XrplBinaryCodec.decode()` and the encoding of hex-valued JSON fields. Upper-case,
lower-case and mixed-case hex is still accepted, and the exception type for invalid hex is unchanged.

The message of the `NumberFormatException` no longer contains the rejected character.

`UnsignedByte.of(String)` also requires exactly two characters now, and throws `NumberFormatException` otherwise. It
used to parse the whole string as one number, so a one-character string such as `"A"` gave `0x0A` and a longer string
with leading zeros such as `"0AB"` gave `0xAB`. `UnsignedByteArray.fromHex()` and `ByteUtils.parse()` still left-pad
odd-length input with a zero, so they are unaffected.

**Migration:**

```java
// Before (v6.x.x): non-ASCII digits were accepted
UnsignedByteArray.fromHex("\uFF21\uFF21"); // 0xAA
UnsignedByteArray.fromHex("\uFB00");       // 0xFF

// After (v7.0.0): both throw NumberFormatException. Pass ASCII hex.
UnsignedByteArray.fromHex("AA");
UnsignedByteArray.fromHex("FF");
```

### 23. `BcSignatureService` takes signer `Supplier`s instead of signer instances

The `BcSignatureService(SignatureUtils, Ed25519Signer, ECDSASigner)` constructor is removed. BouncyCastle signers
hold a reference to the last key they were initialized with, so a signer held by the service kept the most recently
used private key reachable for as long as the service was, even after the caller destroyed its `PrivateKey`. The
service now obtains a signer for each sign or verify operation from a `Supplier`.

The no-argument constructor is unchanged. Code that passed its own signers should pass suppliers that create them:

```java
// Before (v6.x.x):
SignatureService<PrivateKey> signatureService = new BcSignatureService(
  signatureUtils,
  new Ed25519Signer(),
  new ECDSASigner(new HMacDSAKCalculator(new SHA256Digest()))
);

// After (v7.0.0):
SignatureService<PrivateKey> signatureService = new BcSignatureService(
  signatureUtils,
  Ed25519Signer::new,
  () -> new ECDSASigner(new HMacDSAKCalculator(new SHA256Digest()))
);
```

Each supplier should return a new signer on every call. A supplier that returns a shared instance restores the old
behavior, including the retained key.

### 24. `BinaryParser.readFieldHeader()` and `AmountType` throw `IllegalArgumentException` instead of `Error`

`BinaryParser.readFieldHeader()` previously threw `new Error("Cannot read FieldOrdinal, type_code out of range")` when
an extended type code was below 16, and `new Error("Cannot read FieldOrdinal, field_code out of range")` when an
extended field code was below 16. `AmountType` threw `new Error("Decimal precision out of range")` when decoding an IOU
amount whose precision or exponent is out of range, and `new Error("Decimal place found in integerNumberString")` from
the check that follows it. All four sites now throw `IllegalArgumentException` with the same messages, as the sites in
section 10 do.

`XrplBinaryCodec.decode` throws the same `IllegalArgumentException` directly in all four cases (see section 31).

**Migration:**

```java
// Before (v6.x.x):
try {
  XrplBinaryCodec.getInstance().decode(hex);
} catch (Error e) {
  // handle malformed input
}

// After (v7.0.0):
try {
  XrplBinaryCodec.getInstance().decode(hex);
} catch (IllegalArgumentException e) {
  // handle malformed input
}
```

### 25. Binary codec accepts symbols in 3-character currency codes

xrpld allows a 3-character currency code to contain letters, digits, and the symbols `<>(){}[]|?!@#$%^&*`. The
binary codec's `CurrencyType` previously allowed only letters and digits, so it could not encode a code such as
`$$$`, and it decoded such a currency to its 40-character hex form. It now uses the same character set as xrpld.

This changes two behaviors of `XrplBinaryCodec` and of anything built on it, such as transaction signing:

- **Encoding:** a 3-character code that contains only allowed characters, such as `$$$` or `A&B`, is now encoded.
  Previously it threw `IllegalArgumentException` with the message `Unsupported Currency representation: $$$`.
  3-character codes containing any other character (for example a space, `.`, `-`, `~`, or a non-ASCII character)
  are still rejected.
- **Decoding:** a 20-byte currency whose three code bytes (offsets 12–14) are all in the allowed set, and whose other
  17 bytes are all zero, now decodes to the 3-character code. Previously a code containing a symbol decoded to 40
  characters of hex. For example, `0000000000000000000000002424240000000000` decoded to itself in v6 and decodes to
  `$$$` in v7. This matches the currency code that xrpld reports for the same bytes. A currency with a nonzero byte
  anywhere else, such as `2400000000000000000000002424240000000000`, still decodes to hex, as it did in v6.

`XRP` is unchanged: the code `XRP` encodes to the all-zero native currency, and a non-native currency whose code
bytes spell `XRP` still decodes to hex.

**Migration:**

No change is needed to encode currency codes. Code that decodes binary and compares a currency against the
40-character hex form of a symbol code (three allowed code bytes at offsets 12–14, every other byte zero) should
compare against the 3-character code instead. Comparisons against any other hex currency are unaffected, because those
currencies still decode to hex:

```java
String json = XrplBinaryCodec.getInstance().decode(hex);

// Before (v6.x.x): "currency" : "0000000000000000000000002424240000000000"
// After (v7.0.0):  "currency" : "$$$"
```

A decoded 3-character currency code is therefore no longer always alphanumeric. Code that validates a decoded code
against a pattern such as `[A-Za-z0-9]{3}`, or that places one unescaped into a URL, HTML, a file name, or a query,
should allow for the symbols `<>(){}[]|?!@#$%^&*`.

### 26. `SubmitMultiSignedResult.transaction()` renamed to `transactionResult()`

`SubmitMultiSignedResult.transaction()` returns a `TransactionResult<TxnType>`, not a `Transaction`, so it has been
renamed to `transactionResult()`. This matches the equivalent accessor on `SubmitResult`. The builder method on
`ImmutableSubmitMultiSignedResult.Builder` is renamed the same way. There is no deprecated `transaction()` alias.

The JSON property is unchanged: the value is still read from and written to `tx_json`, so the `submit_multisigned`
response from xrpld deserializes exactly as before.

**Migration:**

```java
SubmitMultiSignedResult<Payment> result = xrplClient.submitMultisigned(multiSignedPayment);

// Before (v6.x.x):
Hash256 hash = result.transaction().hash();
Payment payment = result.transaction().transaction();

// After (v7.0.0):
Hash256 hash = result.transactionResult().hash();
Payment payment = result.transactionResult().transaction();
```

Code that builds a `SubmitMultiSignedResult` directly (for example, in a test) must call
`.transactionResult(...)` on the builder instead of `.transaction(...)`.

### 27. `"-0"` XRP and MPT amounts encode as canonical positive zero

The binary codec previously carried the leading `-` of a zero amount into the encoded sign bit. An XRP amount of
`"-0"` encoded as `0000000000000000`, and an MPT amount with a `value` of `"-0"` encoded with a leading byte of
`0x20`. The model layer can produce such a value: `XrpCurrencyAmount.ofDrops(UnsignedLong.ZERO, true)` serializes
to `"-0"`.

xrpld canonicalizes a zero XRP or MPT amount that it builds from JSON to non-negative, so it never produces either
of those encodings from JSON. When it parses binary, it rejects XRP `0000000000000000` ("negative zero is not
canonical"), so a transaction built from a `"-0"` XRP amount could be encoded and signed but not submitted. An MPT
zero with a leading byte of `0x20` is different: xrpld's binary parser accepts it, keeps the sign bit as parsed,
and writes `0x20` back when it re-serializes the amount.

Both `"-0"` forms now encode as positive zero, the same bytes as `"0"`: `4000000000000000` for XRP and a leading
byte of `0x60` for MPT.

Decoding is normalized the same way. An MPT amount with a leading byte of `0x20` and a zero value now decodes to a
`value` of `"0"` instead of `"-0"`, which is also what xrpld's own JSON shows for that amount. XRP
`0000000000000000` already decoded to `"0"`. As a result, decoding and then re-encoding is not byte-preserving for
that one non-canonical MPT input: a blob holding `0x20` followed by a zero value decodes to `"0"` and re-encodes
with `0x60`, where v6 reproduced the original `0x20`. If you need the exact bytes of a blob you received (for
example to hash it or to verify a signature over it), use the blob itself rather than the result of decoding and
re-encoding it.

Non-zero negative amounts are unchanged, and so are issued-currency (IOU) amounts, where every zero already
encoded as `8000000000000000`.

**Migration:**

```java
// Before (v6.x.x):
binaryCodec.encode("{\"Amount\":\"-0\"}"); // 610000000000000000

// After (v7.0.0):
binaryCodec.encode("{\"Amount\":\"-0\"}"); // 614000000000000000
```

No code change is needed unless you compare encoded bytes or signing hashes against values produced by an earlier
version from a `"-0"` amount, or rely on decode-then-encode reproducing an MPT `0x20` zero.
`MptCurrencyAmount.isNegative()` is a model-layer method and is not affected: it still returns `true` for a
`value` of `"-0"`.

### 28. `XrplClient.isFinal()` returns `NOT_FINAL` when the transaction lookup is inconclusive

`XrplClient.isFinal()` looks a transaction up with the `tx` method and, when it is not found, decides whether it has
expired. Previously every `JsonRpcClientErrorException` from that lookup was treated as "not found". An error
response such as `tooBusy`, or a response that could not be deserialized, could therefore lead to `EXPIRED` or
`EXPIRED_WITH_SPENT_ACCOUNT_SEQUENCE` for a transaction that had in fact been validated, because a validated
transaction advances the account sequence itself.

Now only an error response whose `error` field is `txnNotFound` is treated as "not found". For any other
`JsonRpcClientErrorException` from the lookup, `isFinal()` logs a warning and returns `FinalityStatus.NOT_FINAL`, as
it already does when one of its other lookups throws that exception. In v6.x.x, some responses that could not be
deserialized made `isFinal()` throw an unchecked exception instead; those now also return `NOT_FINAL`.

`isFinal()` still catches only `JsonRpcClientErrorException`. A failure to reach the server is thrown by the
underlying HTTP client as an unchecked exception and propagates to the caller, as it did in v6.x.x.

To support this, `JsonRpcClientErrorException` has a new `errorCode()` accessor, which holds the `error` field of an
error response and is empty for any other failure, and a new `(String errorCode, String errorMessage)` constructor.

**Migration:**

- Code that polls `isFinal()` needs no change, but should bound its polling: a transaction whose `tx` response can
  never be read is reported as `NOT_FINAL` indefinitely, with a warning in the log on each attempt.
- The protected method `XrplClient.getValidatedTransaction()` now declares `throws JsonRpcClientErrorException`. A
  subclass that calls it must handle the exception. A subclass that overrides it compiles unchanged.
- A custom `JsonRpcClient` that overrides `checkForError()` should construct its exceptions with the new two-argument
  constructor. Otherwise `errorCode()` is empty and `isFinal()` reports `NOT_FINAL` for a transaction the server says
  it cannot find, instead of going on to check whether it has expired.

```java
// Before (v6.x.x):
Optional<? extends TransactionResult<? extends Transaction>> result = getValidatedTransaction(hash);

// After (v7.0.0):
try {
  Optional<? extends TransactionResult<? extends Transaction>> result = getValidatedTransaction(hash);
} catch (JsonRpcClientErrorException e) {
  // The lookup was inconclusive; the transaction may or may not have been validated.
}
```

### 29. JSON keys are matched case-sensitively and duplicate keys are rejected

Two related behaviors of JSON input have changed. Both closed the same gap: a JSON document could name a field twice,
and xrpl4j silently kept the last value. Applications that inspect a transaction's raw JSON and then deserialize it
should upgrade, because the deserialized transaction could differ from the JSON they inspected.

**Property names are matched case-sensitively.** Previously the mapper returned by `ObjectMapperFactory.create()`
treated `destination`, `DESTINATION` and `Destination` as the same property of an xrpl4j type. In v7.0.0 only the
exact name binds. Any other spelling is an unknown property. On most xrpl4j types an unknown property is ignored.
A transaction is different, because it keeps unknown properties in `unknownFields()` and writes them back out when
it is serialized: there, a key that differs from one of the transaction's own fields only by letter case is rejected
with a `JsonMappingException`. Other unknown keys on a transaction are still kept in `unknownFields()`.

```java
String json = "{\"TransactionType\":\"Payment\", ... ,"
  + "\"Destination\":\"rN7n7otQDd6FczFgLdSqtcsAUxDkw6fzRH\",\"Amount\":\"1000\","
  + "\"destination\":\"rPT1Sjq2YGrBMTttX4GZHjKu9dyfzbpAYe\",\"amount\":\"100000000\"}";
Payment payment = ObjectMapperFactory.create().readValue(json, Payment.class);

// Before (v6.x.x): the lower-case keys replaced the canonical ones
payment.destination();    // rPT1Sjq2YGrBMTttX4GZHjKu9dyfzbpAYe
payment.amount();         // 100000000 drops
payment.unknownFields();  // {}

// After (v7.0.0): the lower-case keys are rejected
assertThatThrownBy(() -> ObjectMapperFactory.create().readValue(json, Payment.class))
  .isInstanceOf(JsonMappingException.class)
  .hasMessageContaining("only by letter case");
```

A transaction is rejected whether or not the canonical key is also present, so `destinationTag` with no
`DestinationTag` fails too, rather than being dropped from the typed transaction and re-emitted from
`unknownFields()`. This check applies to JSON being deserialized; it does not inspect entries you add yourself with
a transaction builder's `putUnknownFields`.

On types other than transactions a non-canonical spelling is ignored, so a required field supplied only that way
fails to deserialize because the field is missing, and an optional one is left empty.

`XrplBinaryCodec` matches the keys of nested objects (issued-currency and MPT amounts, path steps, issues and
cross-chain bridges) case-sensitively as well. A nested object with a key in the wrong letter case, such as `VALUE`
next to `value` in an amount, is rejected with an `IllegalArgumentException` whose root cause is Jackson's
`UnrecognizedPropertyException`. Previously the codec bound both keys to the same field and encoded whichever came
last. A top-level key the codec does not recognize, including a case variant such as `destination`, is not encoded,
as before; the canonical key's value is the one that is encoded.

**Duplicate keys are rejected.** A JSON object that contains the same key more than once, at any depth, now throws
a `JsonProcessingException` with a message such as `Duplicate field 'Destination'`. The concrete type is
`JsonParseException`, or a `JsonMappingException` when the duplicate is found while binding a nested property.
Previously the last occurrence was used. This applies to:

- every read through the mapper returned by `ObjectMapperFactory.create()`, including `readTree` and reads of your own
  types. Duplicate detection is done by the JSON parser, which does not know which type is being bound, so unlike the
  behaviors in section 9 it cannot be limited to xrpl4j types;
- every `XrplBinaryCodec` method that accepts JSON (`encode`, `encodeForSigning`, `encodeForMultiSigning`, and so on).

**Migration:**

- Send xrpl4j the field names exactly as xrpld spells them. JSON produced by xrpld or by xrpl4j itself is expected to
  already do so. One xrpl4j field relied on the old case-insensitive matching and has been corrected:
  `NfTokenOfferObject.expiration()` and `MetaNfTokenOfferObject.expiration()` now read and write `Expiration`, as
  xrpld names it. Before v7.0.0 xrpl4j wrote this field as `expiration`, so JSON of these two types that an earlier
  xrpl4j version serialized and you stored no longer yields an expiration when read back. If you find another xrpld
  field that no longer binds, please report it.
- If you parse JSON from an untrusted source, treat a non-empty `unknownFields()` on a transaction as a signal worth
  checking before signing. It can no longer hold a case variant of a known field, but it still holds any other key
  xrpl4j does not model.
- If you build your own mapper and register `Xrpl4jModule` on it, enable duplicate detection yourself; the module
  cannot do so on your behalf:

```java
ObjectMapper mapper = JsonMapper.builder()
  .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
  .addModule(new Xrpl4jModule())
  // ... the other modules ObjectMapperFactory.create() registers
  .build();
```

### 30. `XrplBinaryCodec.decode` rejects structurally invalid objects

`XrplBinaryCodec.decode` previously accepted several byte layouts that xrpld rejects when it deserializes an
object, and returned JSON that did not describe the bytes faithfully. Each of these now throws
`IllegalArgumentException`:

| Input                                                    | v6.x.x behavior                                         |
|----------------------------------------------------------|---------------------------------------------------------|
| Object end marker (`E1`) at the top level                | Parsing stopped there; any bytes after it were dropped  |
| The same field twice in one object, at any nesting depth | The last occurrence replaced the earlier one            |
| Array end marker (`F1`) inside an object                 | Read as an array-typed field named `ArrayEndMarker`     |
| Object end marker inside an array                        | Read as an array element                                |
| A field of any type other than object inside an array    | Read as an array element, then re-read as an object     |
| A nested object that ends before its end marker (`E1`)   | Read as if the end marker were present                  |
| An array that ends before its end marker (`F1`)          | Read as if the end marker were present                  |

`STObjectType.toJson` also rejects an object end marker anywhere in the object's own bytes; previously it stopped
there and dropped the bytes after it.

Because the top-level object must now be read to the last byte, `decode` never returns a result for a blob it has only
partly consumed. The same checks apply to `STObjectType.fromParser`, `STObjectType.toJson`,
`STArrayType.fromParser` and `STArrayType.toJson`. `STObjectType.fromParser` still stops at an object end marker,
because it reads nested objects; the new `STObjectType.fromTopLevelParser` is the variant that rejects one.

Canonical field order is still not required. xrpld does not require it when it deserializes a transaction, so a
field that is out of order but not duplicated decodes as before.

xrpld 3.5.0 rejects all seven layouts. Earlier versions of xrpld accept a nested object or array that has no end
marker, and check for a top-level object end marker only in transactions; `decode` is stricter than those versions
there. xrpld always writes the end markers when it serializes an object, so a transaction, ledger entry or metadata
blob returned by a server of any version is not affected.

**Migration:** no change is needed to decode well-formed input. Code that passes `decode` output on to other systems
can treat the new `IllegalArgumentException` as a malformed blob.

### 31. `BinaryParser` no longer wraps `IllegalArgumentException`

`BinaryParser.readFieldValue` and `BinaryParser.readType` previously caught every exception thrown while reading a
value and rethrew it as `RuntimeException("could not instantiate field of type ...")`. Through
`XrplBinaryCodec.decode`, a field nested inside objects and arrays was wrapped once per level, so the exception that
described the problem sat one or more `getCause()` calls deep.

Both methods now let an `IllegalArgumentException` propagate unchanged. `XrplBinaryCodec.decode` therefore throws
the original `IllegalArgumentException`, with its original message, for input that is invalid for a field's type.
This includes a blob that ends in the middle of a field (section 14) and a malformed field header (section 24). An
exception of any other type is still wrapped in a `RuntimeException` with the original exception as its cause.

`IllegalArgumentException` is a `RuntimeException`, so `catch (RuntimeException e)` still catches it. Only code that
reads the wrapper's message or walks the cause chain needs to change.

**Migration:**

```java
// Before (v6.x.x): the IllegalArgumentException was one or more causes deep
try {
  binaryCodec.decode(hex);
} catch (RuntimeException e) {
  Throwable cause = e;
  while (cause.getCause() != null) {
    cause = cause.getCause();
  }
  if (cause instanceof IllegalArgumentException) {
    // handle invalid input
  }
}

// After (v7.0.0): it is thrown directly
try {
  binaryCodec.decode(hex);
} catch (IllegalArgumentException e) {
  // handle invalid input
}
```

## New in v7.0.0: Single Asset Vault and Lending Protocol V1.1

Everything in this section is an addition: nothing here removes or changes an existing API, so none of it on its own
requires a change to v6.x.x code. The [Breaking Changes](#breaking-changes) above still apply to a v6.x.x codebase
regardless of whether it uses Vaults. These additions are listed here because the `Issue` refactor in
[1. Issue Model](#1-issue-model) was made to support them, and because applications upgrading to v7.0.0 in order to
use Vaults will want the full surface in one place.

All of the types below are annotated `@Beta` until the `SingleAssetVault` and `LendingProtocol` amendments are
enabled on Mainnet; their APIs may change in a minor release.

### Closed-ended vaults: `VaultKind`, `SubscriptionDate` and `RedemptionDate`

`VaultCreate` gained three optional fields that together describe a *closed-ended* vault — one with a defined
subscription/investment/redemption lifecycle, as opposed to the default open-ended kind:

```java
VaultCreate vaultCreate = VaultCreate.builder()
  .account(ownerAddress)
  .fee(fee)
  .sequence(sequence)
  .asset(Issue.XRP)
  .vaultKind(VaultKind.CLOSED_ENDED)
  .subscriptionDate(subscriptionDate) // seconds since the Ripple Epoch
  .redemptionDate(redemptionDate)
  .signingPublicKey(publicKey)
  .build();
```

`VaultCreate.check()` enforces the structural rules only:

- `SubscriptionDate` and `RedemptionDate` are allowed **only** when `vaultKind()` is `VaultKind.CLOSED_ENDED`.
- When `vaultKind()` is `VaultKind.CLOSED_ENDED`, **both** are required.
- `RedemptionDate` must be strictly after `SubscriptionDate`.

It deliberately does **not** enforce xrpld's numeric bounds on the investment period (the gap between the two
dates). `VaultCreate.MIN_INVESTMENT_PERIOD_SECONDS` and `VaultCreate.MAX_INVESTMENT_PERIOD_SECONDS` are published as
documented helpers for callers who want to check locally, but xrpl4j leaves the decision to xrpld. This matters
because Immutables' `@Value.Check` also runs when Jackson deserializes a transaction read back off the ledger: if
xrpl4j rejected an out-of-bounds investment period, a released version would stop being able to parse valid
on-ledger `VaultCreate` transactions — and therefore entire `account_tx` pages — as soon as xrpld changed the
bound. It has already moved once, from 60 seconds to 180.

Once the `LendingProtocolV1_1` amendment is enabled, a `LoanBrokerSet` may only attach a LoanBroker to a
closed-ended vault; submitting one against an open-ended vault is rejected. xrpld is the authority on how this
interacts with LoanBrokers that already exist on open-ended vaults — xrpl4j does not model that, and imposes no
client-side check of its own here.

### `VaultObject` and `MetaVaultObject`: `LEVersion`, `VaultKind` and the lifecycle dates

The same lifecycle fields are readable off the ledger object and out of transaction metadata:

| Accessor | `VaultObject` | `MetaVaultObject` |
| --- | --- | --- |
| `leVersion()` | `UnsignedInteger`, defaults to `UnsignedInteger.ZERO` | `Optional<UnsignedInteger>` |
| `vaultKind()` | `VaultKind`, defaults to `VaultKind.OPEN_ENDED` | `Optional<VaultKind>` |
| `subscriptionDate()` | `Optional<UnsignedLong>` | `Optional<UnsignedLong>` |
| `redemptionDate()` | `Optional<UnsignedLong>` | `Optional<UnsignedLong>` |

`LEVersion` selects the accounting rules xrpld applies to the vault. Vaults created before `LendingProtocolV1_1`
activated carry no `LEVersion` field and are treated as version `0` (legacy accounting); vaults created afterwards
carry version `1` (LoanBroker cash-basis accounting) — but only until a later Lending Protocol amendment activates.
Once `LendingProtocolV1_2` is enabled, for example, newly created vaults carry version `2` instead. Code that reads
`leVersion()` should therefore treat it as a floor to compare against rather than a value to pin:

```java
// Prefer this ...
if (vaultObject.leVersion().longValue() >= 1L) { /* cash-basis accounting */ }

// ... over this, which breaks when the next LendingProtocol amendment activates.
if (vaultObject.leVersion().equals(UnsignedInteger.ONE)) { /* ... */ }
```

`VaultObject.vaultKind()` is omitted from serialized JSON when it is `VaultKind.OPEN_ENDED`, matching xrpld.

### `VaultDelete.memoData()`

`VaultDelete` gained an optional `memoData()` returning `Optional<VaultData>`. Despite the name, this is xrpld's
top-level `sfMemoData` field on the transaction, and is unrelated to the `Memos` array carried by every
`Transaction`.

### `CredentialIDs` on `VaultWithdraw` and `LoanBrokerCoverWithdraw`

Both transactions gained a `credentialIds()` returning `List<Hash256>` (empty by default), used to present
credentials when withdrawing from a permissioned vault. Each class validates that the list holds at most 8 entries
and that the entries are unique; violating either throws `IllegalArgumentException` at build time.

```java
VaultWithdraw withdraw = VaultWithdraw.builder()
  .account(depositorAddress)
  .fee(fee)
  .sequence(sequence)
  .vaultId(vaultId)
  .amount(amount)
  .addCredentialIds(credentialId)
  .signingPublicKey(publicKey)
  .build();
```

### Not yet supported

The `LendingProtocolV1_2`-gated vault flags — `tfVaultDepositBlock`/`tfVaultDepositUnblock` on `VaultSet`,
`tfVaultDonate` on `VaultDeposit`, and `tfVaultOwnerCanBlockDeposit` on `VaultCreate` — are not implemented in
v7.0.0. They will be added once `LendingProtocolV1_2` is supported by xrpld.


## Changes after v7.0.0

These changes are not part of v7.0.0. They apply to the first release after it.

### `condition()` is empty for escrow conditions that cannot be represented exactly

xrpld accepts escrow conditions that a `Condition` cannot represent exactly, such as a condition with a DER length field
that is padded with leading zeros. In v7.0.0, `EscrowCreate`, `EscrowObject` and `MetaEscrowObject` either failed to
deserialize such a condition, or returned a `condition()` that serialized to different bytes than the ledger contains.

On these three types, `condition()` is now empty for such a condition, and the new `conditionRawValue()` contains its
hex-encoded value. An empty `condition()` therefore no longer means that the escrow has no condition. The new
`conditionHex()` is present whenever the escrow has a condition, in either form. Conditions that a `Condition` can
represent exactly are still returned by `condition()`, and `conditionRawValue()` is empty for them.

**Migration:**

```java
// Before (v7.0.0)
if (!escrow.condition().isPresent()) {
  // the escrow has no condition
}

// After
if (escrow.condition().isPresent()) {
  // the condition is available as a Condition
} else if (escrow.conditionRawValue().isPresent()) {
  // the escrow has a condition, but it is only available as hex
} else {
  // the escrow has no condition; conditionHex() is also empty
}
```

## Backward Compatibility

- JSON serialization and deserialization use the same JSON structure as v6.x.x, with two exceptions. Property names
  are now matched case-sensitively and a JSON object that repeats a key is rejected, and
  `NfTokenOfferObject.expiration()` and `MetaNfTokenOfferObject.expiration()` now serialize as `Expiration` instead of
  `expiration`; see [JSON keys are matched case-sensitively](#29-json-keys-are-matched-case-sensitively-and-duplicate-keys-are-rejected).
- The `Issue.XRP` constant is still available and works the same way.
- All `TransactionSigner` method signatures are unchanged except the removed `sign(P, Attestation)` (see
  [XChainBridge support removed](#20-xchainbridge-support-removed)). The outer-transaction signing methods (`sign()`,
  `multiSign()`, `sponsorSign()`, `sponsorMultiSign()`, `counterpartySign()`, and `counterpartyMultiSign()`) now
  reject a transaction with a zero `fee()`; see [Transaction Fee Model](#3-transaction-fee-model) above.

## Additional Resources

- **XLS-0065 Specification**: https://github.com/XRPLF/XRPL-Standards/tree/master/XLS-0065-single-asset-vault
