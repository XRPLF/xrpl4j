package org.xrpl.xrpl4j.codec.binary.serdes;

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

import com.google.common.primitives.UnsignedLong;
import org.xrpl.xrpl4j.codec.addresses.ByteUtils;
import org.xrpl.xrpl4j.codec.addresses.UnsignedByte;
import org.xrpl.xrpl4j.codec.addresses.UnsignedByteArray;
import org.xrpl.xrpl4j.codec.binary.FieldHeader;
import org.xrpl.xrpl4j.codec.binary.definitions.DefinitionsService;
import org.xrpl.xrpl4j.codec.binary.definitions.FieldInstance;
import org.xrpl.xrpl4j.codec.binary.types.FieldWithValue;
import org.xrpl.xrpl4j.codec.binary.types.SerializedType;

import java.util.Objects;
import java.util.Optional;

/**
 * Parser for XRPL binary hex values.
 */
public class BinaryParser {

  // Variable-length (VL) prefix boundaries, per the XRPL binary format and xrpld's Serializer:
  //        0 ...     192   1-byte prefix, first byte   0..192
  //      193 ...  12,480   2-byte prefix, first byte 193..240
  //   12,481 ... 918,744   3-byte prefix, first byte 241..254
  // First byte 255 is reserved and starts no prefix.

  /**
   * The largest length that fits in a 1-byte VL prefix.
   */
  public static final int MAX_ONE_BYTE_LENGTH = 192;
  /**
   * The smallest length that needs a 2-byte VL prefix.
   */
  public static final int MIN_TWO_BYTE_LENGTH = 193;
  /**
   * The smallest first byte of a 2-byte VL prefix.
   */
  static final int MIN_TWO_BYTE_FIRST_BYTE = 193;
  /**
   * The largest length that fits in a 2-byte VL prefix.
   */
  public static final int MAX_TWO_BYTE_LENGTH = 12480;
  /**
   * The largest first byte of a 2-byte VL prefix.
   */
  public static final int MAX_TWO_BYTE_FIRST_BYTE = 240;
  /**
   * The smallest length that needs a 3-byte VL prefix.
   */
  public static final int MIN_THREE_BYTE_LENGTH = 12481;
  /**
   * The smallest first byte of a 3-byte VL prefix.
   */
  static final int MIN_THREE_BYTE_FIRST_BYTE = 241;
  /**
   * The largest first byte of a 3-byte VL prefix.
   */
  static final int MAX_THREE_BYTE_FIRST_BYTE = 254;
  /**
   * The largest length a VL prefix may carry. A 3-byte prefix can state lengths up to 929,984, but the encoder never
   * writes more than this, and the decoder rejects anything above it.
   */
  public static final int MAX_THREE_BYTE_LENGTH = 918744;

  // max value that can be represented using one 8-bit byte
  public static final int MAX_BYTE_VALUE = 256;
  // max value that can be represented in using two 8-bit bytes
  public static final int MAX_DOUBLE_BYTE_VALUE = 65536;
  /**
   * The deepest a field value may sit below the object being parsed. xrpld counts nesting the same way and rejects
   * anything deeper (see {@code STObject.cpp} and {@code STVar.cpp}): the outermost object is at depth 0, every field
   * value is one deeper than the object holding it, and every array element is one deeper than its array. The leaf
   * fields of an object count too, so an object at this depth can only be empty.
   */
  public static final int MAX_NESTING_DEPTH = 10;

  // 1 byte encodes to 2 characters in hex
  private static final int BYTE_HEX_LENGTH = 2;
  private final String hex;

  private int cursor = 0;

  // How many field values are being read on top of one another right now. See MAX_NESTING_DEPTH.
  private int nestingDepth = 0;

  public BinaryParser(String hex) {
    this.hex = hex;
  }

  /**
   * Return the next byte without moving the cursor.
   *
   * @return The {@link UnsignedByte} at the cursor.
   *
   * @throws IllegalArgumentException if no bytes remain.
   */
  public UnsignedByte peek() {
    int remainingBytes = remainingBytes();
    if (remainingBytes < 1) {
      throw new IllegalArgumentException("tried to peek 1 byte(s) but only " + remainingBytes + " remain");
    }
    return UnsignedByte.of(hex.substring(cursor, cursor + BYTE_HEX_LENGTH));
  }

  /**
   * Move the cursor forward without reading.
   *
   * @param bytesToSkip An int representing the number of bytes to skip.
   *
   * @throws IllegalArgumentException if {@code bytesToSkip} is negative or larger than the number of bytes that
   *                                  remain. The cursor does not move in that case.
   */
  public void skip(int bytesToSkip) {
    if (bytesToSkip < 0) {
      throw new IllegalArgumentException("bytesToSkip must not be negative, but was " + bytesToSkip);
    }
    int remainingBytes = remainingBytes();
    if (bytesToSkip > remainingBytes) {
      throw new IllegalArgumentException(
        "tried to skip " + bytesToSkip + " byte(s) but only " + remainingBytes + " remain"
      );
    }
    cursor += bytesToSkip * BYTE_HEX_LENGTH;
  }

  /**
   * Read from this parser.
   *
   * @param bytesToRead An int representing the number of bytes to read.
   *
   * @return An {@link UnsignedByteArray}.
   *
   * @throws IllegalArgumentException if {@code bytesToRead} is negative or larger than the number of bytes that
   *                                  remain. The cursor does not move in that case.
   */
  public UnsignedByteArray read(int bytesToRead) {
    if (bytesToRead < 0) {
      throw new IllegalArgumentException("bytesToRead must not be negative, but was " + bytesToRead);
    }
    int remainingBytes = remainingBytes();
    if (bytesToRead > remainingBytes) {
      throw new IllegalArgumentException(
        "tried to read " + bytesToRead + " byte(s) but only " + remainingBytes + " remain"
      );
    }
    // `fromHex` allocates each `UnsignedByte` exactly once. Building a `List` here and handing it to the public
    // `UnsignedByteArray` constructor would allocate every byte twice, because that constructor defensively copies.
    final UnsignedByteArray result = UnsignedByteArray.fromHex(
      hex.substring(cursor, cursor + bytesToRead * BYTE_HEX_LENGTH)
    );
    skip(bytesToRead);
    return result;
  }

  public UnsignedLong readUInt8() {
    return readUInt(1);
  }

  public UnsignedLong readUInt16() {
    return readUInt(2);
  }

  public UnsignedLong readUInt32() {
    return readUInt(4);
  }

  public UnsignedLong readUInt64() {
    return readUInt(8);
  }

  public int size() {
    return hex.length() / BYTE_HEX_LENGTH;
  }

  public boolean hasMore() {
    return cursor < hex.length();
  }

  /**
   * Reads the length of the variable length encoded bytes.
   *
   * @return The length of the variable length encoded bytes.
   *
   * @throws IllegalArgumentException if the first byte is the reserved value {@code 0xFF}, or if a 3-byte prefix
   *                                  states a length above {@link #MAX_THREE_BYTE_LENGTH}.
   */
  public int readVariableLengthLength() {
    int firstByte = this.readUInt8().intValue();
    if (firstByte <= MAX_ONE_BYTE_LENGTH) {
      return firstByte;
    } else if (firstByte <= MAX_TWO_BYTE_FIRST_BYTE) {
      int b2 = this.readUInt8().intValue();
      return MIN_TWO_BYTE_LENGTH + (firstByte - MIN_TWO_BYTE_FIRST_BYTE) * MAX_BYTE_VALUE + b2;
    } else if (firstByte <= MAX_THREE_BYTE_FIRST_BYTE) {
      int b2 = this.readUInt8().intValue();
      int b3 = this.readUInt8().intValue();
      int length = MIN_THREE_BYTE_LENGTH + (firstByte - MIN_THREE_BYTE_FIRST_BYTE) * MAX_DOUBLE_BYTE_VALUE +
        b2 * MAX_BYTE_VALUE +
        b3;
      if (length > MAX_THREE_BYTE_LENGTH) {
        throw new IllegalArgumentException(
          "Variable length " + length + " exceeds the maximum of " + MAX_THREE_BYTE_LENGTH
        );
      }
      return length;
    }
    throw new IllegalArgumentException("Invalid variable length indicator");
  }

  /**
   * Reads the field ordinal from the BinaryParser.
   *
   * @return Field ordinal.
   */
  public FieldHeader readFieldHeader() {
    int type = this.readUInt8().intValue();
    int nth = type & 15;
    type >>= 4;

    if (type == 0) {
      type = this.readUInt8().intValue();
      if (type == 0 || type < 16) {
        throw new IllegalArgumentException("Cannot read FieldOrdinal, type_code out of range");
      }
    }

    if (nth == 0) {
      nth = this.readUInt8().intValue();
      if (nth == 0 || nth < 16) {
        throw new IllegalArgumentException("Cannot read FieldOrdinal, field_code out of range");
      }
    }

    return FieldHeader.builder().fieldCode(nth).typeCode(type).build();
  }

  /**
   * Read the field from the BinaryParser.
   *
   * @return The field represented by the bytes at the head of the BinaryParser.
   */
  public Optional<FieldInstance> readField() {
    FieldHeader header = readFieldHeader();
    String fieldName = DefinitionsService.getInstance().getFieldName(header);
    return DefinitionsService.getInstance().getFieldInstance(fieldName);
  }

  /**
   * Read a given type from the BinaryParser.
   *
   * @param type The type that you want to read from the BinaryParser.
   * @param <T>  A {@link SerializedType} to read as.
   *
   * @return The instance of the type read from the BinaryParser.
   */
  public <T extends SerializedType<T>> T readType(Class<T> type) {
    try {
      return type.getDeclaredConstructor().newInstance().fromParser(this);
    } catch (Exception e) {
      throw new RuntimeException("could not instantiate field of type " + type.getName(), e);
    }
  }

  /**
   * Get the type associated with a given field.
   *
   * @param field The field that you wan to get the type of.
   *
   * @return The type associated with the given field.
   */
  public SerializedType typeForField(FieldInstance field) {
    return SerializedType.getTypeByName(field.type());
  }

  /**
   * Read value of the type specified by field from the BinaryParser.
   *
   * @param field The field that you want to get the associated value for.
   *
   * @return The value associated with the given field.
   *
   * @throws IllegalArgumentException if the value is nested more than {@link #MAX_NESTING_DEPTH} deep. When the value
   *                                  is itself inside other values, this is the root cause of the
   *                                  {@link RuntimeException} thrown.
   */
  public SerializedType readFieldValue(final FieldInstance field) {
    Objects.requireNonNull(field);

    // Objects and arrays read their members through this method, so this is the one place that sees every level of
    // nesting. Without a limit, a few kilobytes of nested arrays cost minutes of CPU or overflow the stack.
    if (nestingDepth >= MAX_NESTING_DEPTH) {
      throw new IllegalArgumentException(
        "Maximum nesting depth of " + MAX_NESTING_DEPTH + " exceeded at field " + field.name()
      );
    }

    SerializedType type = this.typeForField(field);
    if (type == null) {
      throw new IllegalArgumentException("unsupported type " + type);
    }

    nestingDepth++;
    try {
      if (field.isVariableLengthEncoded()) {
        int sizeHint = this.readVariableLengthLength();
        return type.fromParser(this, sizeHint);
      } else {
        return type.fromParser(this);
      }
    } catch (Exception e) {
      throw new RuntimeException("could not instantiate field of type " + field.name(), e);
    } finally {
      nestingDepth--;
    }
  }

  /**
   * Get the next field and value from the BinaryParser.
   *
   * @return The field and value.
   */
  public Optional<FieldWithValue> readFieldAndValue() {
    return this.readField()
      .map(field ->
        FieldWithValue.builder()
          .field(field)
          .value(this.readFieldValue(field))
          .build());
  }

  /**
   * The number of whole bytes between the cursor and the end of the buffer. Never negative, because {@link #skip(int)}
   * and {@link #read(int)} never move the cursor past the end.
   */
  private int remainingBytes() {
    return (hex.length() - cursor) / BYTE_HEX_LENGTH;
  }

  private UnsignedLong readUInt(int bytes) {
    return ByteUtils.toUnsignedLong(read(bytes));
  }

}
