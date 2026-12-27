package org.xrpl.xrpl4j.model.transactions.metadata;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.google.common.primitives.UnsignedInteger;
import org.json.JSONException;
import org.junit.jupiter.api.Test;
import org.xrpl.xrpl4j.model.AbstractJsonTest;
import org.xrpl.xrpl4j.model.client.common.LedgerIndex;
import org.xrpl.xrpl4j.model.flags.Flags;
import org.xrpl.xrpl4j.model.transactions.Address;
import org.xrpl.xrpl4j.model.transactions.Hash256;
import org.xrpl.xrpl4j.model.transactions.MpTokenIssuanceId;
import org.xrpl.xrpl4j.model.transactions.NfTokenId;

class MetaDirectoryNodeObjectTest extends AbstractJsonTest {

  @Test
  void testOwnerDirectory() throws JsonProcessingException, JSONException {
    MetaDirectoryNodeObject object = ImmutableMetaDirectoryNodeObject.builder()
      .flags(Flags.UNSET)
      .owner(Address.of("rLs4G81Z45GbNZgHXWHawuDogzWxAFCKW3"))
      .rootIndex(Hash256.of("2BA630BE21EDA0681F0E98D4441383EE77C77A06851F782EA598B84CDBE04183"))
      .indexNext("1986")
      .indexPrevious("4ed")
      .previousTransactionId(Hash256.of("DC2A71F9BF5481883265496C97E59BC78A53533E45B47CACDF852930B797FB6F"))
      .previousTransactionLedgerSequence(LedgerIndex.of(UnsignedInteger.valueOf(94084606)))
      .build();

    String json = "{" +
      "  \"Flags\": 0," +
      "  \"Owner\": \"rLs4G81Z45GbNZgHXWHawuDogzWxAFCKW3\"," +
      "  \"RootIndex\": \"2BA630BE21EDA0681F0E98D4441383EE77C77A06851F782EA598B84CDBE04183\"," +
      "  \"IndexNext\": \"1986\"," +
      "  \"IndexPrevious\": \"4ed\"," +
      "  \"PreviousTxnID\": \"DC2A71F9BF5481883265496C97E59BC78A53533E45B47CACDF852930B797FB6F\"," +
      "  \"PreviousTxnLgrSeq\": 94084606" +
      "}";

    assertCanSerializeAndDeserialize(object, json, MetaDirectoryNodeObject.class);
  }

  @Test
  void testOfferDirectory() throws JsonProcessingException, JSONException {
    MetaDirectoryNodeObject object = ImmutableMetaDirectoryNodeObject.builder()
      .rootIndex(Hash256.of("B23BBEE223B0C6D59AEC96A709025ABBB64D54F7E82444F35F08AFC64417E2A4"))
      .exchangeRate("5f08afc64417e2a4")
      .takerPaysCurrency("0000000000000000000000000000000000000000")
      .takerPaysIssuer("0000000000000000000000000000000000000000")
      .takerGetsCurrency("0000000000000000000000004254430000000000")
      .takerGetsIssuer("92D705968936C419CE614BF264B5EEB1CEA47FF4")
      .domainId(Hash256.of("A6F76F27D8A327FC48753167EC04A46AA0E382E6F57F32FD12274144D00F1798"))
      .build();

    String json = "{" +
      "  \"RootIndex\": \"B23BBEE223B0C6D59AEC96A709025ABBB64D54F7E82444F35F08AFC64417E2A4\"," +
      "  \"ExchangeRate\": \"5f08afc64417e2a4\"," +
      "  \"TakerPaysCurrency\": \"0000000000000000000000000000000000000000\"," +
      "  \"TakerPaysIssuer\": \"0000000000000000000000000000000000000000\"," +
      "  \"TakerGetsCurrency\": \"0000000000000000000000004254430000000000\"," +
      "  \"TakerGetsIssuer\": \"92D705968936C419CE614BF264B5EEB1CEA47FF4\"," +
      "  \"DomainID\": \"A6F76F27D8A327FC48753167EC04A46AA0E382E6F57F32FD12274144D00F1798\"" +
      "}";

    assertCanSerializeAndDeserialize(object, json, MetaDirectoryNodeObject.class);
  }

  @Test
  void testMptOfferDirectory() throws JsonProcessingException, JSONException {
    MetaDirectoryNodeObject object = ImmutableMetaDirectoryNodeObject.builder()
      .takerPaysMpt(MpTokenIssuanceId.of("00000002430427B80BD2D09D36B70B969E12801065F22308"))
      .takerGetsMpt(MpTokenIssuanceId.of("00000003430427B80BD2D09D36B70B969E12801065F22308"))
      .build();

    String json = "{" +
      "  \"TakerPaysMPT\": \"00000002430427B80BD2D09D36B70B969E12801065F22308\"," +
      "  \"TakerGetsMPT\": \"00000003430427B80BD2D09D36B70B969E12801065F22308\"" +
      "}";

    assertCanSerializeAndDeserialize(object, json, MetaDirectoryNodeObject.class);
  }

  @Test
  void testNfTokenOfferDirectory() throws JsonProcessingException, JSONException {
    MetaDirectoryNodeObject object = ImmutableMetaDirectoryNodeObject.builder()
      .flags(Flags.of(2))
      .rootIndex(Hash256.of("2BA630BE21EDA0681F0E98D4441383EE77C77A06851F782EA598B84CDBE04183"))
      .nfTokenId(NfTokenId.of("00081B588E1E23D11342620BA02458BD303C7F2581DFECDED8AEC0EE00000504"))
      .build();

    String json = "{" +
      "  \"Flags\": 2," +
      "  \"RootIndex\": \"2BA630BE21EDA0681F0E98D4441383EE77C77A06851F782EA598B84CDBE04183\"," +
      "  \"NFTokenID\": \"00081B588E1E23D11342620BA02458BD303C7F2581DFECDED8AEC0EE00000504\"" +
      "}";

    assertCanSerializeAndDeserialize(object, json, MetaDirectoryNodeObject.class);
  }
}
