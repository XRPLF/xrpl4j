package org.xrpl.xrpl4j.codec.binary;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.exc.UnrecognizedPropertyException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.stream.Stream;

/**
 * Unit tests that verify {@link XrplBinaryCodec} rejects a nested JSON object that names a field a second time in a
 * different letter case (for example {@code value} and {@code VALUE}), rather than silently encoding whichever of
 * the two came last. Duplicate detection alone does not catch this, because the two keys are not identical.
 *
 * <p>The codec reports a JSON binding failure inside a nested field as an {@link IllegalArgumentException} whose root
 * cause is Jackson's own exception, here an {@link UnrecognizedPropertyException}.</p>
 */
class XrplBinaryCodecCaseVariantKeysTest {

  private static final String ACCOUNT = "rHb9CJAWyB4rj91VRWn96DkukG4bwdtyTh";
  private static final String CANONICAL_ADDRESS = "rN7n7otQDd6FczFgLdSqtcsAUxDkw6fzRH";
  private static final String OTHER_ADDRESS = "rPT1Sjq2YGrBMTttX4GZHjKu9dyfzbpAYe";
  private static final String MPT_ISSUANCE_ID = "00000002430427B80BD2D09D36B70B969E12801065F22308";

  private static final String COMMON_FIELDS =
    "\"Account\":\"" + ACCOUNT + "\"," +
      "\"Fee\":\"10\"," +
      "\"Sequence\":2," +
      "\"SigningPubKey\":\"\"";

  /**
   * Each argument set is a transaction template with a {@code %s} placeholder inside one nested object, the
   * case-variant member to put there, and the key that must be reported as unrecognized.
   */
  static Stream<Arguments> caseVariantNestedKeys() {
    return Stream.of(
      Arguments.of(
        "issued currency amount value",
        payment("\"Amount\":{\"currency\":\"USD\",\"issuer\":\"" + CANONICAL_ADDRESS + "\",\"value\":\"1\"%s}"),
        ",\"VALUE\":\"1000000\"",
        "VALUE"
      ),
      Arguments.of(
        "issued currency amount issuer",
        payment("\"Amount\":{\"currency\":\"USD\",\"issuer\":\"" + CANONICAL_ADDRESS + "\",\"value\":\"1\"%s}"),
        ",\"Issuer\":\"" + OTHER_ADDRESS + "\"",
        "Issuer"
      ),
      Arguments.of(
        "issued currency amount currency",
        payment("\"Amount\":{\"currency\":\"USD\",\"issuer\":\"" + CANONICAL_ADDRESS + "\",\"value\":\"1\"%s}"),
        ",\"Currency\":\"EUR\"",
        "Currency"
      ),
      Arguments.of(
        "MPT amount value",
        payment("\"Amount\":{\"mpt_issuance_id\":\"" + MPT_ISSUANCE_ID + "\",\"value\":\"1\"%s}"),
        ",\"Value\":\"1000000\"",
        "Value"
      ),
      Arguments.of(
        "path hop account",
        payment("\"Amount\":\"1000\",\"Paths\":[[{\"account\":\"" + CANONICAL_ADDRESS + "\"%s}]]"),
        ",\"Account\":\"" + OTHER_ADDRESS + "\"",
        "Account"
      ),
      Arguments.of(
        "path hop issuer",
        payment(
          "\"Amount\":\"1000\",\"Paths\":[[{\"currency\":\"USD\",\"issuer\":\"" + CANONICAL_ADDRESS + "\"%s}]]"
        ),
        ",\"ISSUER\":\"" + OTHER_ADDRESS + "\"",
        "ISSUER"
      ),
      Arguments.of(
        "issue issuer",
        "{\"TransactionType\":\"AMMDeposit\"," + COMMON_FIELDS + "," +
          "\"Asset\":{\"currency\":\"USD\",\"issuer\":\"" + CANONICAL_ADDRESS + "\"%s}," +
          "\"Asset2\":{\"currency\":\"XRP\"}}",
        ",\"Issuer\":\"" + OTHER_ADDRESS + "\"",
        "Issuer"
      )
    );
  }

  private final XrplBinaryCodec codec = XrplBinaryCodec.getInstance();

  @ParameterizedTest(name = "{0}")
  @MethodSource("caseVariantNestedKeys")
  void encodeRejectsCaseVariantNestedKey(String name, String template, String variantMember, String variantKey) {
    String json = String.format(template, variantMember);

    assertThatThrownBy(() -> codec.encode(json))
      .isInstanceOf(IllegalArgumentException.class)
      .hasRootCauseInstanceOf(UnrecognizedPropertyException.class)
      .rootCause()
      .hasMessageContaining("\"" + variantKey + "\"");
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("caseVariantNestedKeys")
  void encodeForSigningRejectsCaseVariantNestedKey(
    String name, String template, String variantMember, String variantKey
  ) {
    String json = String.format(template, variantMember);

    assertThatThrownBy(() -> codec.encodeForSigning(json))
      .isInstanceOf(IllegalArgumentException.class)
      .hasRootCauseInstanceOf(UnrecognizedPropertyException.class)
      .rootCause()
      .hasMessageContaining("\"" + variantKey + "\"");
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("caseVariantNestedKeys")
  void encodeForMultiSigningRejectsCaseVariantNestedKey(
    String name, String template, String variantMember, String variantKey
  ) {
    String json = String.format(template, variantMember);

    assertThatThrownBy(() -> codec.encodeForMultiSigning(json, ACCOUNT))
      .isInstanceOf(IllegalArgumentException.class)
      .hasRootCauseInstanceOf(UnrecognizedPropertyException.class)
      .rootCause()
      .hasMessageContaining("\"" + variantKey + "\"");
  }

  /**
   * Guards the fixtures above: without the case-variant member each one is valid, so a rejection can only be caused
   * by that member.
   */
  @ParameterizedTest(name = "{0}")
  @MethodSource("caseVariantNestedKeys")
  void encodeAcceptsSameJsonWithoutCaseVariantKey(
    String name, String template, String variantMember, String variantKey
  ) throws JsonProcessingException {
    String json = String.format(template, "");

    assertThat(codec.encode(json)).isNotEmpty();
    assertThat(codec.encodeForSigning(json)).isNotEmpty();
  }

  /**
   * The codec only encodes top-level keys it knows from its field definitions. A case variant of one is not a known
   * field, so it is left out and the canonical key's value is the one encoded.
   */
  @Test
  void topLevelCaseVariantKeyIsNotEncoded() throws JsonProcessingException {
    String canonical = payment("\"Amount\":\"1000\"");
    String withCaseVariants = payment(
      "\"Amount\":\"1000\",\"amount\":\"100000000\",\"destination\":\"" + OTHER_ADDRESS + "\""
    );

    assertThat(codec.encode(withCaseVariants)).isEqualTo(codec.encode(canonical));
    assertThat(codec.encodeForSigning(withCaseVariants)).isEqualTo(codec.encodeForSigning(canonical));
  }

  private static String payment(String fields) {
    return "{\"TransactionType\":\"Payment\"," + COMMON_FIELDS + "," +
      "\"Destination\":\"" + CANONICAL_ADDRESS + "\"," + fields + "}";
  }
}
