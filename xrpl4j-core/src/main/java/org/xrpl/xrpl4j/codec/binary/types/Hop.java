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

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import org.immutables.value.Value.Immutable;

import java.util.Optional;

/**
 * Model object a Hop object inside a XRPL {@link PathType} object.
 */
@Immutable
@JsonSerialize(as = ImmutableHop.class)
@JsonDeserialize(as = ImmutableHop.class)
@JsonIgnoreProperties({"type", "type_hex"})
public interface Hop {

  static ImmutableHop.Builder builder() {
    return ImmutableHop.builder();
  }

  Optional<JsonNode> issuer();

  Optional<JsonNode> account();

  Optional<JsonNode> currency();

  @JsonProperty("mpt_issuance_id")
  Optional<JsonNode> mptIssuanceId();

}
