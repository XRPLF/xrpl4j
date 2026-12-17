package org.xrpl.xrpl4j.codec.binary.types;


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

import org.junit.jupiter.api.Test;
import org.xrpl.xrpl4j.codec.addresses.UnsignedByteArray;
import org.xrpl.xrpl4j.codec.binary.serdes.BinaryParser;

/**
 * Unit tests for {@link STObjectType}.
 */
@SuppressWarnings("AbbreviationAsWordInName")
class STObjectTypeTest {

  // Sequence (UInt32, nth 4) with values 6 and 7.
  private static final String SEQUENCE_6_HEX = "2400000006";
  private static final String SEQUENCE_7_HEX = "2400000007";
  // Fee (Amount, nth 8) of 12 drops.
  private static final String FEE_HEX = "68400000000000000C";

  @Test
  void fromParserRejectsDuplicateField() {
    BinaryParser parser = new BinaryParser(SEQUENCE_6_HEX + FEE_HEX + SEQUENCE_7_HEX);

    assertThatThrownBy(() -> new STObjectType().fromParser(parser))
      .isInstanceOf(IllegalArgumentException.class)
      .hasMessageContaining("Duplicate field detected: Sequence");
  }

  @Test
  void toJsonRejectsDuplicateField() {
    STObjectType object = new STObjectType(UnsignedByteArray.fromHex(SEQUENCE_6_HEX + FEE_HEX + SEQUENCE_7_HEX));

    assertThatThrownBy(object::toJson)
      .isInstanceOf(IllegalArgumentException.class)
      .hasMessageContaining("Duplicate field detected: Sequence");
  }

  @Test
  void fromParserStopsAtObjectEndMarkerAndLeavesTheRestUnread() {
    BinaryParser parser = new BinaryParser(SEQUENCE_6_HEX + STObjectType.OBJECT_END_MARKER_HEX + FEE_HEX);

    STObjectType object = new STObjectType().fromParser(parser);

    assertThat(object.toHex()).isEqualTo(SEQUENCE_6_HEX);
    assertThat(parser.read(FEE_HEX.length() / 2).hexValue()).isEqualTo(FEE_HEX);
    assertThat(parser.hasMore()).isFalse();
  }

  @Test
  void fromTopLevelParserRejectsObjectEndMarker() {
    BinaryParser parser = new BinaryParser(SEQUENCE_6_HEX + STObjectType.OBJECT_END_MARKER_HEX);

    assertThatThrownBy(() -> new STObjectType().fromTopLevelParser(parser))
      .isInstanceOf(IllegalArgumentException.class)
      .hasMessageContaining("object end marker");
  }

  @Test
  void fromTopLevelParserReadsEveryByte() {
    BinaryParser parser = new BinaryParser(SEQUENCE_6_HEX + FEE_HEX);

    STObjectType object = new STObjectType().fromTopLevelParser(parser);

    assertThat(object.toHex()).isEqualTo(SEQUENCE_6_HEX + FEE_HEX);
    assertThat(parser.hasMore()).isFalse();
  }

  @Test
  void fromParserRejectsArrayEndMarker() {
    BinaryParser parser = new BinaryParser(SEQUENCE_6_HEX + STArrayType.ARRAY_END_MARKER_HEX);

    assertThatThrownBy(() -> new STObjectType().fromParser(parser))
      .isInstanceOf(IllegalArgumentException.class)
      .hasMessageContaining("array end marker");
  }

  @Test
  void toJsonRejectsArrayEndMarker() {
    STObjectType object = new STObjectType(
      UnsignedByteArray.fromHex(SEQUENCE_6_HEX + STArrayType.ARRAY_END_MARKER_HEX)
    );

    assertThatThrownBy(object::toJson)
      .isInstanceOf(IllegalArgumentException.class)
      .hasMessageContaining("array end marker");
  }

  @Test
  void toJsonRejectsObjectEndMarker() {
    STObjectType object = new STObjectType(
      UnsignedByteArray.fromHex(SEQUENCE_6_HEX + STObjectType.OBJECT_END_MARKER_HEX + FEE_HEX)
    );

    assertThatThrownBy(object::toJson)
      .isInstanceOf(IllegalArgumentException.class)
      .hasMessageContaining("object end marker");
  }

  @Test
  void fromParserRejectsMissingObjectEndMarker() {
    BinaryParser parser = new BinaryParser(SEQUENCE_6_HEX + FEE_HEX);

    assertThatThrownBy(() -> new STObjectType().fromParser(parser))
      .isInstanceOf(IllegalArgumentException.class)
      .hasMessage("Missing end-of-object marker.");
  }

  @Test
  void fromParserRejectsEmptyInputAsMissingObjectEndMarker() {
    BinaryParser parser = new BinaryParser("");

    assertThatThrownBy(() -> new STObjectType().fromParser(parser))
      .isInstanceOf(IllegalArgumentException.class)
      .hasMessage("Missing end-of-object marker.");
  }
}
