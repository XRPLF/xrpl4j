# Version 7 to Version 8 Migration Guide

This guide outlines the breaking changes between v7.x.x and v8.0.0 and provides an upgrade path for applications using
xrpl4j.

## Overview

Version 8.0.0 introduces the following breaking changes:

1. **`MpTokenMetadata` is validated like the other metadata wrappers**, and values that differ only in case are now equal.

## Breaking Changes

### 1. `MpTokenMetadata` is validated like the other metadata wrappers

`MpTokenMetadata` now extends `Wrappers.Metadata`, the base class of the other hex metadata wrappers, instead of
`Wrapper<String>`. Its value must be an even number of hexadecimal characters and at most 1024 bytes (2048 hex
characters). `MpTokenMetadata.of()` throws `IllegalArgumentException` for a value that is not valid hex, such as `"ZZ"`,
`"A"` or `"ABC"`, with the message `MpTokenMetadata must be encoded in hexadecimal.`, and for a value that is too long,
with the message `MpTokenMetadata must be <= 1024 bytes or <= 2048 hex characters.` Reading a transaction or ledger
object whose `MPTokenMetadata` field is not valid, such as an `MpTokenIssuanceCreate` or an `MpTokenIssuanceObject`,
now throws Jackson's `JsonMappingException`, with the `IllegalArgumentException` as its cause. An empty value is still
accepted.

`equals()` and `hashCode()` now ignore the case of the hex value, so `MpTokenMetadata.of("ab")` equals
`MpTokenMetadata.of("AB")`. `value()` still returns the string as it was given. An `MpTokenMetadata` is no longer
equal to another metadata type with the same value: `MpTokenMetadata.of("AB").equals(VaultData.of("AB"))` was `true`
and is now `false`.

The Java serialized form of `MpTokenMetadata`, `VaultData`, `LoanBrokerData` and `LoanData` has changed, because they
share the `Wrappers.Metadata` base class. An instance of any of them serialized with `java.io` serialization by v7.x.x
cannot be deserialized by v8.0.0, nor the reverse; both throw `InvalidClassException`. JSON is unaffected.

**Migration:**

```java
// Before (v7.x.x): any string was accepted, and equality was case-sensitive
MpTokenMetadata.of("ZZ");                                     // accepted
MpTokenMetadata.of("A");                                      // accepted
MpTokenMetadata.of("ab").equals(MpTokenMetadata.of("AB"));    // false
MpTokenMetadata.of("AB").equals(VaultData.of("AB"));          // true

// After (v8.0.0)
MpTokenMetadata.of("ZZ");                                     // throws IllegalArgumentException
MpTokenMetadata.of("A");                                      // throws IllegalArgumentException
MpTokenMetadata.of("ab").equals(MpTokenMetadata.of("AB"));    // true
MpTokenMetadata.of("AB").equals(VaultData.of("AB"));          // false
MpTokenMetadata.of("");                                       // still accepted

// Reading JSON with an invalid MPTokenMetadata field
try {
  objectMapper.readValue(json, MpTokenIssuanceCreate.class);
} catch (JsonMappingException e) {
  // e.getCause() is the IllegalArgumentException
}
```
