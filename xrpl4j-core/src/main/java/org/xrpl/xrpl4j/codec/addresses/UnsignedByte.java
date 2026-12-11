package org.xrpl.xrpl4j.codec.addresses;

/*-
 * ========================LICENSE_START=================================
 * xrpl4j :: address-codec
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

import com.google.common.base.Preconditions;
import com.google.common.io.BaseEncoding;

import java.util.Objects;
import javax.security.auth.Destroyable;

/**
 * Unsigned byte where value can be 0 to 255.
 */
public class UnsignedByte implements Destroyable {

  // since Java byte is signed need to use int to handle max value 255
  private int value;
  private boolean destroyed;

  private UnsignedByte(final int value) {
    Preconditions.checkArgument(value >= 0);
    Preconditions.checkArgument(value <= 255);
    this.value = value;
  }

  /**
   * Copy constructor. Constructs an {@link UnsignedByte} from an {@code UnsignedByte}.
   *
   * @param value An {@code int} value.
   *
   * @return An {@link UnsignedByte}.
   */
  public static UnsignedByte of(final UnsignedByte value) {
    return new UnsignedByte(value.asInt());
  }

  /**
   * Construct an {@link UnsignedByte} from an {@code int}.
   *
   * @param value An {@code int} value.
   *
   * @return An {@link UnsignedByte}.
   */
  public static UnsignedByte of(final int value) {
    return new UnsignedByte(value);
  }

  /**
   * Construct an {@link UnsignedByte} from a {@code byte}.
   *
   * @param value A {@code byte} value.
   *
   * @return An {@link UnsignedByte}.
   */
  public static UnsignedByte of(final byte value) {
    return new UnsignedByte(value & 0xff);
  }

  /**
   * Construct an {@link UnsignedByte} from high bits and low bits.
   *
   * @param highBits A {@code byte} of the high bits.
   * @param lowBits  A {@code byte} of the low bits.
   *
   * @return An {@link UnsignedByte}.
   */
  public static UnsignedByte of(final byte highBits, final byte lowBits) {
    return new UnsignedByte((highBits << 4) + lowBits);
  }

  /**
   * Construct an {@link UnsignedByte} from a hexadecimal {@link String} of exactly two characters.
   *
   * <p>Only the ASCII characters {@code 0-9}, {@code a-f} and {@code A-F} are accepted. Other characters that
   * {@link Character#digit(char, int)} treats as digits (e.g., fullwidth or Arabic-Indic digits) are rejected, so that
   * exactly one {@link String} (ignoring case) decodes to any given byte.
   *
   * @param hex A hexadecimal encoded {@link String} that is exactly two characters long.
   *
   * @return An {@link UnsignedByte}.
   *
   * @throws NumberFormatException if {@code hex} is not exactly two characters long, or if either character is not an
   *                               ASCII hexadecimal digit.
   */
  public static UnsignedByte of(final String hex) {
    Objects.requireNonNull(hex);
    if (hex.length() != 2) {
      // One byte is exactly two hex digits. Reading only the first two characters of a longer input would silently
      // ignore the rest. The input is deliberately left out of the message: it may be secret key material.
      throw new NumberFormatException("Hex must be exactly 2 characters long, but was " + hex.length() + ".");
    }
    final int highBits = hexDigit(hex.charAt(0)); // <-- first character: the upper 4 bits of the byte.
    final int lowBits = hexDigit(hex.charAt(1)); // <-- second character: the lower 4 bits of the byte.
    // Shifting left by 4 moves `highBits` into the upper half of the byte (the same as multiplying by 16), leaving the
    // lower half zero for `lowBits` to fill. E.g., "A7" is (10 << 4) + 7 = 160 + 7 = 167, which is 0xA7.
    return new UnsignedByte((highBits << 4) + lowBits);
  }

  /**
   * Converts an ASCII hexadecimal digit to its value.
   *
   * @param character A {@code char} to convert.
   *
   * @return The value of {@code character}, from 0 to 15.
   *
   * @throws NumberFormatException if {@code character} is not one of {@code 0-9}, {@code a-f} or {@code A-F}.
   */
  private static int hexDigit(final char character) {
    // A `char` is a number: its character code. Subtracting one `char` from another gives an `int`, which is the
    // distance between the two codes. Each range below is contiguous in ASCII, so the distance from the start of a
    // range is the digit's position in that range.
    if (character >= '0' && character <= '9') {
      // '0'..'9' are codes 48..57, so e.g. '7' - '0' is 55 - 48 = 7.
      return character - '0';
    }
    if (character >= 'a' && character <= 'f') {
      // 'a'..'f' are codes 97..102 and stand for 10..15, so e.g. 'c' - 'a' + 10 is 99 - 97 + 10 = 12.
      return character - 'a' + 10;
    }
    if (character >= 'A' && character <= 'F') {
      // 'A'..'F' are codes 65..70 and also stand for 10..15, so e.g. 'C' - 'A' + 10 is 67 - 65 + 10 = 12.
      return character - 'A' + 10;
    }
    // The offending character is deliberately left out of the message: the input may be secret key material.
    throw new NumberFormatException("Hex must contain only the ASCII characters 0-9, a-f and A-F.");
  }

  /**
   * Converts the {@link UnsignedByte} to a signed int. Necessary if the {@link UnsignedByte} has a value greater than
   * 127 and the result needs to be used for numeric purposes.
   *
   * @return This {@link UnsignedByte}'s value as a signed int.
   */
  public int asInt() {
    return value;
  }

  /**
   * Converts the {@link UnsignedByte} to a signed byte. Note that this can be unsafe to do if the underlying value is
   * greater than 127 which is the max value for signed byte in Java AND the byte is being used for numerical purposes.
   *
   * @return This {@link UnsignedByte}'s value as a signed byte.
   */
  public byte asByte() {
    return (byte) value;
  }

  /**
   * Gets the 4 high order bits of the underlying {@link UnsignedByte}.
   *
   * @return The 4 high order bits of this {@link UnsignedByte}.
   */
  public int getHighBits() {
    return value >> 4;
  }

  /**
   * Gets the 4 low order bits of the underlying {@link UnsignedByte}.
   *
   * @return The 4 low order bits of this {@link UnsignedByte}.
   */
  public int getLowBits() {
    return value & 0x0F;
  }

  /**
   * Checks if the nth bit (1-based index from left to right) is set.
   *
   * @param nth The index of the bit to check.
   *
   * @return {@code true} if the nth bit is set, otherwise {@code false}.
   */
  public boolean isNthBitSet(final int nth) {
    Preconditions.checkArgument(nth >= 1 && nth <= 8);
    return ((value >> (8 - nth)) & 1) == 1;
  }

  /**
   * Does a bitwise OR on this {@link UnsignedByte} and the given {@link UnsignedByte}, and returns a new
   * {@link UnsignedByte} as the result.
   *
   * @param unsignedByte The {@link UnsignedByte} to perform a bitwise OR on.
   *
   * @return The result of the bitwise OR operation.
   */
  public UnsignedByte or(final UnsignedByte unsignedByte) {
    return UnsignedByte.of(value | unsignedByte.value);
  }

  /**
   * Encodes this {@link UnsignedByte} as a hexadecimal {@link String}.
   *
   * @return The hex {@link String} value of this {@link UnsignedByte}.
   */
  public String hexValue() {
    return BaseEncoding.base16().encode(new byte[] {(byte) asInt()});
  }

  @Override
  public boolean equals(final Object object) {
    if (this == object) {
      return true;
    }
    if (!(object instanceof UnsignedByte)) {
      return false;
    }
    UnsignedByte that = (UnsignedByte) object;
    return value == that.value;
  }

  @Override
  public int hashCode() {
    return Objects.hash(value);
  }

  @Override
  public void destroy() {
    this.value = 0;
    this.destroyed = true;
  }

  @Override
  public boolean isDestroyed() {
    return this.destroyed;
  }
}
