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

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Unit tests for {@link UnsignedByteArray}.
 */
public class UnsignedByteArrayTest {

  static byte MAX_BYTE = (byte) 255;

  /////////
  // of(byte[])
  /////////

  @Test
  void ofByteArray() {
    assertThat(UnsignedByteArray.of(new byte[] {0}).hexValue()).isEqualTo("00");
    assertThat(UnsignedByteArray.of(new byte[] {MAX_BYTE}).hexValue()).isEqualTo("FF");
    assertThat(UnsignedByteArray.of(new byte[] {0, MAX_BYTE}).hexValue()).isEqualTo("00FF");
    assertThat(UnsignedByteArray.of(new byte[] {MAX_BYTE, 0}).hexValue()).isEqualTo("FF00");
    assertThat(UnsignedByteArray.of(new byte[] {MAX_BYTE, MAX_BYTE}).hexValue()).isEqualTo("FFFF");
  }

  /////////
  // of(UnsignedByteArray)
  /////////

  @Test
  void ofUnsignedByteArray() {
    assertThat(UnsignedByteArray.of(UnsignedByte.of(0)).hexValue()).isEqualTo("00");
    assertThat(UnsignedByteArray.of(UnsignedByte.of(MAX_BYTE)).hexValue()).isEqualTo("FF");
    assertThat(UnsignedByteArray.of(UnsignedByte.of(0), UnsignedByte.of((MAX_BYTE))).hexValue()).isEqualTo("00FF");
    assertThat(UnsignedByteArray.of(UnsignedByte.of(MAX_BYTE), UnsignedByte.of((0))).hexValue()).isEqualTo("FF00");
    assertThat(UnsignedByteArray.of(UnsignedByte.of(MAX_BYTE), UnsignedByte.of((MAX_BYTE))).hexValue())
      .isEqualTo("FFFF");
  }

  @Test
  void lowerCaseOrUpperCase() {
    assertThat(UnsignedByteArray.fromHex("Ff").hexValue()).isEqualTo("FF");
    assertThat(UnsignedByteArray.fromHex("00fF").hexValue()).isEqualTo("00FF");
    assertThat(UnsignedByteArray.fromHex("00ff").hexValue()).isEqualTo("00FF");
    assertThat(UnsignedByteArray.fromHex("00FF").hexValue()).isEqualTo("00FF");
    assertThat(UnsignedByteArray.fromHex("fF00").hexValue()).isEqualTo("FF00");
    assertThat(UnsignedByteArray.fromHex("ff00").hexValue()).isEqualTo("FF00");
    assertThat(UnsignedByteArray.fromHex("FF00").hexValue()).isEqualTo("FF00");
    assertThat(UnsignedByteArray.fromHex("abcdef0123").hexValue()).isEqualTo("ABCDEF0123");
  }

  @Test
  void empty() {
    assertThat(UnsignedByteArray.empty()).isEqualTo(UnsignedByteArray.of(new byte[] {}));
    assertThat(UnsignedByteArray.empty().length()).isEqualTo(0);
    assertThat(
      UnsignedByteArray.empty().equals(UnsignedByteArray.of(new byte[] {}))
    ).isTrue();
  }

  @Test
  void length() {
    final int size = 2;
    assertThat(UnsignedByteArray.of(new byte[] {0, MAX_BYTE}).length()).isEqualTo(size);
    assertThat(UnsignedByteArray.of(new byte[] {0, 1}).length()).isEqualTo(UnsignedByteArray.ofSize(size).length());
    assertThat(UnsignedByteArray.ofSize(size).length()).isEqualTo(size);
  }

  @Test
  void ofSize() {
    final int size = 2;
    assertThat(UnsignedByteArray.ofSize(size)).isEqualTo(UnsignedByteArray.of(new byte[] {0, 0}));
    assertThat(UnsignedByteArray.ofSize(size).length()).isEqualTo(size);
    assertThat(UnsignedByteArray.ofSize(size).length()).isEqualTo(UnsignedByteArray.of(new byte[] {0, 0}).length());
    assertThat(UnsignedByteArray.ofSize(size).equals(UnsignedByteArray.of(new byte[] {0, 0}))).isTrue();
  }

  @Test
  void get() {
    byte[] byteArray = new byte[] {0, 1, 2};
    UnsignedByteArray array = UnsignedByteArray.of(byteArray);
    assertThat(array.get(0)).isEqualTo(array.getUnsignedBytes().get(0));
    assertThat(array.get(0).asInt()).isEqualTo(byteArray[0]);
    assertThat(array.get(1).asInt()).isEqualTo(byteArray[1]);
  }

  @Test
  void appendByte() {
    UnsignedByteArray array1 = UnsignedByteArray.of(new byte[] {0, 1});
    UnsignedByteArray array2 = UnsignedByteArray.of(new byte[] {0, 1, 9});
    int initialLength = array1.length();
    assertThat(array1.append(UnsignedByte.of(9))).isEqualTo(array2);
    assertThat(array1.length() - 1).isEqualTo(initialLength);
    assertThat(array2.length()).isEqualTo(initialLength + 1);
  }

  @Test
  void appendByteArray() {
    UnsignedByteArray array1 = UnsignedByteArray.of(new byte[] {0, 1});
    UnsignedByteArray array2 = UnsignedByteArray.of(new byte[] {0, 1, 8, 9});
    int initialLength = array1.length();
    assertThat(array1.append(UnsignedByteArray.of(new byte[] {8, 9}))).isEqualTo(array2);
    assertThat(array1.length()).isEqualTo(initialLength + 2);
    assertThat(array2.length()).isEqualTo(initialLength + 2);
  }

  @Test
  void fill() {
    List<UnsignedByte> unsignedBytes1 = new ArrayList<>();
    List<UnsignedByte> unsignedBytes2 = Arrays.asList(UnsignedByte.of(0), UnsignedByte.of(0));
    List<UnsignedByte> filledBytes = UnsignedByteArray.fill(2);
    assertThat(unsignedBytes1).isEqualTo(UnsignedByteArray.fill(0));
    assertThat(unsignedBytes1.size()).isEqualTo(0);
    assertThat(unsignedBytes2).isEqualTo(filledBytes);
    assertThat(unsignedBytes2.equals(filledBytes)).isTrue();
  }

  @Test
  void set() {
    UnsignedByteArray array1 = UnsignedByteArray.of(new byte[] {0, 1});
    UnsignedByteArray array2 = UnsignedByteArray.of(new byte[] {0, 9});
    assertThat(array1).isNotEqualTo(array2);
    array1.set(1, UnsignedByte.of(9));
    assertThat(array1).isEqualTo(array2);
  }

  @Test
  void slice() {
    UnsignedByteArray array1 = UnsignedByteArray.of(new byte[] {0, 8, 9, 1});
    UnsignedByteArray array2 = UnsignedByteArray.of(new byte[] {8, 9});
    assertThat(array1).isNotEqualTo(array2);
    assertThat(array1.slice(1, 3)).isEqualTo(array2);
    assertThrows(IndexOutOfBoundsException.class, () -> array1.slice(1, 5));
  }

  @Test
  void reverse() {
    // Test basic reversal
    UnsignedByteArray array1 = UnsignedByteArray.of(new byte[] {0, 1, 2, 3});
    UnsignedByteArray array2 = UnsignedByteArray.of(new byte[] {3, 2, 1, 0});
    assertThat(array1.reverse()).isEqualTo(array2);

    assertThat(array1).isEqualTo(UnsignedByteArray.of(new byte[] {0, 1, 2, 3}));
    assertThat(UnsignedByteArray.fromHex("01020304").reverse().hexValue()).isEqualTo("04030201");
    assertThat(UnsignedByteArray.of(new byte[] {5}).reverse()).isEqualTo(UnsignedByteArray.of(new byte[] {5}));
    assertThat(UnsignedByteArray.empty().reverse()).isEqualTo(UnsignedByteArray.empty());

    UnsignedByteArray original = UnsignedByteArray.fromHex("ABCDEF0123");
    assertThat(original.reverse().reverse()).isEqualTo(original);
  }

  @Test
  void hashcode() {
    UnsignedByteArray array1 = UnsignedByteArray.of(new byte[] {0, 1});
    assertThat(array1).isNotEqualTo(UnsignedByteArray.of(new byte[] {8, 9}));
    assertThat(array1.hashCode()).isNotEqualTo(UnsignedByteArray.of(new byte[] {8, 9}).hashCode());
    assertThat(array1.hashCode()).isEqualTo(array1.hashCode());
    assertThat(array1.hashCode()).isEqualTo(UnsignedByteArray.of(new byte[] {0, 1}).hashCode());
  }

  @Test
  void unsignedByteArrayToString() {
    UnsignedByteArray array1 = UnsignedByteArray.of(new byte[] {0, 1});
    UnsignedByteArray array2 = UnsignedByteArray.of(new byte[] {8, 9});
    assertThat(array1.toString()).isEqualTo(array1.toString());
    assertThat(array1).isNotEqualTo(array2);
    assertThat(array1.toString()).isEqualTo(array2.toString());
  }

  @Test
  void unsignedByteArrayEqualsTest() {
    UnsignedByteArray array1 = UnsignedByteArray.of(new byte[] {0, MAX_BYTE});
    UnsignedByteArray array2 = UnsignedByteArray.of(new byte[] {MAX_BYTE, 0});
    UnsignedByteArray array3 = UnsignedByteArray.of(new byte[] {0, MAX_BYTE});
    UnsignedByteArray array4 = array1;

    assertThat(array1.equals(array1)).isTrue();
    assertThat(array1.equals(array2)).isFalse();
    assertThat(array1.equals(array3)).isTrue();
    assertThat(array1 == array3).isFalse();
    assertThat(array1.toByteArray() == array3.toByteArray()).isFalse();
    assertThat(array1.getUnsignedBytes() == array3.getUnsignedBytes()).isFalse();
    assertThat(array1.equals(array3)).isTrue();
    assertThat(array1.equals(array4)).isTrue();
    assertThat(array1.equals(array2)).isFalse();
    assertThat(array1.equals(array3)).isTrue();
    assertThat(Arrays.equals(array1.toByteArray(), array3.toByteArray())).isTrue();
    assertThat(array1.equals(new Object())).isFalse();
  }

  @Test
  void destroy() {
    UnsignedByteArray uba = UnsignedByteArray.of(new byte[] {0, MAX_BYTE});
    uba.destroy();
    assertThat(uba.isDestroyed()).isTrue();
    assertThat(uba.toByteArray()).isEqualTo(new byte[0]);
    assertThat(uba.hexValue()).isEqualTo("");
    assertThat(uba.hashCode()).isEqualTo(32);
  }
  /////////
  // Defensive copying: an UnsignedByteArray must never alias UnsignedByte instances it did not create, because
  // UnsignedByte is mutable (destroy() zeroes it) and callers may pass shared/static constants.
  /////////

  @Test
  void constructorCopiesListAndElements() {
    UnsignedByte shared = UnsignedByte.of(0xED);
    List<UnsignedByte> list = new ArrayList<>();
    list.add(shared);
    UnsignedByteArray array = new UnsignedByteArray(list);

    assertThat(array.get(0)).isNotSameAs(shared);
    array.destroy();
    assertThat(shared.asInt()).isEqualTo(0xED);
    assertThat(shared.isDestroyed()).isFalse();
    assertThat(list).containsExactly(shared); // caller's list untouched
  }

  @Test
  void ofUnsignedBytesCopiesElements() {
    UnsignedByte first = UnsignedByte.of(0xED);
    UnsignedByte second = UnsignedByte.of(0x01);
    UnsignedByteArray array = UnsignedByteArray.of(first, second);

    assertThat(array.get(0)).isNotSameAs(first);
    assertThat(array.get(1)).isNotSameAs(second);
    array.destroy();
    assertThat(first.asInt()).isEqualTo(0xED);
    assertThat(first.isDestroyed()).isFalse();
    assertThat(second.asInt()).isEqualTo(0x01);
    assertThat(second.isDestroyed()).isFalse();
  }

  @Test
  void appendUnsignedByteCopiesElement() {
    UnsignedByte shared = UnsignedByte.of(0xED);
    UnsignedByteArray array = UnsignedByteArray.empty().append(shared);

    assertThat(array.get(0)).isNotSameAs(shared);
    array.destroy();
    assertThat(shared.asInt()).isEqualTo(0xED);
    assertThat(shared.isDestroyed()).isFalse();
  }

  @Test
  void appendUnsignedByteArrayCopiesElements() {
    UnsignedByteArray source = UnsignedByteArray.of(new byte[] {(byte) 0xED, 0x01});
    UnsignedByteArray array = UnsignedByteArray.empty().append(source);

    assertThat(array.get(0)).isNotSameAs(source.get(0));
    array.destroy();
    assertThat(source.hexValue()).isEqualTo("ED01");
    assertThat(source.get(0).isDestroyed()).isFalse();
    assertThat(source.isDestroyed()).isFalse();
  }

  @Test
  void setCopiesElement() {
    UnsignedByte shared = UnsignedByte.of(0xED);
    UnsignedByteArray array = UnsignedByteArray.ofSize(1);
    array.set(0, shared);

    assertThat(array.get(0)).isNotSameAs(shared);
    array.destroy();
    assertThat(shared.asInt()).isEqualTo(0xED);
    assertThat(shared.isDestroyed()).isFalse();
  }

  @Test
  void sliceDoesNotAliasParent() {
    UnsignedByteArray parent = UnsignedByteArray.of(new byte[] {0, 8, 9, 1});
    UnsignedByteArray slice = parent.slice(1, 3);

    slice.destroy();
    assertThat(parent.hexValue()).isEqualTo("00080901");
    assertThat(parent.length()).isEqualTo(4);
    assertThat(parent.isDestroyed()).isFalse();
  }

  @Test
  void destroyingParentDoesNotDestroySlice() {
    UnsignedByteArray parent = UnsignedByteArray.of(new byte[] {0, 8, 9, 1});
    UnsignedByteArray slice = parent.slice(1, 3);

    parent.destroy();
    assertThat(slice.hexValue()).isEqualTo("0809");
    assertThat(slice.isDestroyed()).isFalse();
  }

  @Test
  void reverseDoesNotAliasSource() {
    UnsignedByteArray source = UnsignedByteArray.of(new byte[] {1, 2});
    UnsignedByteArray reversed = source.reverse();

    reversed.destroy();
    assertThat(source.hexValue()).isEqualTo("0102");
    assertThat(source.isDestroyed()).isFalse();
  }

  @Test
  void getUnsignedBytesIsUnmodifiable() {
    UnsignedByte shared = UnsignedByte.of(0xED);
    UnsignedByteArray array = UnsignedByteArray.of(new byte[] {1, 2});
    List<UnsignedByte> view = array.getUnsignedBytes();

    assertThrows(UnsupportedOperationException.class, () -> view.add(shared));
    assertThrows(UnsupportedOperationException.class, () -> view.set(0, shared));
    assertThrows(UnsupportedOperationException.class, () -> view.remove(0));
    assertThrows(UnsupportedOperationException.class, view::clear);

    array.destroy();
    assertThat(shared.asInt()).isEqualTo(0xED);
    assertThat(shared.isDestroyed()).isFalse();
  }

  @Test
  void getUnsignedBytesReflectsLaterChanges() {
    UnsignedByteArray array = UnsignedByteArray.of(new byte[] {1});
    List<UnsignedByte> view = array.getUnsignedBytes();

    array.append(UnsignedByte.of(2));
    assertThat(view).hasSize(2);
  }

  @Test
  void getReturnsTheStoredInstance() {
    UnsignedByteArray array = UnsignedByteArray.of(new byte[] {(byte) 0xED});

    // Documented behavior: `get` does not copy, so a change to the returned byte is a change to the array.
    array.get(0).destroy();
    assertThat(array.hexValue()).isEqualTo("00");
  }

  /////////
  // Hex parsing: only ASCII hex digits are accepted, and parsing never changes the number of characters.
  /////////

  @Test
  void fromHexAcceptsEitherCase() {
    assertThat(UnsignedByteArray.fromHex("abcdef0123").hexValue()).isEqualTo("ABCDEF0123");
    assertThat(UnsignedByteArray.fromHex("ABCDEF0123").hexValue()).isEqualTo("ABCDEF0123");
    assertThat(UnsignedByteArray.fromHex("aBcDeF").hexValue()).isEqualTo("ABCDEF");
  }

  @Test
  void fromHexRejectsCharactersThatUpperCaseToHex() {
    // U+FB00 (LATIN SMALL LIGATURE FF) upper-cases to the two characters "FF". It must not decode as 0xFF.
    final String ligature = "\uFB00"; // <-- LATIN SMALL LIGATURE FF
    assertThrows(NumberFormatException.class, () -> UnsignedByteArray.fromHex(ligature));
    assertThrows(NumberFormatException.class, () -> UnsignedByteArray.fromHex(ligature + ligature));
    assertThrows(NumberFormatException.class, () -> UnsignedByteArray.fromHex("00" + ligature + "00"));
  }

  @Test
  void fromHexRejectsNonAsciiDigits() {
    assertThrows(NumberFormatException.class, () -> UnsignedByteArray.fromHex("\uFF21\uFF21")); // <-- fullwidth A
    assertThrows(NumberFormatException.class, () -> UnsignedByteArray.fromHex("\u0663\u0663")); // <-- Arabic-Indic 3
    assertThrows(NumberFormatException.class, () -> UnsignedByteArray.fromHex("ZZ"));
  }
}
