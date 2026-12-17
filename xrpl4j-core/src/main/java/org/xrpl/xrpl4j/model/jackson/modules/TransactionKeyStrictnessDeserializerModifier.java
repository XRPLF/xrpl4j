package org.xrpl.xrpl4j.model.jackson.modules;

/*-
 * ========================LICENSE_START=================================
 * xrpl4j :: core
 * %%
 * Copyright (C) 2020 - 2026 XRPL Foundation and its contributors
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

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.BeanDescription;
import com.fasterxml.jackson.databind.DeserializationConfig;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;
import com.fasterxml.jackson.databind.deser.BeanDeserializerModifier;
import com.fasterxml.jackson.databind.deser.std.DelegatingDeserializer;
import com.fasterxml.jackson.databind.introspect.BeanPropertyDefinition;
import org.xrpl.xrpl4j.model.transactions.Transaction;

import java.io.IOException;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * A {@link BeanDeserializerModifier} that makes deserialization of a {@link Transaction} fail when its JSON has a key
 * that differs from one of the transaction's own field names only by letter case, such as {@code destination} for
 * {@code Destination}.
 *
 * <p>Property names are matched case-sensitively, so such a key never binds to the typed field. Without this
 * modifier it would instead be kept in {@link Transaction#unknownFields()} and written back out next to the canonical
 * key whenever the transaction is serialized. That JSON would then name the field twice for any case-insensitive
 * reader, and xrpld rejects the unrecognized key. Failing here keeps such a key out of every transaction xrpl4j
 * produces from JSON.</p>
 *
 * <p>Keys that are not a case variant of a known field are unaffected and are still kept in
 * {@link Transaction#unknownFields()}.</p>
 */
public class TransactionKeyStrictnessDeserializerModifier extends BeanDeserializerModifier {

  private static final long serialVersionUID = 1L;

  @Override
  public JsonDeserializer<?> modifyDeserializer(
    final DeserializationConfig config,
    final BeanDescription beanDesc,
    final JsonDeserializer<?> deserializer
  ) {
    // Each Immutables-generated transaction class is deserialized through a nested `Json` class, which also
    // implements the transaction interface but only collects the raw properties and cannot report its unknown
    // fields. That class is the one carrying the any-setter, so it is skipped here; the check runs on the finished
    // transaction instead.
    if (!Transaction.class.isAssignableFrom(beanDesc.getBeanClass()) || beanDesc.findAnySetterAccessor() != null) {
      return deserializer;
    }

    final Map<String, String> canonicalNamesByLowerCase = new HashMap<>();
    for (BeanPropertyDefinition property : beanDesc.findProperties()) {
      canonicalNamesByLowerCase.put(property.getName().toLowerCase(Locale.ROOT), property.getName());
    }
    return new CaseVariantRejectingDeserializer(deserializer, canonicalNamesByLowerCase);
  }

  /**
   * Delegates to the regular {@link Transaction} deserializer, then rejects the result if any of its unknown fields
   * is a case variant of a known field name.
   */
  static final class CaseVariantRejectingDeserializer extends DelegatingDeserializer {

    private static final long serialVersionUID = 1L;

    private final Map<String, String> canonicalNamesByLowerCase;

    CaseVariantRejectingDeserializer(
      final JsonDeserializer<?> delegatee,
      final Map<String, String> canonicalNamesByLowerCase
    ) {
      super(delegatee);
      this.canonicalNamesByLowerCase = canonicalNamesByLowerCase;
    }

    @Override
    protected JsonDeserializer<?> newDelegatingInstance(final JsonDeserializer<?> newDelegatee) {
      return new CaseVariantRejectingDeserializer(newDelegatee, canonicalNamesByLowerCase);
    }

    @Override
    public Object deserialize(final JsonParser parser, final DeserializationContext ctxt) throws IOException {
      final Object value = super.deserialize(parser, ctxt);
      if (value instanceof Transaction) {
        for (String key : ((Transaction) value).unknownFields().keySet()) {
          final String canonicalName = canonicalNamesByLowerCase.get(key.toLowerCase(Locale.ROOT));
          if (canonicalName != null) {
            ctxt.reportInputMismatch(
              handledType(),
              "Unrecognized field \"%s\": it differs from the transaction field \"%s\" only by letter case. " +
                "Field names must be spelled exactly as xrpld spells them.",
              key, canonicalName
            );
          }
        }
      }
      return value;
    }
  }
}
