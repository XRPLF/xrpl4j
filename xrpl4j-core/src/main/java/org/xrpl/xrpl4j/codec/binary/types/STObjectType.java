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

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.databind.node.TextNode;
import com.google.common.collect.Lists;
import com.google.common.primitives.UnsignedLong;
import org.xrpl.xrpl4j.codec.addresses.AddressCodec;
import org.xrpl.xrpl4j.codec.addresses.UnsignedByteArray;
import org.xrpl.xrpl4j.codec.binary.BinaryCodecObjectMapperFactory;
import org.xrpl.xrpl4j.codec.binary.definitions.DefinitionsService;
import org.xrpl.xrpl4j.codec.binary.definitions.FieldInstance;
import org.xrpl.xrpl4j.codec.binary.serdes.BinaryParser;
import org.xrpl.xrpl4j.codec.binary.serdes.BinarySerializer;
import org.xrpl.xrpl4j.model.jackson.ObjectMapperFactory;
import org.xrpl.xrpl4j.model.transactions.Address;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Codec for XRPL STObject type.
 */
@SuppressWarnings("AbbreviationAsWordInName")
public class STObjectType extends SerializedType<STObjectType> {

  public static final String OBJECT_END_MARKER_HEX = "E1";
  static final String OBJECT_END_MARKER = "ObjectEndMarker";
  static final String ST_OBJECT = "STObject";
  private static final DefinitionsService definitionsService = DefinitionsService.getInstance();

  public STObjectType() {
    this(UnsignedByteArray.empty());
  }

  public STObjectType(UnsignedByteArray list) {
    super(list);
  }

  /**
   * Reads an object that is nested inside another object or array. Reading stops at this object's end marker, which
   * must be present. This mirrors {@code xrpld}, which rejects a nested object that has no end marker.
   *
   * @param parser The {@link BinaryParser} to read from.
   *
   * @return An {@link STObjectType}.
   *
   * @throws IllegalArgumentException if the parser runs out of bytes before the object's end marker, or if the
   *                                  object contains the same field more than once or contains an array end marker.
   */
  @Override
  public STObjectType fromParser(BinaryParser parser) {
    return readObject(parser, false);
  }

  /**
   * Reads an object that is not nested inside anything else, such as a transaction or a ledger entry. Such an object
   * has no end marker, so every byte of the parser must belong to it. This mirrors {@code xrpld}, which rejects a
   * transaction that contains an object end marker at the top level.
   *
   * @param parser The {@link BinaryParser} to read from.
   *
   * @return An {@link STObjectType}.
   *
   * @throws IllegalArgumentException if an object end marker is encountered at the top level, or if the object
   *                                  contains the same field more than once or contains an array end marker.
   */
  public STObjectType fromTopLevelParser(BinaryParser parser) {
    return readObject(parser, true);
  }

  /**
   * Reads a standalone object from hex-encoded binary data.
   *
   * @param hex Hex-encoded object data.
   * @return The parsed {@link STObjectType}.
   */
  @Override
  public STObjectType fromHex(String hex) {
    return fromTopLevelParser(new BinaryParser(hex));
  }

  /**
   * Reads a standalone object from hex-encoded binary data.
   *
   * @param hex Hex-encoded object data.
   * @param lengthHint A hint for the expected length of the object data.
   * @return The parsed {@link STObjectType}.
   */
  @Override
  public STObjectType fromHex(String hex, int lengthHint) {
    return fromTopLevelParser(new BinaryParser(hex));
  }

  private STObjectType readObject(BinaryParser parser, boolean topLevel) {
    UnsignedByteArray byteArray = UnsignedByteArray.empty();
    BinarySerializer serializer = new BinarySerializer(byteArray);
    Set<String> fieldNames = new HashSet<>();
    boolean reachedEndMarker = false;

    while (parser.hasMore()) {
      FieldInstance field = parser.readField().orElseThrow(() -> new IllegalArgumentException("bad field encountered"));
      if (field.name().equals(OBJECT_END_MARKER)) {
        if (topLevel) {
          throw new IllegalArgumentException("Encountered an object end marker at the top level of an object.");
        }
        reachedEndMarker = true;
        break;
      }
      checkNotArrayEndMarker(field);
      checkNotDuplicate(fieldNames, field);

      SerializedType<?> associatedValue = parser.readFieldValue(field);
      serializer.writeFieldAndValue(field, associatedValue);
      if (field.type().equals(ST_OBJECT)) {
        serializer.put(OBJECT_END_MARKER_HEX);
      }
    }
    // Like xrpld, a nested object must end with an end marker. Only a top-level object has none.
    if (!topLevel && !reachedEndMarker) {
      throw new IllegalArgumentException("Missing end-of-object marker.");
    }
    return new STObjectType(byteArray);
  }

  /**
   * Rejects an array end marker, which is only valid as the terminator of an array. This mirrors {@code xrpld}, which
   * rejects an object that contains one.
   *
   * @param field The {@link FieldInstance} that was just read.
   */
  private static void checkNotArrayEndMarker(FieldInstance field) {
    if (field.name().equals(STArrayType.ARRAY_END_MARKER_NAME)) {
      throw new IllegalArgumentException("Encountered an array end marker inside an object.");
    }
  }

  /**
   * Records {@code field} as seen, and rejects it if this object has already had a field with the same name. This
   * mirrors {@code xrpld}, which treats the absence of duplicate fields in a deserialized object as an invariant.
   *
   * @param fieldNames The names of the fields read from this object so far.
   * @param field      The {@link FieldInstance} that was just read.
   */
  private static void checkNotDuplicate(Set<String> fieldNames, FieldInstance field) {
    if (!fieldNames.add(field.name())) {
      throw new IllegalArgumentException("Duplicate field detected: " + field.name());
    }
  }

  @Override
  public STObjectType fromJson(JsonNode node) {
    UnsignedByteArray byteList = UnsignedByteArray.empty();
    BinarySerializer serializer = new BinarySerializer(byteList);
    boolean isUNLModify;
    try {
      isUNLModify = "UNLModify".equals(node.get("TransactionType").asText());
    } catch (Exception e) {
      isUNLModify = false;
    }

    List<FieldWithValue<JsonNode>> fields = new ArrayList<>();
    for (String fieldName : Lists.newArrayList(node.fieldNames())) {

      /**
       * The Account field must not be a part of the UNLModify pseudotransaction encoding, due to a bug in rippled.
       */
      if (isUNLModify && fieldName.equals("Account")) {
        continue;
      }

      JsonNode fieldNode;
      // rippled expects signers canonically based on address
      if (fieldName.equals("Signers")) {
        final AddressCodec addressCodec = AddressCodec.getInstance();
        ArrayNode arrayNode = (ArrayNode) node.get(fieldName);
        List<JsonNode> jsonNodeList = new ArrayList<>();
        for (JsonNode x : arrayNode) {
          jsonNodeList.add(x);
        }
        List<JsonNode> jsonNodesSorted = jsonNodeList.stream().sorted(
          Comparator.comparing(
            signature -> new BigInteger(addressCodec.decodeAccountId(
              Address.of(signature.get("Signer").get("Account").asText())
            ).hexValue(), 16)
          )
        ).collect(Collectors.toList());

        final ObjectMapper objectMapper = ObjectMapperFactory.create();
        fieldNode = objectMapper.createObjectNode().arrayNode().addAll(jsonNodesSorted);
      } else {
        fieldNode = node.get(fieldName);
      }

      definitionsService.getFieldInstance(fieldName)
        .filter(FieldInstance::isSerialized)
        .ifPresent(fieldInstance -> fields.add(FieldWithValue.<JsonNode>builder()
          .field(fieldInstance)
          .value(mapSpecializedValues(fieldName, fieldNode))
          .build()));
    }
    fields.stream()
      .sorted()
      .forEach(value -> {
        try {
          serializer.writeFieldAndValue(value.field(), value.value());
        } catch (JsonProcessingException e) {
          throw new IllegalArgumentException("invalid json", e);
        }
        if (value.field().type().equals(ST_OBJECT)) {
          serializer.put(OBJECT_END_MARKER_HEX);
        }
      });

    return new STObjectType(byteList);
  }

  /**
   * Maps (if necessary) a JSON node for the given fieldName to it's canonical value. Some fields (e.g. TransactionType)
   * can be specified in JSON as an ordinal value or an enum (e.g. OfferCreate). Enum values need to be converted to the
   * ordinal value for binary serialization.
   *
   * @param fieldName name of the JSON field.
   * @param fieldNode JSON value for the field.
   *
   * @return either the original fieldNode or a remapped node if it's one of these special cases.
   *
   * @throws IllegalArgumentException if {@code fieldName} is a specialized field and {@code fieldNode} is neither a
   *                                  name present in the local codec definitions nor an integer code. Without this
   *                                  check the value would reach {@link UInt32Type#fromJson(JsonNode)} (or the
   *                                  {@code UInt16} equivalent) and fail with a bare {@link NumberFormatException}
   *                                  that does not say which field was at fault.
   */
  private JsonNode mapSpecializedValues(String fieldName, JsonNode fieldNode) {
    final String text = fieldNode.asText();
    final Optional<Integer> specialized = definitionsService.mapFieldSpecialization(fieldName, text);
    if (specialized.isPresent()) {
      return new TextNode("" + specialized.get());
    }
    if (definitionsService.isSpecializedField(fieldName) && !isUnsignedInteger(text)) {
      throw new IllegalArgumentException(String.format(
        "%s \"%s\" is not a %s name known to this version of xrpl4j's codec definitions, so it cannot be encoded. " +
          "Upgrade xrpl4j to a version that knows this value.",
        fieldName, text, fieldName
      ));
    }
    return fieldNode;
  }

  /**
   * Determine whether {@code value} parses as an unsigned integer using the same parser the {@code UIntType} codecs
   * use, so that this check and the codec can never disagree.
   *
   * @param value A {@link String}.
   *
   * @return {@code true} if the codec would accept {@code value} as an integer code.
   */
  private static boolean isUnsignedInteger(final String value) {
    try {
      UnsignedLong.valueOf(value);
      return true;
    } catch (NumberFormatException e) {
      return false;
    }
  }

  /**
   * Return this object as JSON.
   *
   * @return A {@link JsonNode}.
   *
   * @throws IllegalArgumentException if this object contains the same field more than once, or contains an object end
   *                                  marker or an array end marker.
   */
  public JsonNode toJson() {
    BinaryParser parser = new BinaryParser(this.toString());
    Map<String, JsonNode> objectMap = new LinkedHashMap<>();
    Set<String> fieldNames = new HashSet<>();
    while (parser.hasMore()) {
      FieldInstance field = parser.readField().orElseThrow(() -> new IllegalArgumentException("bad field encountered"));
      if (field.name().equals(OBJECT_END_MARKER)) {
        // This object's bytes never include its own end marker, and the end marker of a nested object is consumed
        // when that nested object is read. Stopping here would silently drop the bytes that follow.
        throw new IllegalArgumentException("Encountered an object end marker inside an object.");
      }
      checkNotArrayEndMarker(field);
      checkNotDuplicate(fieldNames, field);
      JsonNode value = parser.readFieldValue(field).toJson(field);
      JsonNode mapped = definitionsService.mapFieldRawValueToSpecialization(field.name(), value.asText())
        .map(TextNode::new)
        .map(JsonNode.class::cast)
        .orElse(value);
      objectMap.put(field.name(), mapped);
    }
    return new ObjectNode(BinaryCodecObjectMapperFactory.getObjectMapper().getNodeFactory(), objectMap);
  }

}
