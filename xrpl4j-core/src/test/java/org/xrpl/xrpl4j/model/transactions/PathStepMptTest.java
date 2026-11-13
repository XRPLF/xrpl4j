package org.xrpl.xrpl4j.model.transactions;

/*-
 * ========================LICENSE_START=================================
 * xrpl4j :: model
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

import com.fasterxml.jackson.core.JsonProcessingException;
import org.json.JSONException;
import org.junit.jupiter.api.Test;
import org.xrpl.xrpl4j.model.AbstractJsonTest;

/**
 * Unit tests for {@link PathStep#mptIssuanceId()} (see {@code org.xrpl.xrpl4j.codec.binary.types.PathSetMptTest}
 * for the binary-codec-level coverage).
 */
public class PathStepMptTest extends AbstractJsonTest {

  private static final String MPT_ISSUANCE_ID = "00000002430427B80BD2D09D36B70B969E12801065F22308";

  @Test
  public void mptIssuanceIdOnly() throws JsonProcessingException, JSONException {
    MpTokenIssuanceId mptId = MpTokenIssuanceId.of(MPT_ISSUANCE_ID);
    PathStep pathStep = PathStep.builder()
      .mptIssuanceId(mptId)
      .build();

    assertThat(pathStep.mptIssuanceId()).isPresent();
    assertThat(pathStep.mptIssuanceId().get()).isEqualTo(mptId);
    assertThat(pathStep.account()).isEmpty();
    assertThat(pathStep.currency()).isEmpty();
    assertThat(pathStep.issuer()).isEmpty();

    String json = "{\"mpt_issuance_id\":\"" + MPT_ISSUANCE_ID + "\"}";
    assertCanSerializeAndDeserialize(pathStep, json, PathStep.class);
  }

  @Test
  public void mptIssuanceIdWithIssuerIsAllowed() {
    // An issuer may accompany mpt_issuance_id to identify who issued the MPT, mirroring how issuer can
    // accompany currency. The issuer must match the issuer embedded in the MPT issuance id.
    MpTokenIssuanceId mptId = MpTokenIssuanceId.of(MPT_ISSUANCE_ID);
    Address issuer = Address.of("rffMEZLzDQPNU6VYbWNkgQBtMz6gCYnMAG");

    PathStep step = PathStep.builder()
      .mptIssuanceId(mptId)
      .issuer(issuer)
      .build();

    assertThat(step.mptIssuanceId()).isPresent();
    assertThat(step.issuer()).isPresent();
  }

  @Test
  public void mptIssuanceIdWithMismatchingIssuerIsRejected() {
    MpTokenIssuanceId mptId = MpTokenIssuanceId.of(MPT_ISSUANCE_ID);
    Address issuer = Address.of("rHb9CJAWyB4rj91VRWn96DkukG4bwdtyTh"); // not the issuer embedded in MPT_ISSUANCE_ID

    assertThrows(IllegalArgumentException.class, () ->
      PathStep.builder()
        .mptIssuanceId(mptId)
        .issuer(issuer)
        .build()
    );
  }

  @Test
  public void mptIssuanceIdWithCurrencyIsRejected() {
    // Mirrors xrpld's STPathSet.cpp rejection of a type byte with both the currency and MPT bits set.
    MpTokenIssuanceId mptId = MpTokenIssuanceId.of(MPT_ISSUANCE_ID);

    assertThrows(IllegalArgumentException.class, () ->
      PathStep.builder()
        .mptIssuanceId(mptId)
        .currency("USD")
        .build()
    );
  }

  @Test
  public void mptIssuanceIdWithAccountIsAllowed() {
    // An account hop may be followed by a step that changes assets into an MPT. xrpld's STPathSet.cpp only
    // excludes currency + MPT, not account + MPT.
    MpTokenIssuanceId mptId = MpTokenIssuanceId.of(MPT_ISSUANCE_ID);
    Address account = Address.of("rN7n7otQDd6FczFgLdlqtyMVrn3HMfXoKk");

    PathStep step = PathStep.builder()
      .mptIssuanceId(mptId)
      .account(account)
      .build();

    assertThat(step.mptIssuanceId()).isPresent();
    assertThat(step.account()).isPresent();
  }

  @Test
  public void deserializingMptWithIssuerSucceeds() throws JsonProcessingException {
    String json = "{\"mpt_issuance_id\":\"" + MPT_ISSUANCE_ID + "\"," +
      "\"issuer\":\"rffMEZLzDQPNU6VYbWNkgQBtMz6gCYnMAG\"}";

    PathStep step = objectMapper.readValue(json, PathStep.class);
    assertThat(step.mptIssuanceId()).isPresent();
    assertThat(step.issuer()).isPresent();
    assertThat(step.account()).isEmpty();
    assertThat(step.currency()).isEmpty();
  }

  @Test
  public void accountOnlyIsUnaffectedByMptAddition() throws JsonProcessingException, JSONException {
    Address account = Address.of("rN7n7otQDd6FczFgLdlqtyMVrn3HMfXoKk");
    PathStep pathStep = PathStep.builder()
      .account(account)
      .build();

    assertThat(pathStep.account()).isPresent();
    assertThat(pathStep.mptIssuanceId()).isEmpty();

    String json = "{\"account\":\"rN7n7otQDd6FczFgLdlqtyMVrn3HMfXoKk\"}";
    assertCanSerializeAndDeserialize(pathStep, json, PathStep.class);
  }
}
