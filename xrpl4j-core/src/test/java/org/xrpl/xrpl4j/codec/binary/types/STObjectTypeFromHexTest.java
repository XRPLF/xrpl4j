package org.xrpl.xrpl4j.codec.binary.types;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class STObjectTypeFromHexTest {

  @Test
  void fromHexReadsStandaloneObjectWithoutEndMarker() {
    STObjectType object = new STObjectType().fromHex("2400000006");

    assertThat(object.toHex()).isEqualTo("2400000006");
  }

  @Test
  void fromHexWithLengthHintReadsStandaloneObjectWithoutEndMarker() {
    STObjectType object = new STObjectType().fromHex("2400000006", 5);

    assertThat(object.toHex()).isEqualTo("2400000006");
  }
}
