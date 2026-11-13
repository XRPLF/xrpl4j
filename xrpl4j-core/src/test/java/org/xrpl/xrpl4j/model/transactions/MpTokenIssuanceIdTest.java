package org.xrpl.xrpl4j.model.transactions;

/*-
 * ========================LICENSE_START=================================
 * xrpl4j :: core
 * %%
 * Copyright (C) 2020 - 2023 XRPL Foundation and its contributors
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

import org.junit.jupiter.api.Test;
import org.xrpl.xrpl4j.codec.addresses.AddressCodec;

import java.util.Locale;

/**
 * Unit tests for {@link MpTokenIssuanceId}.
 */
public class MpTokenIssuanceIdTest {

  @Test
  void isIssuerTrueWhenAccountMatchesEmbeddedIssuer() {
    Address issuer = Address.of("rJo2Wu7dymuFaL3QgYaEwgAEN3VcgN8e8c");
    // An issuance ID is a 4-byte (8 hex char) sequence followed by the 20-byte (40 hex char) issuer AccountID.
    String accountIdHex = AddressCodec.getInstance().decodeAccountId(issuer).hexValue();
    MpTokenIssuanceId id = MpTokenIssuanceId.of("00000179" + accountIdHex);

    assertThat(id.isIssuer(issuer)).isTrue();
  }

  @Test
  void isIssuerFalseForDifferentAccount() {
    Address issuer = Address.of("rJo2Wu7dymuFaL3QgYaEwgAEN3VcgN8e8c");
    Address other = Address.of("rHb9CJAWyB4rj91VRWn96DkukG4bwdtyTh");
    String accountIdHex = AddressCodec.getInstance().decodeAccountId(issuer).hexValue();
    MpTokenIssuanceId id = MpTokenIssuanceId.of("00000179" + accountIdHex);

    assertThat(id.isIssuer(other)).isFalse();
  }

  @Test
  void isIssuerIsCaseInsensitiveOnTheIssuanceId() {
    Address issuer = Address.of("rJo2Wu7dymuFaL3QgYaEwgAEN3VcgN8e8c");
    String accountIdHex = AddressCodec.getInstance().decodeAccountId(issuer).hexValue();
    MpTokenIssuanceId id = MpTokenIssuanceId.of(("00000179" + accountIdHex).toLowerCase(Locale.ENGLISH));

    assertThat(id.isIssuer(issuer)).isTrue();
  }

  @Test
  void isIssuerFalseForMalformedIssuanceId() {
    Address account = Address.of("rJo2Wu7dymuFaL3QgYaEwgAEN3VcgN8e8c");
    // Not 48 hex characters — extraction is impossible, so isIssuer returns false rather than throwing.
    assertThat(MpTokenIssuanceId.of("DEADBEEF").isIssuer(account)).isFalse();
  }

}
