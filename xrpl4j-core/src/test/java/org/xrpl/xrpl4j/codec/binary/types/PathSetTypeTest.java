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
import org.xrpl.xrpl4j.codec.binary.serdes.BinaryParser;

class PathSetTypeTest {

  private static final PathSetType codec = new PathSetType();
  private static final String PATH_HEX = "018B1CE810C13D6F337DAC85863B3D70265A24DF44";
  private static final String PATH_JSON = "[{\"account\":\"rDgZZ3wyprx4ZqrGQUkquE9Fs2Xs8XBcdw\"}]";

  @Test
  void fromParserDecodesOnePathEndingInEndMarker() {
    String hex = PATH_HEX + "00";

    PathSetType pathSet = codec.fromParser(new BinaryParser(hex));

    assertThat(pathSet.toHex()).isEqualTo(hex);
    assertThat(pathSet.toJson().toString()).isEqualTo("[" + PATH_JSON + "]");
  }

  @Test
  void fromParserDecodesTwoPathsEndingInEndMarker() {
    String hex = PATH_HEX + "FF" + PATH_HEX + "00";

    PathSetType pathSet = codec.fromParser(new BinaryParser(hex));

    assertThat(pathSet.toHex()).isEqualTo(hex);
    assertThat(pathSet.toJson().toString()).isEqualTo("[" + PATH_JSON + "," + PATH_JSON + "]");
  }

  @Test
  void fromParserRejectsPathSetEndingInSeparator() {
    BinaryParser parser = new BinaryParser(PATH_HEX + "FF");

    assertThatThrownBy(() -> codec.fromParser(parser))
      .isInstanceOf(IllegalArgumentException.class)
      .hasMessage("Missing end-of-path-set marker.");
  }

  @Test
  void fromParserRejectsEmptyInput() {
    BinaryParser parser = new BinaryParser("");

    assertThatThrownBy(() -> codec.fromParser(parser))
      .isInstanceOf(IllegalArgumentException.class)
      .hasMessage("Missing end-of-path-set marker.");
  }

}
