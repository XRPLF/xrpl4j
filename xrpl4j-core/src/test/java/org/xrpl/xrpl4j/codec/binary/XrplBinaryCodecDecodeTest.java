package org.xrpl.xrpl4j.codec.binary;


/*-
 * ========================LICENSE_START=================================
 * xrpl4j :: binary-codec
 * %%
 * Copyright (C) 2020 - 2022 XRPL Foundation and its contributors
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

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.common.base.Strings;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Unit tests for the structural checks that {@link XrplBinaryCodec#decode(String)} applies to a serialized object:
 * the top-level object must not contain an object end marker, no object may contain the same field twice, and the
 * bytes of a field's value are never re-read as fields. These mirror {@code xrpld}'s checks in {@code STObject.cpp}
 * and {@code STTx.cpp}.
 */
class XrplBinaryCodecDecodeTest {

  private static final ObjectMapper objectMapper = BinaryCodecObjectMapperFactory.getObjectMapper();
  private static final XrplBinaryCodec codec = XrplBinaryCodec.getInstance();

  private static final String ACCOUNT = "rHXUjUtk5eiPFYpg27izxHeZ1t4x835Ecn";
  private static final String DESTINATION = "r45dBj4S3VvMMYXxr9vHX4Z4Ma6ifPMCkK";
  private static final String OTHER_ACCOUNT = "rHb9CJAWyB4rj91VRWn96DkukG4bwdtyTh";
  // The 20-byte AccountID of OTHER_ACCOUNT.
  private static final String OTHER_ACCOUNT_ID_HEX = "B5F762798A53D543A014CAF8B297CFF8F2F937E8";

  // Complete serialized fields (field header, length prefix where applicable, and value).
  private static final String ACCOUNT_FIELD_HEX = "8114" + OTHER_ACCOUNT_ID_HEX;
  private static final String DESTINATION_FIELD_HEX = "8314" + OTHER_ACCOUNT_ID_HEX;
  private static final String DESTINATION_TAG_FIELD_HEX = "2E0000002A";
  private static final String AMOUNT_FIELD_HEX = "6140000000000F4240";

  private static final String OBJECT_END_MARKER_HEX = "E1";
  private static final String ARRAY_END_MARKER_HEX = "F1";
  // Memos (F9) holding one Memo (EA) with MemoData "AB" (7D01AB), then the object and array end markers.
  private static final String MEMOS_ARRAY_HEX = "F9EA7D01ABE1F1";

  private static String paymentJson(String extraFieldsJson) {
    return "{" +
      "\"TransactionType\":\"Payment\"," +
      "\"Account\":\"" + ACCOUNT + "\"," +
      "\"Destination\":\"" + DESTINATION + "\"," +
      "\"Amount\":\"1000\"," +
      "\"Fee\":\"12\"," +
      "\"Sequence\":6" +
      extraFieldsJson +
      "}";
  }

  /////////////////////////
  // Top-level object end marker
  /////////////////////////

  @Test
  void objectEndMarkerAtTopLevelIsRejected() throws JsonProcessingException {
    String hex = codec.encode(paymentJson("")) + OBJECT_END_MARKER_HEX;

    assertThatThrownBy(() -> codec.decode(hex))
      .isInstanceOf(IllegalArgumentException.class)
      .hasMessageContaining("object end marker");
  }

  @Test
  void bytesAfterTopLevelObjectEndMarkerAreRejected() throws JsonProcessingException {
    String hex = codec.encode(paymentJson("")) + OBJECT_END_MARKER_HEX + DESTINATION_TAG_FIELD_HEX;

    assertThatThrownBy(() -> codec.decode(hex))
      .isInstanceOf(IllegalArgumentException.class)
      .hasMessageContaining("object end marker");
  }

  @Test
  void objectEndMarkersOfNestedObjectsAreStillAccepted() throws JsonProcessingException {
    String json = paymentJson(",\"Memos\":[{\"Memo\":{\"MemoData\":\"AB\"}},{\"Memo\":{\"MemoData\":\"CD\"}}]");

    JsonNode decoded = objectMapper.readTree(codec.decode(codec.encode(json)));

    assertThat(decoded).isEqualTo(objectMapper.readTree(json));
  }

  /////////////////////////
  // Duplicate fields
  /////////////////////////

  @Test
  void duplicateTopLevelFieldIsRejected() throws JsonProcessingException {
    String hex = codec.encode(paymentJson("")) + ACCOUNT_FIELD_HEX;

    assertThatThrownBy(() -> codec.decode(hex))
      .isInstanceOf(IllegalArgumentException.class)
      .hasMessageContaining("Duplicate field detected: Account");
  }

  @Test
  void duplicateFieldInNestedObjectIsRejected() throws JsonProcessingException {
    String hex = codec.encode(paymentJson(",\"Memos\":[{\"Memo\":{\"MemoData\":\"AB\"}}]"));
    // MemoData (7D), a one-byte length, the data, then the Memo's object end marker.
    String memoDataThenEnd = "7D01AB" + OBJECT_END_MARKER_HEX;
    assertThat(hex).containsOnlyOnce(memoDataThenEnd);
    String hexWithDuplicate = hex.replace(memoDataThenEnd, "7D01AB" + "7D01CD" + OBJECT_END_MARKER_HEX);

    assertThatThrownBy(() -> codec.decode(hexWithDuplicate))
      .isInstanceOf(IllegalArgumentException.class)
      .hasMessage("Duplicate field detected: MemoData");
  }

  @Test
  void fieldOutOfCanonicalOrderIsAcceptedWhenItIsNotADuplicate() throws JsonProcessingException {
    // xrpld does not require canonical field order when it deserializes a transaction, so neither does decode.
    String hex = codec.encode(paymentJson("")) + DESTINATION_TAG_FIELD_HEX;

    JsonNode decoded = objectMapper.readTree(codec.decode(hex));

    assertThat(decoded.get("DestinationTag").asLong()).isEqualTo(42);
    assertThat(decoded.get("Account").asText()).isEqualTo(ACCOUNT);
  }

  /////////////////////////
  // Array and object markers in the wrong place
  /////////////////////////

  @Test
  void arrayEndMarkerInsideAnObjectIsRejected() throws JsonProcessingException {
    String hex = codec.encode(paymentJson("")) + ARRAY_END_MARKER_HEX;

    assertThatThrownBy(() -> codec.decode(hex))
      .isInstanceOf(IllegalArgumentException.class)
      .hasMessageContaining("array end marker");
  }

  @Test
  void objectEndMarkerInsideAnArrayIsRejected() throws JsonProcessingException {
    String hex = codec.encode(paymentJson(",\"Memos\":[{\"Memo\":{\"MemoData\":\"AB\"}}]"));
    assertThat(hex).containsOnlyOnce(MEMOS_ARRAY_HEX);
    // The Memos array now holds an object end marker where a Memo should start.
    String hexWithMarker = hex.replace(MEMOS_ARRAY_HEX, "F9" + OBJECT_END_MARKER_HEX + ARRAY_END_MARKER_HEX);

    assertThatThrownBy(() -> codec.decode(hexWithMarker))
      .isInstanceOf(IllegalArgumentException.class)
      .hasMessageContaining("object end marker");
  }

  @Test
  void nonObjectFieldInsideAnArrayIsRejected() throws JsonProcessingException {
    String hex = codec.encode(paymentJson(",\"Memos\":[{\"Memo\":{\"MemoData\":\"AB\"}}]"));
    assertThat(hex).containsOnlyOnce(MEMOS_ARRAY_HEX);
    // The Memos array now holds a UInt32 field where a Memo should be.
    String hexWithNonObject = hex.replace(MEMOS_ARRAY_HEX, "F9" + DESTINATION_TAG_FIELD_HEX + ARRAY_END_MARKER_HEX);

    assertThatThrownBy(() -> codec.decode(hexWithNonObject))
      .isInstanceOf(IllegalArgumentException.class)
      .hasMessage("Array contains a field that is not an object: DestinationTag");
  }

  @Test
  void arrayWithoutAnEndMarkerIsRejected() throws JsonProcessingException {
    String hex = codec.encode(paymentJson(",\"Memos\":[{\"Memo\":{\"MemoData\":\"AB\"}}]"));
    assertThat(hex).endsWith(MEMOS_ARRAY_HEX);
    // The blob ends after the Memo's end marker, before the end marker of the Memos array.
    String hexWithoutMarker = hex.substring(0, hex.length() - ARRAY_END_MARKER_HEX.length());

    assertThatThrownBy(() -> codec.decode(hexWithoutMarker))
      .isInstanceOf(IllegalArgumentException.class)
      .hasMessage("Missing end-of-array marker.");
  }

  @Test
  void nestedObjectWithoutAnEndMarkerIsRejected() throws JsonProcessingException {
    String hex = codec.encode(paymentJson(",\"Memos\":[{\"Memo\":{\"MemoData\":\"AB\"}}]"));
    assertThat(hex).endsWith(MEMOS_ARRAY_HEX);
    // The blob ends after the Memo's only field, before the Memo's end marker.
    String hexWithoutMarkers = hex.substring(
      0, hex.length() - OBJECT_END_MARKER_HEX.length() - ARRAY_END_MARKER_HEX.length()
    );

    assertThatThrownBy(() -> codec.decode(hexWithoutMarkers))
      .isInstanceOf(IllegalArgumentException.class)
      .hasMessage("Missing end-of-object marker.");
  }

  /////////////////////////
  // Errors in a field's value are not wrapped
  /////////////////////////

  @Test
  void invalidFieldValueSurfacesAsTheOriginalIllegalArgumentException() throws JsonProcessingException {
    String hex = codec.encode(paymentJson(",\"Paths\":[[{\"account\":\"" + OTHER_ACCOUNT + "\"}]]"));
    // Paths (0112), then one account hop (type byte 01).
    String accountHop = "0112" + "01" + OTHER_ACCOUNT_ID_HEX;
    assertThat(hex).containsOnlyOnce(accountHop);
    // The same hop with a type byte that has an unknown bit set.
    String hexWithBadHop = hex.replace(accountHop, "0112" + "81" + OTHER_ACCOUNT_ID_HEX);

    assertThatThrownBy(() -> codec.decode(hexWithBadHop))
      .isInstanceOf(IllegalArgumentException.class)
      .hasMessage("Bad path element type: 129");
  }

  /////////////////////////
  // Field values are not re-read as fields
  /////////////////////////

  /**
   * An MPT issuance id in a path step is 24 opaque bytes. Whatever those bytes are, including a path-set end byte
   * followed by a well-formed field and an object end marker, they must be decoded as the id and nothing else.
   */
  @ParameterizedTest
  @ValueSource(strings = {ACCOUNT_FIELD_HEX, DESTINATION_FIELD_HEX, DESTINATION_TAG_FIELD_HEX, AMOUNT_FIELD_HEX})
  void fieldShapedBytesInsideAnMptIssuanceIdAreNotDecodedAsFields(String fieldHex) throws JsonProcessingException {
    String mptIssuanceId = Strings.padEnd("00" + fieldHex + OBJECT_END_MARKER_HEX, 48, 'A');
    String json = paymentJson(",\"Paths\":[[{\"mpt_issuance_id\":\"" + mptIssuanceId + "\"}]]");
    String hex = codec.encode(json);

    JsonNode decoded = objectMapper.readTree(codec.decode(hex));

    assertThat(decoded.get("Account").asText()).isEqualTo(ACCOUNT);
    assertThat(decoded.get("Destination").asText()).isEqualTo(DESTINATION);
    assertThat(decoded.get("Amount").asText()).isEqualTo("1000");
    assertThat(decoded.has("DestinationTag")).isFalse();
    assertThat(decoded.get("Paths").get(0).get(0).get("mpt_issuance_id").asText())
      .isEqualToIgnoringCase(mptIssuanceId);
    assertThat(codec.encode(decoded.toString())).isEqualTo(hex);
  }

  /////////////////////////
  // Path sets round-trip through binary
  /////////////////////////

  @Test
  void pathsWithAccountCurrencyAndIssuerHopsRoundTripThroughBinary() throws JsonProcessingException {
    String paths = "[[" +
      "{\"issuer\":\"" + OTHER_ACCOUNT + "\"}," +
      "{\"currency\":\"USD\",\"issuer\":\"" + OTHER_ACCOUNT + "\"}," +
      "{\"account\":\"" + OTHER_ACCOUNT + "\"}" +
      "]]";
    String hex = codec.encode(paymentJson(",\"Paths\":" + paths));

    JsonNode decoded = objectMapper.readTree(codec.decode(hex));

    assertThat(decoded.get("Paths")).isEqualTo(objectMapper.readTree(paths));
    assertThat(codec.encode(decoded.toString())).isEqualTo(hex);
  }
}
