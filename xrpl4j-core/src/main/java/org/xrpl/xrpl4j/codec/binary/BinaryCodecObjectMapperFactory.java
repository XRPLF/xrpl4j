package org.xrpl.xrpl4j.codec.binary;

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

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.core.StreamReadFeature;
import com.fasterxml.jackson.core.json.JsonWriteFeature;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.datatype.guava.GuavaModule;
import com.fasterxml.jackson.datatype.jdk8.Jdk8Module;

public class BinaryCodecObjectMapperFactory {

  private static ObjectMapper objectMapper = JsonMapper.builder()
    // Reject a JSON object that names the same field twice. Without this Jackson keeps the last occurrence, so the
    // codec would encode a value other than the first one a reader of the JSON sees.
    .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
    .addModule(new Jdk8Module())
    .addModule(new GuavaModule())
    .configure(JsonGenerator.Feature.WRITE_BIGDECIMAL_AS_PLAIN, true)
    .configure(JsonWriteFeature.WRITE_NUMBERS_AS_STRINGS, false)
    // Property names are matched case-sensitively (Jackson's default), and an unknown property is an error. So a
    // nested object that names a field a second time in a different letter case, such as `value` and `VALUE` in
    // an amount, is rejected rather than bound with whichever of the two came last.
    .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, true)
    // Equivalent to the deprecated serializationInclusion(NON_EMPTY), which applied NON_EMPTY to both values and
    // content (e.g., map values).
    .defaultPropertyInclusion(JsonInclude.Value.construct(JsonInclude.Include.NON_EMPTY, JsonInclude.Include.NON_EMPTY))
    .build();

  public static ObjectMapper getObjectMapper() {
    return objectMapper;
  }

}
