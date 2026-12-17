package org.xrpl.xrpl4j.codec.binary;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.core.JsonParseException;
import com.fasterxml.jackson.core.JsonProcessingException;
import org.junit.jupiter.api.Test;

/**
 * Unit tests that verify {@link XrplBinaryCodec} rejects JSON that names the same field more than once, rather than
 * silently encoding whichever value came last.
 */
class XrplBinaryCodecDuplicateKeysTest {

  private static final String ACCOUNT = "rHb9CJAWyB4rj91VRWn96DkukG4bwdtyTh";

  private static final String CANONICAL_FIELDS =
    "\"TransactionType\":\"Payment\"," +
      "\"Account\":\"" + ACCOUNT + "\"," +
      "\"Destination\":\"rN7n7otQDd6FczFgLdSqtcsAUxDkw6fzRH\"," +
      "\"Amount\":\"1000\"," +
      "\"Fee\":\"10\"," +
      "\"Sequence\":2," +
      "\"SigningPubKey\":\"\"";

  private static final String CANONICAL_JSON = "{" + CANONICAL_FIELDS + "}";

  private static final String DUPLICATE_JSON = "{" + CANONICAL_FIELDS +
    ",\"Destination\":\"rPT1Sjq2YGrBMTttX4GZHjKu9dyfzbpAYe\",\"Amount\":\"100000000\"}";

  private static final String NESTED_DUPLICATE_JSON = "{" + CANONICAL_FIELDS +
    ",\"Memos\":[{\"Memo\":{\"MemoData\":\"AA\",\"MemoData\":\"BB\"}}]}";

  private final XrplBinaryCodec codec = XrplBinaryCodec.getInstance();

  @Test
  void encodeRejectsDuplicateKeys() {
    assertThatThrownBy(() -> codec.encode(DUPLICATE_JSON))
      .isInstanceOf(JsonParseException.class)
      .hasMessageContaining("Duplicate field 'Destination'");
  }

  @Test
  void encodeRejectsDuplicateKeysInNestedObjects() {
    assertThatThrownBy(() -> codec.encode(NESTED_DUPLICATE_JSON))
      .isInstanceOf(JsonParseException.class)
      .hasMessageContaining("Duplicate field 'MemoData'");
  }

  @Test
  void encodeForSigningRejectsDuplicateKeys() {
    assertThatThrownBy(() -> codec.encodeForSigning(DUPLICATE_JSON))
      .isInstanceOf(JsonParseException.class)
      .hasMessageContaining("Duplicate field 'Destination'");
  }

  @Test
  void encodeForMultiSigningRejectsDuplicateKeys() {
    assertThatThrownBy(() -> codec.encodeForMultiSigning(DUPLICATE_JSON, ACCOUNT))
      .isInstanceOf(JsonParseException.class)
      .hasMessageContaining("Duplicate field 'Destination'");
  }

  @Test
  void encodeAcceptsJsonWithoutDuplicateKeys() throws JsonProcessingException {
    assertThat(codec.decode(codec.encode(CANONICAL_JSON)))
      .contains("\"Destination\":\"rN7n7otQDd6FczFgLdSqtcsAUxDkw6fzRH\"")
      .contains("\"Amount\":\"1000\"");
  }
}
