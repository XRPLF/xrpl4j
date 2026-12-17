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

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.google.common.collect.ImmutableMap;
import org.xrpl.xrpl4j.codec.addresses.UnsignedByteArray;
import org.xrpl.xrpl4j.codec.binary.BinaryCodecObjectMapperFactory;
import org.xrpl.xrpl4j.codec.binary.definitions.FieldInstance;
import org.xrpl.xrpl4j.codec.binary.serdes.BinaryParser;
import org.xrpl.xrpl4j.codec.binary.serdes.BinarySerializer;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Codec for XRPL STArray type.
 */
@SuppressWarnings("AbbreviationAsWordInName")
public class STArrayType extends SerializedType<STArrayType> {

  public static final String ARRAY_END_MARKER_HEX = "F1";

  public static final String ARRAY_END_MARKER_NAME = "ArrayEndMarker";

  public STArrayType() {
    this(UnsignedByteArray.empty());
  }

  public STArrayType(UnsignedByteArray list) {
    super(list);
  }

  /**
   * Reads an array. Reading stops at the array's end marker, which must be present. This mirrors {@code xrpld}, which
   * rejects an array that has no end marker.
   *
   * @param parser The {@link BinaryParser} to read from.
   *
   * @return An {@link STArrayType}.
   *
   * @throws IllegalArgumentException if the parser runs out of bytes before the array's end marker, or if the array
   *                                  contains an object end marker or a field that is not an object.
   */
  @Override
  public STArrayType fromParser(BinaryParser parser) {
    UnsignedByteArray byteArray = UnsignedByteArray.empty();
    BinarySerializer serializer = new BinarySerializer(byteArray);
    boolean reachedEndMarker = false;

    while (parser.hasMore()) {
      FieldInstance fieldInstance = parser.readField()
        .orElseThrow(() -> new IllegalArgumentException("Parser should have had more fields but did not."));
      if (fieldInstance.name().equals(ARRAY_END_MARKER_NAME)) {
        reachedEndMarker = true;
        break;
      }
      checkIsObject(fieldInstance);
      SerializedType<?> associatedValue = parser.readFieldValue(fieldInstance);
      serializer.writeFieldAndValue(fieldInstance, associatedValue);
      serializer.put(STObjectType.OBJECT_END_MARKER_HEX);
    }
    checkReachedEndMarker(reachedEndMarker);
    serializer.put(ARRAY_END_MARKER_HEX);
    return new STArrayType(byteArray);
  }

  @Override
  public STArrayType fromJson(JsonNode node) {
    if (!node.isArray()) {
      throw new IllegalArgumentException("node is not an array");
    }
    UnsignedByteArray byteList = UnsignedByteArray.empty();
    BinarySerializer serializer = new BinarySerializer(byteList);

    Iterator<JsonNode> nodeIterator = node.elements();
    while (nodeIterator.hasNext()) {
      JsonNode child = nodeIterator.next();
      serializer.put(new STObjectType().fromJson(child).value().hexValue());
    }
    serializer.put(ARRAY_END_MARKER_HEX);
    return new STArrayType(byteList);
  }

  @Override
  public JsonNode toJson() {
    BinaryParser parser = new BinaryParser(this.toString());
    List<JsonNode> values = new ArrayList<>();
    boolean reachedEndMarker = false;
    while (parser.hasMore()) {
      FieldInstance field = parser.readField().orElseThrow(() -> new IllegalArgumentException("bad field encountered"));
      if (field.name().equals(ARRAY_END_MARKER_NAME)) {
        reachedEndMarker = true;
        break;
      }
      checkIsObject(field);
      STObjectType objectType = new STObjectType().fromParser(parser);
      ObjectNode child = new ObjectNode(BinaryCodecObjectMapperFactory.getObjectMapper().getNodeFactory(),
        ImmutableMap.of(field.name(), objectType.toJson()));
      values.add(child);
    }
    checkReachedEndMarker(reachedEndMarker);
    return new ArrayNode(BinaryCodecObjectMapperFactory.getObjectMapper().getNodeFactory(), values);
  }

  /**
   * Rejects an array whose bytes ran out before its end marker. This mirrors {@code xrpld}, which rejects an array that
   * has no end marker.
   *
   * @param reachedEndMarker Whether the array's end marker was read.
   */
  private static void checkReachedEndMarker(boolean reachedEndMarker) {
    if (!reachedEndMarker) {
      throw new IllegalArgumentException("Missing end-of-array marker.");
    }
  }

  /**
   * Rejects an array element that is not an object. This mirrors {@code xrpld}, which rejects an array that contains an
   * object end marker or a field of any type other than object.
   *
   * @param field The {@link FieldInstance} that was just read from the array.
   */
  private static void checkIsObject(FieldInstance field) {
    if (field.name().equals(STObjectType.OBJECT_END_MARKER)) {
      throw new IllegalArgumentException("Encountered an object end marker inside an array.");
    }
    if (!field.type().equals(STObjectType.ST_OBJECT)) {
      throw new IllegalArgumentException("Array contains a field that is not an object: " + field.name());
    }
  }
}
