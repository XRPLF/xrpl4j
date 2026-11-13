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

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.xrpl.xrpl4j.codec.addresses.UnsignedByte;
import org.xrpl.xrpl4j.codec.addresses.UnsignedByteArray;
import org.xrpl.xrpl4j.codec.binary.BinaryCodecObjectMapperFactory;
import org.xrpl.xrpl4j.codec.binary.serdes.BinaryParser;
import org.xrpl.xrpl4j.model.transactions.Address;
import org.xrpl.xrpl4j.model.transactions.MpTokenIssuanceId;

import java.util.Locale;

/**
 * Codec for XRPL Hop object inside a Path object.
 */
public class HopType extends SerializedType<HopType> {

  /**
   * Constant for masking types of a Hop.
   */
  public static final byte TYPE_ACCOUNT = 0x01;
  public static final byte TYPE_CURRENCY = 0x10;
  public static final byte TYPE_ISSUER = 0x20;
  public static final byte TYPE_MPT = 0x40;

  /**
   * The union of every known type bit. A type byte with any other bit set is malformed and must be rejected rather
   * than silently ignored, because silently skipping an unrecognized bit desynchronizes this parser from the bytes
   * that follow it.
   */
  private static final int TYPE_ALL = TYPE_ACCOUNT | TYPE_CURRENCY | TYPE_ISSUER | TYPE_MPT;

  /** An MPTokenIssuanceID is a 4-byte sequence (8 hex chars) followed by the 20-byte issuer AccountID. */
  private static final int MPT_ISSUANCE_ID_SEQUENCE_HEX_LENGTH = 8;

  private static final ObjectMapper objectMapper = BinaryCodecObjectMapperFactory.getObjectMapper();

  public HopType() {
    this(UnsignedByteArray.empty());
  }

  public HopType(UnsignedByteArray list) {
    super(list);
  }

  @Override
  public HopType fromParser(BinaryParser parser) {
    int type = readAndValidateType(parser);

    UnsignedByteArray byteArray = UnsignedByteArray.of(UnsignedByte.of(type));

    if ((type & TYPE_ACCOUNT) > 0) {
      byteArray.append(parser.read(AccountIdType.WIDTH));
    }

    if ((type & TYPE_CURRENCY) > 0) {
      byteArray.append(parser.read(CurrencyType.WIDTH));
    } else if ((type & TYPE_MPT) > 0) {
      byteArray.append(parser.read(UInt192Type.WIDTH_BYTES));
    }

    if ((type & TYPE_ISSUER) > 0) {
      byteArray.append(parser.read(AccountIdType.WIDTH));
    }

    return new HopType(byteArray);
  }

  @Override
  public HopType fromJson(JsonNode node) throws JsonProcessingException {
    if (!node.isObject()) {
      throw new IllegalArgumentException("node is not an object");
    }

    Hop hop = objectMapper.treeToValue(node, Hop.class);

    if (!hop.account().isPresent() && !hop.currency().isPresent() &&
      !hop.mptIssuanceId().isPresent() && !hop.issuer().isPresent()) {
      throw new IllegalArgumentException("Bad path element: empty hop");
    }

    if (hop.currency().isPresent() && hop.mptIssuanceId().isPresent()) {
      throw new IllegalArgumentException("Bad path element: MPT and Currency");
    }

    hop.mptIssuanceId().ifPresent(mptIssuanceId -> {
      MpTokenIssuanceId issuanceId = MpTokenIssuanceId.of(mptIssuanceId.asText());
      String issuerHex = issuanceId.value()
        .substring(MPT_ISSUANCE_ID_SEQUENCE_HEX_LENGTH)
        .toUpperCase(Locale.ENGLISH);
      if (issuerHex.chars().allMatch(digit -> digit == '0')) {
        throw new IllegalArgumentException("Bad path element: MPT issuance id has a zero issuer");
      }

      hop.issuer().ifPresent(issuer -> {
        if (!issuanceId.isIssuer(Address.of(issuer.asText()))) {
          throw new IllegalArgumentException("Bad path element: issuer does not match MPT issuance id issuer");
        }
      });
    });

    UnsignedByteArray byteArray = UnsignedByteArray.ofSize(1);

    hop.account().ifPresent(account -> {
      byteArray.append(new AccountIdType().fromJson(account).value());
      byteArray.set(0, byteArray.get(0).or(UnsignedByte.of(TYPE_ACCOUNT)));
    });

    hop.currency().ifPresent(currency -> {
      byteArray.append(new CurrencyType().fromJson(currency).value());
      byteArray.set(0, byteArray.get(0).or(UnsignedByte.of(TYPE_CURRENCY)));
    });

    hop.mptIssuanceId().ifPresent(mptIssuanceId -> {
      byteArray.append(new UInt192Type().fromJson(mptIssuanceId).value());
      byteArray.set(0, byteArray.get(0).or(UnsignedByte.of(TYPE_MPT)));
    });

    hop.issuer().ifPresent(issuer -> {
      byteArray.append(new AccountIdType().fromJson(issuer).value());
      byteArray.set(0, byteArray.get(0).or(UnsignedByte.of(TYPE_ISSUER)));
    });

    return new HopType(byteArray);
  }

  @Override
  public JsonNode toJson() {
    BinaryParser parser = new BinaryParser(this.toHex());
    int type = readAndValidateType(parser);

    ImmutableHop.Builder builder = Hop.builder();

    if ((type & TYPE_ACCOUNT) > 0) {
      builder.account(new AccountIdType().fromParser(parser).toJson());
    }

    if ((type & TYPE_CURRENCY) > 0) {
      builder.currency(new CurrencyType().fromParser(parser).toJson());
    } else if ((type & TYPE_MPT) > 0) {
      builder.mptIssuanceId(new UInt192Type().fromParser(parser).toJson());
    }

    if ((type & TYPE_ISSUER) > 0) {
      builder.issuer(new AccountIdType().fromParser(parser).toJson());
    }

    return objectMapper.valueToTree(builder.build());
  }

  /**
   * Reads the type byte from {@code parser} and validates it: rejects any bit outside {@link #TYPE_ALL}, and
   * rejects {@link #TYPE_CURRENCY} combined with {@link #TYPE_MPT}. Shared by {@link #fromParser} and
   * {@link #toJson} so the two cannot drift apart.
   *
   * @param parser The {@link BinaryParser} to read the type byte from.
   *
   * @return The validated type byte, as an {@code int}.
   */
  private static int readAndValidateType(BinaryParser parser) {
    int type = parser.readUInt8().intValue();

    if ((type & ~TYPE_ALL) != 0) {
      throw new IllegalArgumentException("Bad path element type: " + type);
    }

    if ((type & TYPE_CURRENCY) > 0 && (type & TYPE_MPT) > 0) {
      throw new IllegalArgumentException("Bad path element: MPT and Currency");
    }

    return type;
  }
}
