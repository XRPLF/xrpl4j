# Version 7 to Version 8 Migration Guide

This guide outlines the breaking changes between v7.x.x and v8.0.0 and provides an upgrade path for applications using
xrpl4j.

## Breaking Changes

### 1. `BcDerivedKeySignatureService` encodes key identifiers as UTF-8 by default

`BcDerivedKeySignatureService` derives each key from the server secret and `PrivateKeyReference.keyIdentifier()`. It
converted the identifier to bytes with the JVM's default charset, so an identifier containing non-ASCII characters
derived a different key, and so a different XRPL address, on JVMs with different default charsets. It now encodes the
identifier as UTF-8 unless a different charset is passed to its new three-argument constructor.

Derived keys are unchanged when either of the following is true, which covers most deployments:

- Every key identifier contains only ASCII characters (for example, UUIDs or numeric ids), and the JVM's default
  charset is ASCII-compatible. Every commonly used default charset is, including UTF-8, ISO-8859-1 and the Windows
  code pages.
- The JVM's default charset is UTF-8. This is the default on Linux and macOS, and on every platform since Java 18
  unless `-Dfile.encoding` overrides it.

Derived keys change for identifiers that contain non-ASCII characters when the JVM's default charset is not UTF-8, for
example on Windows with Java 17 or earlier. They also change for all identifiers if the default charset is not
ASCII-compatible, such as an EBCDIC charset.

**Migration:** An affected deployment keeps its existing keys by passing the charset that v7 used, which is the
default charset of the JVM that derived those keys:

```java
// Before (v7.x.x): identifiers were encoded with the JVM's default charset, e.g. windows-1252
SignatureService<PrivateKeyReference> signatureService = new BcDerivedKeySignatureService(serverSecretSupplier);

// After (v8.0.0): name that charset explicitly to keep deriving the same keys
SignatureService<PrivateKeyReference> signatureService = new BcDerivedKeySignatureService(
  serverSecretSupplier,
  CaffeineSpec.parse("maximumSize=10000,expireAfterWrite=30s"),
  Charset.forName("windows-1252")
);
```

Name the charset rather than passing `Charset.defaultCharset()`, so that the derived keys no longer depend on the JVM
that the service runs on. Check that an existing account's address is unchanged before relying on the new
configuration.

The service also now throws `IllegalArgumentException` for a key identifier that its charset cannot encode, such as
`Ω` in windows-1252, or an unpaired surrogate in any charset. It used to replace each such character with `?`, so that
distinct identifiers, for example `user_Ω` and `user_?`, derived the same key. To keep using a key that was derived
this way, pass the identifier with each such character already replaced by `?`.

`CurrencyType` in the binary codec also decoded the three bytes of a standard currency code with the default charset,
and now decodes them as ASCII. This changes nothing on a JVM with an ASCII-compatible default charset.
