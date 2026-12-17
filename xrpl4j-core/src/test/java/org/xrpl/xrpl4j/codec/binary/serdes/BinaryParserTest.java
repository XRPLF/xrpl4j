package org.xrpl.xrpl4j.codec.binary.serdes;

/*-
 * ========================LICENSE_START=================================
 * xrpl4j :: binary-codec
 * %%
 * Copyright (C) 2020 - 2026 XRPL Foundation and its contributors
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
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.xrpl.xrpl4j.codec.binary.serdes.BinaryParser.MAX_ONE_BYTE_LENGTH;
import static org.xrpl.xrpl4j.codec.binary.serdes.BinaryParser.MAX_THREE_BYTE_FIRST_BYTE;
import static org.xrpl.xrpl4j.codec.binary.serdes.BinaryParser.MAX_THREE_BYTE_LENGTH;
import static org.xrpl.xrpl4j.codec.binary.serdes.BinaryParser.MAX_TWO_BYTE_FIRST_BYTE;
import static org.xrpl.xrpl4j.codec.binary.serdes.BinaryParser.MAX_TWO_BYTE_LENGTH;
import static org.xrpl.xrpl4j.codec.binary.serdes.BinaryParser.MIN_THREE_BYTE_FIRST_BYTE;
import static org.xrpl.xrpl4j.codec.binary.serdes.BinaryParser.MIN_THREE_BYTE_LENGTH;
import static org.xrpl.xrpl4j.codec.binary.serdes.BinaryParser.MIN_TWO_BYTE_FIRST_BYTE;
import static org.xrpl.xrpl4j.codec.binary.serdes.BinaryParser.MIN_TWO_BYTE_LENGTH;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.common.base.Strings;
import com.google.common.io.BaseEncoding;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.xrpl.xrpl4j.codec.addresses.UnsignedByteArray;
import org.xrpl.xrpl4j.codec.binary.XrplBinaryCodec;
import org.xrpl.xrpl4j.codec.binary.types.BlobType;
import org.xrpl.xrpl4j.codec.binary.types.STObjectType;
import org.xrpl.xrpl4j.model.jackson.ObjectMapperFactory;

import java.util.Random;
import java.util.stream.IntStream;

/**
 * Unit tests for {@link BinaryParser}, focused on variable-length (VL) prefix decoding.
 *
 * <p>Per the XRPL binary format, a VL prefix is 1, 2, or 3 bytes:
 * <ul>
 *   <li>lengths 0..192: one byte, {@code b1 = length}</li>
 *   <li>lengths 193..12480: two bytes, {@code length = 193 + (b1 - 193) * 256 + b2}</li>
 *   <li>lengths 12481..918744: three bytes, {@code length = 12481 + (b1 - 241) * 65536 + b2 * 256 + b3}</li>
 * </ul>
 *
 * @see <a href="https://xrpl.org/docs/references/protocol/binary-format#length-prefixing">Length Prefixing</a>
 */
class BinaryParserTest {

  /**
   * Decodes hand-built VL headers taken straight from the spec formulas, independently of
   * {@link BinarySerializer}, so an encoder/decoder pair that is consistently wrong cannot mask a defect.
   */
  @ParameterizedTest(name = "header {0} decodes to length {1}")
  @CsvSource({
    // one byte
    "00, 0",
    "01, 1",
    "C0, 192",
    // two bytes: 193 + (b1 - 193) * 256 + b2
    "C100, 193",
    "C101, 194",
    "C1FF, 448",
    "C200, 449",
    "EFFF, 12224",
    "F000, 12225",
    "F0FE, 12479",
    "F0FF, 12480",
    // three bytes: 12481 + (b1 - 241) * 65536 + b2 * 256 + b3
    "F10000, 12481",
    "F10001, 12482",
    "F1FFFF, 78016",
    "F20000, 78017",
    "FED417, 918744"
  })
  void readVariableLengthLengthFromSpecVectors(String headerHex, int expectedLength) {
    BinaryParser parser = new BinaryParser(headerHex);
    assertThat(parser.readVariableLengthLength()).isEqualTo(expectedLength);
    assertThat(parser.hasMore()).as("the whole header, and only the header, is consumed").isFalse();
  }

  @Test
  void readVariableLengthLengthRejectsReservedFirstByte() {
    assertThatThrownBy(() -> new BinaryParser("FF0000").readVariableLengthLength())
      .isInstanceOf(IllegalArgumentException.class)
      .hasMessageContaining("Invalid variable length indicator");
  }

  @Test
  void readFieldHeaderRejectsExtendedTypeCodeBelowSixteen() {
    assertThatThrownBy(() -> new BinaryParser("0105").readFieldHeader())
      .isInstanceOf(IllegalArgumentException.class)
      .hasMessage("Cannot read FieldOrdinal, type_code out of range");
  }

  @Test
  void readFieldHeaderRejectsExtendedFieldCodeBelowSixteen() {
    assertThatThrownBy(() -> new BinaryParser("1005").readFieldHeader())
      .isInstanceOf(IllegalArgumentException.class)
      .hasMessage("Cannot read FieldOrdinal, field_code out of range");
  }

  @Test
  void readFieldHeaderRejectsExtendedTypeCodeOfZero() {
    assertThatThrownBy(() -> new BinaryParser("0100").readFieldHeader())
      .isInstanceOf(IllegalArgumentException.class)
      .hasMessage("Cannot read FieldOrdinal, type_code out of range");
  }

  @Test
  void readFieldHeaderRejectsExtendedFieldCodeOfZero() {
    assertThatThrownBy(() -> new BinaryParser("1000").readFieldHeader())
      .isInstanceOf(IllegalArgumentException.class)
      .hasMessage("Cannot read FieldOrdinal, field_code out of range");
  }

  @Test
  void readFailsFastOnTruncatedInputAndNamesTheShortfall() {
    BinaryParser parser = new BinaryParser("C1FF" + Strings.repeat("00", 10));
    assertThat(parser.readVariableLengthLength()).isEqualTo(448);
    assertThatThrownBy(() -> parser.read(448))
      .isInstanceOf(IllegalArgumentException.class)
      .hasMessage("tried to read 448 byte(s) but only 10 remain");
  }

  @Test
  void failedReadLeavesCursorUnchanged() {
    BinaryParser parser = new BinaryParser("00");
    assertThatThrownBy(() -> parser.read(2))
      .isInstanceOf(IllegalArgumentException.class);
    assertThat(parser.hasMore()).isTrue();
    assertThat(parser.read(1).hexValue()).isEqualTo("00");
    assertThat(parser.hasMore()).isFalse();
  }

  @Test
  void readAtEndReportsZeroRemaining() {
    BinaryParser parser = new BinaryParser("00");
    parser.skip(1);
    assertThatThrownBy(() -> parser.read(1))
      .isInstanceOf(IllegalArgumentException.class)
      .hasMessage("tried to read 1 byte(s) but only 0 remain");
    assertThat(parser.read(0).hexValue()).isEmpty();
  }

  @Test
  void peekReturnsNextByteWithoutMovingCursor() {
    BinaryParser parser = new BinaryParser("AB");
    assertThat(parser.peek().hexValue()).isEqualTo("AB");
    assertThat(parser.peek().hexValue()).isEqualTo("AB");
    assertThat(parser.read(1).hexValue()).isEqualTo("AB");
  }

  @ParameterizedTest
  @ValueSource(strings = {"", "00"})
  void peekAtEndOfBufferThrowsIllegalArgumentException(String hex) {
    BinaryParser parser = new BinaryParser(hex);
    parser.skip(parser.size());
    assertThatThrownBy(parser::peek)
      .isInstanceOf(IllegalArgumentException.class)
      .hasMessage("tried to peek 1 byte(s) but only 0 remain");
  }

  @Test
  void skipToExactEndOfBufferIsAllowed() {
    BinaryParser parser = new BinaryParser("0011");
    parser.skip(0);
    parser.skip(2);
    assertThat(parser.hasMore()).isFalse();
    parser.skip(0);
  }

  @Test
  void skipPastEndThrowsAndLeavesCursorUnchanged() {
    BinaryParser parser = new BinaryParser("0011");
    parser.skip(1);
    assertThatThrownBy(() -> parser.skip(2))
      .isInstanceOf(IllegalArgumentException.class)
      .hasMessage("tried to skip 2 byte(s) but only 1 remain");
    assertThat(parser.read(1).hexValue()).isEqualTo("11");
  }

  @Test
  void skipNegativeThrowsAndLeavesCursorUnchanged() {
    BinaryParser parser = new BinaryParser("0011");
    parser.skip(1);
    assertThatThrownBy(() -> parser.skip(-1))
      .isInstanceOf(IllegalArgumentException.class)
      .hasMessage("bytesToSkip must not be negative, but was -1");
    assertThat(parser.read(1).hexValue()).isEqualTo("11");
  }

  /**
   * {@code AmountType} peeks the first byte to tell XRP, IOU and MPT amounts apart, and {@code PathType} peeks after
   * each hop to look for the path separator or the path-set end byte. Input that ends at either point must surface an
   * {@link IllegalArgumentException}, not a {@link StringIndexOutOfBoundsException}.
   */
  @ParameterizedTest
  @ValueSource(strings = {
    "61", // Amount field header with no value
    "011201" + "0000000000000000000000000000000000000000" // Paths with one account hop, then nothing
  })
  void decodeSurfacesTruncationAtPeekAsIllegalArgumentException(String hex) {
    assertThatThrownBy(() -> XrplBinaryCodec.getInstance().decode(hex))
      .isInstanceOf(RuntimeException.class)
      .hasRootCauseInstanceOf(IllegalArgumentException.class)
      .hasRootCauseMessage("tried to peek 1 byte(s) but only 0 remain");
  }

  /**
   * A 3-byte header can state lengths up to 929,984, but xrpld caps VL lengths at 918,744 and the encoder never writes
   * more, so the decoder must reject the rest.
   */
  @ParameterizedTest(name = "header {0} is rejected")
  @ValueSource(strings = {"FED418", "FED500", "FEFFFF"})
  void readVariableLengthLengthRejectsLengthsAboveMax(String headerHex) {
    assertThatThrownBy(() -> new BinaryParser(headerHex).readVariableLengthLength())
      .isInstanceOf(IllegalArgumentException.class)
      .hasMessageContaining("exceeds the maximum of " + MAX_THREE_BYTE_LENGTH);
  }

  /**
   * Decodes every possible three-byte VL header (first byte 241..254, then two bytes 0..255). Each one must either
   * decode to the spec formula, or be rejected because it states a length above
   * {@link BinaryParser#MAX_THREE_BYTE_LENGTH}.
   */
  @Test
  void readVariableLengthLengthForEveryThreeByteHeader() {
    int accepted = 0;
    for (int b1 = MIN_THREE_BYTE_FIRST_BYTE; b1 <= MAX_THREE_BYTE_FIRST_BYTE; b1++) {
      for (int b2 = 0; b2 <= 255; b2++) {
        for (int b3 = 0; b3 <= 255; b3++) {
          String headerHex = String.format("%02X%02X%02X", b1, b2, b3);
          int expectedLength = MIN_THREE_BYTE_LENGTH + (b1 - MIN_THREE_BYTE_FIRST_BYTE) * 65536 + b2 * 256 + b3;
          BinaryParser parser = new BinaryParser(headerHex);
          if (expectedLength <= MAX_THREE_BYTE_LENGTH) {
            int actualLength = parser.readVariableLengthLength();
            // Only build AssertJ assertions on a mismatch; doing it for all ~900k headers makes the test slow.
            if (actualLength != expectedLength || parser.hasMore()) {
              assertThat(actualLength).as("header %s", headerHex).isEqualTo(expectedLength);
              assertThat(parser.hasMore()).as("header %s fully consumed", headerHex).isFalse();
            }
            accepted++;
          } else {
            assertThatThrownBy(parser::readVariableLengthLength)
              .as("header %s", headerHex)
              .isInstanceOf(IllegalArgumentException.class);
          }
        }
      }
    }
    assertThat(accepted).as("lengths 12,481..918,744 accepted").isEqualTo(906_264);
  }

  /**
   * Decodes every possible two-byte VL header (first byte 193..240, second byte 0..255) against the spec formula.
   * This is the range that was mis-decoded before the fix for issue #805.
   */
  @Test
  void readVariableLengthLengthForEveryTwoByteHeader() {
    for (int b1 = MIN_TWO_BYTE_FIRST_BYTE; b1 <= MAX_TWO_BYTE_FIRST_BYTE; b1++) {
      for (int b2 = 0; b2 <= 255; b2++) {
        String headerHex = String.format("%02X%02X", b1, b2);
        int expectedLength = MIN_TWO_BYTE_LENGTH + (b1 - MIN_TWO_BYTE_FIRST_BYTE) * 256 + b2;
        BinaryParser parser = new BinaryParser(headerHex);
        assertThat(parser.readVariableLengthLength()).as("header %s", headerHex).isEqualTo(expectedLength);
        assertThat(parser.hasMore()).as("header %s fully consumed", headerHex).isFalse();
      }
    }
  }

  /**
   * Round-trips payloads through {@link BinarySerializer} and back: every one-byte length, a sample of every 2-byte
   * and 3-byte length, and all the boundaries. Each payload is followed by a sentinel byte so the test proves the
   * parser consumed exactly the advertised number of bytes, not merely that it returned the right length.
   */
  @Test
  void roundTripSampledLengths() {
    IntStream.rangeClosed(0, MAX_ONE_BYTE_LENGTH).forEach(this::assertRoundTrip);
    for (int i = MIN_TWO_BYTE_LENGTH; i <= MAX_TWO_BYTE_LENGTH; i += 61) {
      assertRoundTrip(i);
    }
    for (int i = MIN_THREE_BYTE_LENGTH; i <= 200_000; i += 7_919) {
      assertRoundTrip(i);
    }
  }

  @ParameterizedTest
  @ValueSource(ints = {
    MAX_ONE_BYTE_LENGTH, MIN_TWO_BYTE_LENGTH, MAX_TWO_BYTE_LENGTH,
    MIN_THREE_BYTE_LENGTH, MIN_THREE_BYTE_LENGTH + 1, 65535, 65536, 78016, 78017, MAX_THREE_BYTE_LENGTH
  })
  void roundTripBoundaryLengths(int length) {
    assertRoundTrip(length);
  }

  @Test
  void encodeVariableLengthRejectsLengthsAboveMaxThreeByteLength() {
    UnsignedByteArray sink = UnsignedByteArray.empty();
    BinarySerializer serializer = new BinarySerializer(sink);
    BlobType oversized = new BlobType(UnsignedByteArray.of(new byte[MAX_THREE_BYTE_LENGTH + 1]));
    assertThatThrownBy(() -> serializer.writeLengthEncoded(oversized))
      .isInstanceOf(IllegalArgumentException.class)
      .hasMessageContaining("Overflow error");
  }

  @ParameterizedTest
  @ValueSource(strings = {
    "73FF",     // SigningPubKey with a reserved VL first byte, top level
    "F9EA7DFF"  // Memos > Memo > MemoData with a reserved VL first byte
  })
  void decodeSurfacesReservedFirstByteAsRuntimeException(String hex) {
    assertThatThrownBy(() -> XrplBinaryCodec.getInstance().decode(hex))
      .isInstanceOf(RuntimeException.class)
      .hasRootCauseInstanceOf(IllegalArgumentException.class)
      .hasRootCauseMessage("Invalid variable length indicator");
  }

  @Test
  void decodeSurfacesOversizeThreeByteLengthAsRuntimeException() {
    // SigningPubKey whose 3-byte VL prefix (FED418) states 918,745 bytes, one above the maximum.
    assertThatThrownBy(() -> XrplBinaryCodec.getInstance().decode("73FED418"))
      .isInstanceOf(RuntimeException.class)
      .hasRootCauseInstanceOf(IllegalArgumentException.class)
      .rootCause().hasMessageContaining("exceeds the maximum of 918744");
  }

  /**
   * End-to-end: a transaction whose MemoData needs a two- or three-byte VL prefix must survive
   * {@link XrplBinaryCodec#encode(String)} followed by {@link XrplBinaryCodec#decode(String)}.
   */
  @ParameterizedTest
  @ValueSource(ints = {MAX_ONE_BYTE_LENGTH, MIN_TWO_BYTE_LENGTH, 1000, MAX_TWO_BYTE_LENGTH, MIN_THREE_BYTE_LENGTH})
  void transactionWithLongMemoRoundTripsThroughCodec(int memoLength) throws Exception {
    String memoHex = BaseEncoding.base16().encode(randomBytes(memoLength));
    String json = "{" +
      "\"TransactionType\":\"Payment\"," +
      "\"Account\":\"r45dBj4S3VvMMYXxr9vHX4Z4Ma6ifPMCkK\"," +
      "\"Destination\":\"rrrrrrrrrrrrrrrrrrrrBZbvji\"," +
      "\"Amount\":\"1000\"," +
      "\"Fee\":\"12\"," +
      "\"Sequence\":1," +
      "\"SigningPubKey\":\"ED5F5AC8B98974A3CA843326D9B88CEBD0560177B973EE0B149F782CFAA06DC66A\"," +
      "\"Memos\":[{\"Memo\":{\"MemoData\":\"" + memoHex + "\"}}]" +
      "}";

    XrplBinaryCodec codec = XrplBinaryCodec.getInstance();
    ObjectMapper objectMapper = ObjectMapperFactory.create();
    JsonNode decoded = objectMapper.readTree(codec.decode(codec.encode(json)));

    assertThat(decoded.at("/Memos/0/Memo/MemoData").asText()).isEqualTo(memoHex);
    assertThat(decoded.get("Account").asText()).isEqualTo("r45dBj4S3VvMMYXxr9vHX4Z4Ma6ifPMCkK");
    assertThat(decoded.get("Destination").asText()).isEqualTo("rrrrrrrrrrrrrrrrrrrrBZbvji");
    assertThat(decoded.get("Fee").asText()).isEqualTo("12");
  }

  private void assertRoundTrip(int length) {
    byte[] payload = randomBytes(length);
    UnsignedByteArray sink = UnsignedByteArray.empty();
    new BinarySerializer(sink).writeLengthEncoded(new BlobType(UnsignedByteArray.of(payload)));
    String expectedPayloadHex = UnsignedByteArray.of(payload).hexValue();
    String sentinelHex = "5A";

    BinaryParser parser = new BinaryParser(sink.hexValue() + sentinelHex);

    assertThat(parser.readVariableLengthLength()).as("decoded length for %d", length).isEqualTo(length);
    assertThat(parser.read(length).hexValue()).as("payload for %d", length).isEqualTo(expectedPayloadHex);
    assertThat(parser.readUInt8().intValue()).as("cursor must land on the sentinel for %d", length).isEqualTo(0x5A);
    assertThat(parser.hasMore()).as("nothing after the sentinel for %d", length).isFalse();
  }

  @Test
  void readRejectsCharactersThatUpperCaseToHex() {
    // U+FB00 (LATIN SMALL LIGATURE FF) upper-cases to "FF". Two of them fill one byte's worth of characters, and must
    // not be read as the two bytes 0xFFFF.
    final String ligature = "\uFB00"; // <-- LATIN SMALL LIGATURE FF
    BinaryParser parser = new BinaryParser(ligature + ligature + "00");
    assertThatThrownBy(() -> parser.read(1)).isInstanceOf(NumberFormatException.class);
  }

  @Test
  void readOfZeroBytesReturnsEmptyAndDoesNotMoveCursor() {
    BinaryParser parser = new BinaryParser("AB");
    assertThat(parser.read(0).length()).isZero();
    assertThat(parser.read(1).hexValue()).isEqualTo("AB");

    // Still empty, not an exception, with the cursor at the end of the buffer.
    assertThat(parser.read(0).length()).isZero();
  }

  @Test
  void readNegativeThrowsAndLeavesCursorUnchanged() {
    BinaryParser parser = new BinaryParser("0011");
    parser.skip(1);
    assertThatThrownBy(() -> parser.read(-1))
      .isInstanceOf(IllegalArgumentException.class)
      .hasMessage("bytesToRead must not be negative, but was -1");
    assertThat(parser.read(1).hexValue()).isEqualTo("11");

    // The same at the end of the buffer.
    assertThatThrownBy(() -> parser.read(-1)).isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void readNeverReturnsMoreBytesThanRequested() {
    BinaryParser parser = new BinaryParser("ffFF00");
    assertThat(parser.read(2).length()).isEqualTo(2);
    assertThat(parser.read(1).hexValue()).isEqualTo("00");
  }

  @Test
  void peekRejectsNonAsciiDigits() {
    // FULLWIDTH LATIN CAPITAL LETTER A is a hex digit per Character.digit, but is not ASCII hex.
    final String fullwidthA = "\uFF21"; // <-- FULLWIDTH LATIN CAPITAL LETTER A
    assertThatThrownBy(() -> new BinaryParser(fullwidthA + fullwidthA).peek())
      .isInstanceOf(NumberFormatException.class);
  }

  /**
   * xrpld puts the outermost object at depth 0, makes every field value one deeper than the object holding it and
   * every array element one deeper than its array, and rejects anything deeper than 10. Each {@code Memos}/{@code Memo}
   * level therefore costs two, so five levels put the innermost {@code Memo} at depth 10, which is the last one
   * allowed.
   */
  @Test
  void decodeAcceptsNestingAtTheMaximumDepth() {
    assertThat(XrplBinaryCodec.getInstance().decode(nestedMemos(5, "")))
      .isEqualTo("{\"Memos\":[{\"Memo\":{\"Memos\":[{\"Memo\":{\"Memos\":[{\"Memo\":{\"Memos\":[{\"Memo\":" +
        "{\"Memos\":[{\"Memo\":{}}]}}]}}]}}]}}]}");
  }

  /**
   * The 6,000-level payload is 24 KB. Before the limit existed it took minutes of CPU to decode, or overflowed the
   * stack.
   */
  @ParameterizedTest
  @ValueSource(ints = {6, 300, 6000})
  void decodeRejectsNestingBeyondTheMaximumDepth(int levels) {
    assertThatThrownBy(() -> XrplBinaryCodec.getInstance().decode(nestedMemos(levels, "")))
      .isInstanceOf(RuntimeException.class)
      .hasRootCauseInstanceOf(IllegalArgumentException.class)
      .hasRootCauseMessage("Maximum nesting depth of 10 exceeded at field Memos");
  }

  /**
   * Leaf fields count towards the depth as well, as they do in xrpld, so an object at the maximum depth must be empty.
   */
  @Test
  void decodeCountsLeafFieldsTowardsNestingDepth() {
    final String emptyMemoData = "7D00";

    assertThat(XrplBinaryCodec.getInstance().decode(nestedMemos(4, emptyMemoData)))
      .contains("{\"Memo\":{\"MemoData\":\"\"}}");

    assertThatThrownBy(() -> XrplBinaryCodec.getInstance().decode(nestedMemos(5, emptyMemoData)))
      .isInstanceOf(RuntimeException.class)
      .hasRootCauseInstanceOf(IllegalArgumentException.class)
      .hasRootCauseMessage("Maximum nesting depth of 10 exceeded at field MemoData");
  }

  @Test
  void nestingDepthIsNotConsumedBySiblings() {
    final String hex = "F9" + Strings.repeat("EAE1", 50) + "F1"; // one Memos array holding 50 empty Memo objects

    final JsonNode decoded = readTree(XrplBinaryCodec.getInstance().decode(hex));
    assertThat(decoded.get("Memos")).hasSize(50);
  }

  @Test
  void readFieldValueWorksAgainAfterRejectingDeepNesting() {
    final BinaryParser parser = new BinaryParser(nestedMemos(6, "") + "F9EAE1F1");

    assertThatThrownBy(() -> parser.readType(STObjectType.class))
      .hasRootCauseMessage("Maximum nesting depth of 10 exceeded at field Memos");

    // The failed read stopped after the sixth Memos header. Skip the sixth Memo header and the six pairs of closing
    // markers to reach the well-formed object that follows.
    parser.skip(1 + 6 * 2);
    assertThat(parser.readType(STObjectType.class).toJson().toString()).isEqualTo("{\"Memos\":[{\"Memo\":{}}]}");
  }

  /**
   * {@code toJson} parses the bytes an {@link STObjectType} holds, so it must apply the limit to bytes that never went
   * through {@code fromParser}.
   */
  @Test
  void toJsonRejectsDeepNestingInBytesThatWereNeverParsed() {
    final STObjectType unparsed = new STObjectType(UnsignedByteArray.fromHex(nestedMemos(300, "")));

    assertThatThrownBy(unparsed::toJson)
      .isInstanceOf(RuntimeException.class)
      .hasRootCauseMessage("Maximum nesting depth of 10 exceeded at field Memos");
  }

  /**
   * Build an object holding {@code levels} levels of a {@code Memos} array with one {@code Memo} object in it, each
   * inside the one before.
   *
   * @param levels       How many {@code Memos}/{@code Memo} levels to nest.
   * @param innermostHex The hex of the fields to put in the innermost {@code Memo}.
   *
   * @return The hex encoding of the object.
   */
  private static String nestedMemos(int levels, String innermostHex) {
    return Strings.repeat("F9EA", levels) + innermostHex + Strings.repeat("E1F1", levels);
  }

  private static JsonNode readTree(String json) {
    try {
      return ObjectMapperFactory.create().readTree(json);
    } catch (Exception e) {
      throw new IllegalStateException(e);
    }
  }

  private static byte[] randomBytes(int length) {
    byte[] bytes = new byte[length];
    new Random(length).nextBytes(bytes); // seeded by length so failures reproduce deterministically
    return bytes;
  }
}
