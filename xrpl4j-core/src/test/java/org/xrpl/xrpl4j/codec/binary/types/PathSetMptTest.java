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

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.google.common.base.Strings;
import org.junit.jupiter.api.Test;
import org.xrpl.xrpl4j.codec.addresses.UnsignedByteArray;
import org.xrpl.xrpl4j.codec.binary.BinaryCodecObjectMapperFactory;
import org.xrpl.xrpl4j.codec.binary.XrplBinaryCodec;
import org.xrpl.xrpl4j.codec.binary.serdes.BinaryParser;
import org.xrpl.xrpl4j.model.jackson.ObjectMapperFactory;
import org.xrpl.xrpl4j.model.transactions.PathStep;

/**
 * Unit tests for {@code TypeMpt} (0x40) support in {@link HopType}/{@link PathType}/{@link PathSetType}.
 *
 * <p>An MPT hop consumes a 24-byte issuance id; a type byte with an unknown bit set, or with both the currency
 * and MPT bits set, is rejected outright rather than silently mis-parsed, mirroring {@code xrpld}'s own
 * validation in {@code STPathSet.cpp}.</p>
 */
class PathSetMptTest {

  private static final ObjectMapper objectMapper = BinaryCodecObjectMapperFactory.getObjectMapper();
  private static final String MPT_ISSUANCE_ID = "00000001B5F762798A53D543A014CAF8B297CFF8F2F937E8";

  @Test
  void singleMptHopRoundTrips() throws JsonProcessingException {
    ArrayNode path = objectMapper.createArrayNode();
    ObjectNode hop = objectMapper.createObjectNode();
    hop.put("mpt_issuance_id", MPT_ISSUANCE_ID);
    path.add(hop);

    ArrayNode pathSet = objectMapper.createArrayNode();
    pathSet.add(path);

    PathSetType serialized = new PathSetType().fromJson(pathSet);

    String expectedHex = "40" + MPT_ISSUANCE_ID + "00";
    assertThat(serialized.toHex().toUpperCase()).isEqualTo(expectedHex.toUpperCase());
    assertThat(serialized.toJson()).isEqualTo(pathSet);

    PathSetType deserialized = new PathSetType().fromParser(new BinaryParser(expectedHex));
    assertThat(deserialized.toJson()).isEqualTo(pathSet);
  }

  @Test
  void twoMptHopsRoundTrip() throws JsonProcessingException {
    String mptId2 = "000004C463C52827307480341125DA0577DEFC38405B0E3E";

    ArrayNode path1 = objectMapper.createArrayNode();
    ObjectNode hop1 = objectMapper.createObjectNode();
    hop1.put("mpt_issuance_id", MPT_ISSUANCE_ID);
    path1.add(hop1);

    ArrayNode path2 = objectMapper.createArrayNode();
    ObjectNode hop2 = objectMapper.createObjectNode();
    hop2.put("mpt_issuance_id", mptId2);
    path2.add(hop2);

    ArrayNode pathSet = objectMapper.createArrayNode();
    pathSet.add(path1);
    pathSet.add(path2);

    PathSetType serialized = new PathSetType().fromJson(pathSet);

    String expectedHex = "40" + MPT_ISSUANCE_ID + "FF" + "40" + mptId2 + "00";
    assertThat(serialized.toHex().toUpperCase()).isEqualTo(expectedHex.toUpperCase());
    assertThat(serialized.toJson()).isEqualTo(pathSet);
  }

  @Test
  void mptHopCanBeFollowedByAnIssuerHop() throws JsonProcessingException {
    ArrayNode path = objectMapper.createArrayNode();

    ObjectNode mptHop = objectMapper.createObjectNode();
    mptHop.put("mpt_issuance_id", MPT_ISSUANCE_ID);
    path.add(mptHop);

    ObjectNode issuerHop = objectMapper.createObjectNode();
    issuerHop.put("issuer", "rHb9CJAWyB4rj91VRWn96DkukG4bwdtyTh");
    path.add(issuerHop);

    ArrayNode pathSet = objectMapper.createArrayNode();
    pathSet.add(path);

    PathSetType serialized = new PathSetType().fromJson(pathSet);
    assertThat(serialized.toJson()).isEqualTo(pathSet);
  }

  @Test
  void mptAndIssuerInTheSameHopRoundTrips() throws JsonProcessingException {
    ObjectNode hop = objectMapper.createObjectNode();
    hop.put("mpt_issuance_id", MPT_ISSUANCE_ID);
    hop.put("issuer", "rHb9CJAWyB4rj91VRWn96DkukG4bwdtyTh");

    HopType hopType = new HopType().fromJson(hop);
    int typeByte = hopType.value().get(0).asInt();
    assertThat(typeByte & HopType.TYPE_MPT).isEqualTo((int) HopType.TYPE_MPT);
    assertThat(typeByte & HopType.TYPE_ISSUER).isEqualTo((int) HopType.TYPE_ISSUER);
    assertThat(hopType.toJson()).isEqualTo(hop);
  }

  @Test
  void currencyAndMptInTheSameHopIsRejectedOnEncode() {
    ObjectNode hop = objectMapper.createObjectNode();
    hop.put("currency", "USD");
    hop.put("mpt_issuance_id", MPT_ISSUANCE_ID);

    assertThatThrownBy(() -> new HopType().fromJson(hop))
      .isInstanceOf(IllegalArgumentException.class)
      .hasMessageContaining("MPT and Currency");
  }

  @Test
  void currencyAndMptInTheSameHopIsRejectedOnDecode() {
    // type byte 0x50 == TYPE_CURRENCY (0x10) | TYPE_MPT (0x40), which xrpld's STPathSet.cpp explicitly rejects
    // rather than silently reading only one of the two asset fields.
    String hex = "50" + "0000000000000000000000000000000000000000" + MPT_ISSUANCE_ID + "00";

    assertThatThrownBy(() -> new PathSetType().fromParser(new BinaryParser(hex)))
      .isInstanceOf(IllegalArgumentException.class)
      .hasMessageContaining("MPT and Currency");
  }

  @Test
  void unrecognizedTypeBitIsRejectedRatherThanSkipped() {
    // type byte 0x80 has no known bit set. An unrecognized type bit must be rejected rather than silently
    // treated as contributing zero bytes to the hop, which would desynchronize every subsequent read.
    String hex = "80" + "00";

    assertThatThrownBy(() -> new PathSetType().fromParser(new BinaryParser(hex)))
      .isInstanceOf(IllegalArgumentException.class)
      .hasMessageContaining("Bad path element type");
  }

  @Test
  void mptHopDoesNotDesynchronizeBytesThatFollowThePathSet() {
    // An MPT hop must consume its full 24-byte issuance id so the parser is left positioned exactly at the
    // start of whatever comes after the PathSet on the wire, byte for byte.
    String trailingFieldMarker = "DEADBEEF";
    String hex = "40" + MPT_ISSUANCE_ID + "00" + trailingFieldMarker;

    BinaryParser parser = new BinaryParser(hex);
    new PathSetType().fromParser(parser);

    assertThat(parser.read(trailingFieldMarker.length() / 2).hexValue().toUpperCase())
      .isEqualTo(trailingFieldMarker);
    assertThat(parser.hasMore()).isFalse();
  }

  @Test
  void hopTypeValueStartsWithTheTypeByte() throws JsonProcessingException {
    ObjectNode hop = objectMapper.createObjectNode();
    hop.put("mpt_issuance_id", MPT_ISSUANCE_ID);
    UnsignedByteArray value = new HopType().fromJson(hop).value();
    assertThat(value.get(0).asInt()).isEqualTo(HopType.TYPE_MPT & 0xFF);
    // type byte (1) + 24-byte MPT issuance id
    assertThat(value.length()).isEqualTo(1 + UInt192Type.WIDTH_BYTES);
  }

  @Test
  void emptyHopIsRejectedOnEncode() {
    assertThatThrownBy(() -> new HopType().fromJson(objectMapper.createObjectNode()))
      .isInstanceOf(IllegalArgumentException.class)
      .hasMessageContaining("empty hop");
  }

  @Test
  void mptIssuanceIdWithZeroIssuerIsRejectedOnEncode() {
    ObjectNode hop = objectMapper.createObjectNode();
    hop.put("mpt_issuance_id", "00000001" + Strings.repeat("0", 40));

    assertThatThrownBy(() -> new HopType().fromJson(hop))
      .isInstanceOf(IllegalArgumentException.class)
      .hasMessageContaining("zero issuer");
  }

  @Test
  void mptIssuanceIdWithMismatchedIssuerIsRejectedOnEncode() {
    ObjectNode hop = objectMapper.createObjectNode();
    hop.put("mpt_issuance_id", "000004C463C52827307480341125DA0577DEFC38405B0E3E");
    hop.put("issuer", "rHb9CJAWyB4rj91VRWn96DkukG4bwdtyTh"); // issuer embedded in a *different* issuance id

    assertThatThrownBy(() -> new HopType().fromJson(hop))
      .isInstanceOf(IllegalArgumentException.class)
      .hasMessageContaining("does not match");
  }

  @Test
  void emptyPathAtStartIsRejected() {
    assertThatThrownBy(() -> new PathSetType().fromParser(new BinaryParser("00")))
      .isInstanceOf(IllegalArgumentException.class)
      .hasMessageContaining("empty path");
  }

  @Test
  void pathSeparatorFollowedByPathsetEndIsRejected() {
    assertThatThrownBy(() -> new PathSetType().fromParser(new BinaryParser("FF00")))
      .isInstanceOf(IllegalArgumentException.class)
      .hasMessageContaining("empty path");
  }

  @Test
  void nonEmptyPathFollowedByEmptyPathIsRejected() {
    String hex = "40" + MPT_ISSUANCE_ID + "FF" + "00";

    assertThatThrownBy(() -> new PathSetType().fromParser(new BinaryParser(hex)))
      .isInstanceOf(IllegalArgumentException.class)
      .hasMessageContaining("empty path");
  }

  @Test
  void accountAndMptHopDecodesAndRoundTripsThroughPathStep() throws JsonProcessingException {
    // type byte 0x41 == TYPE_ACCOUNT (0x01) | TYPE_MPT (0x40): an account hop followed by a step that changes
    // assets into an MPT, which xrpld's STPathSet.cpp allows (it only excludes currency + MPT).
    String accountIdHex = "0000000000000000000000000000000000000001";
    String hex = "41" + accountIdHex + MPT_ISSUANCE_ID + "00";

    PathSetType decoded = new PathSetType().fromParser(new BinaryParser(hex));
    JsonNode hopJson = decoded.toJson().get(0).get(0);

    PathStep pathStep = ObjectMapperFactory.create().treeToValue(hopJson, PathStep.class);
    assertThat(pathStep.account()).isPresent();
    assertThat(pathStep.mptIssuanceId()).isPresent();
    assertThat(pathStep.mptIssuanceId().get().value()).isEqualToIgnoringCase(MPT_ISSUANCE_ID);
  }

  @Test
  void mptAndIssuerFromBinaryRoundTrips() throws JsonProcessingException {
    // type byte 0x60 == TYPE_MPT (0x40) | TYPE_ISSUER (0x20), decoded first (mptAndIssuerInTheSameHopRoundTrips
    // above only covers the JSON -> binary -> JSON direction).
    String issuerHex = "B5F762798A53D543A014CAF8B297CFF8F2F937E8";
    String hex = "60" + MPT_ISSUANCE_ID + issuerHex + "00";

    PathSetType decoded = new PathSetType().fromParser(new BinaryParser(hex));
    PathSetType reencoded = new PathSetType().fromJson(decoded.toJson());

    assertThat(reencoded.toHex().toUpperCase()).isEqualTo(hex.toUpperCase());
  }

  @Test
  void truncatedMptIdThrows() {
    // Only 10 of the required 24 bytes remain after the type byte.
    String hex = "40" + Strings.repeat("AA", 10);

    assertThatThrownBy(() -> new PathSetType().fromParser(new BinaryParser(hex)))
      .isInstanceOf(IllegalArgumentException.class)
      .hasMessage("tried to read 24 byte(s) but only 10 remain");
  }

  @Test
  void mptHopInsideFullPaymentTransactionDecodes() throws JsonProcessingException {
    String paymentJson = "{" +
      "\"TransactionType\":\"Payment\"," +
      "\"Account\":\"rHXUjUtk5eiPFYpg27izxHeZ1t4x835Ecn\"," +
      "\"Destination\":\"r45dBj4S3VvMMYXxr9vHX4Z4Ma6ifPMCkK\"," +
      "\"Amount\":{\"currency\":\"CNY\",\"value\":\"5000\",\"issuer\":\"r45dBj4S3VvMMYXxr9vHX4Z4Ma6ifPMCkK\"}," +
      "\"Fee\":\"12\"," +
      "\"Sequence\":6," +
      "\"Paths\":[[{\"mpt_issuance_id\":\"" + MPT_ISSUANCE_ID + "\"}]]" +
      "}";

    XrplBinaryCodec binaryCodec = new XrplBinaryCodec();
    String hex = binaryCodec.encode(paymentJson);
    String decodedJson = binaryCodec.decode(hex);

    JsonNode decoded = objectMapper.readTree(decodedJson);
    assertThat(decoded.get("Paths").get(0).get(0).get("mpt_issuance_id").asText())
      .isEqualToIgnoringCase(MPT_ISSUANCE_ID);
  }
}
