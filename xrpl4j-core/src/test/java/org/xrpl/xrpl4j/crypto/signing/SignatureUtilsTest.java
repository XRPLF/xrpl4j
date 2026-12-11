package org.xrpl.xrpl4j.crypto.signing;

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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;
import static org.mockito.MockitoAnnotations.openMocks;

import com.fasterxml.jackson.core.JsonLocation;
import com.fasterxml.jackson.core.JsonParseException;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.common.base.Strings;
import com.google.common.collect.Lists;
import com.google.common.primitives.UnsignedInteger;
import com.google.common.primitives.UnsignedLong;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.xrpl.xrpl4j.codec.addresses.UnsignedByteArray;
import org.xrpl.xrpl4j.codec.binary.XrplBinaryCodec;
import org.xrpl.xrpl4j.crypto.keys.KeyPair;
import org.xrpl.xrpl4j.crypto.keys.Passphrase;
import org.xrpl.xrpl4j.crypto.keys.PublicKey;
import org.xrpl.xrpl4j.crypto.keys.Seed;
import org.xrpl.xrpl4j.model.AddressConstants;
import org.xrpl.xrpl4j.model.client.channels.UnsignedClaim;
import org.xrpl.xrpl4j.model.flags.AccountSetTransactionFlags;
import org.xrpl.xrpl4j.model.flags.AmmDepositFlags;
import org.xrpl.xrpl4j.model.flags.AmmWithdrawFlags;
import org.xrpl.xrpl4j.model.flags.BatchFlags;
import org.xrpl.xrpl4j.model.flags.MpTokenIssuanceSetFlags;
import org.xrpl.xrpl4j.model.flags.PaymentFlags;
import org.xrpl.xrpl4j.model.flags.TransactionFlags;
import org.xrpl.xrpl4j.model.ledger.AttestationClaim;
import org.xrpl.xrpl4j.model.ledger.AttestationCreateAccount;
import org.xrpl.xrpl4j.model.ledger.AuthAccount;
import org.xrpl.xrpl4j.model.ledger.AuthAccountWrapper;
import org.xrpl.xrpl4j.model.ledger.IouIssue;
import org.xrpl.xrpl4j.model.ledger.Issue;
import org.xrpl.xrpl4j.model.ledger.MptIssue;
import org.xrpl.xrpl4j.model.transactions.AccountDelete;
import org.xrpl.xrpl4j.model.transactions.AccountSet;
import org.xrpl.xrpl4j.model.transactions.Address;
import org.xrpl.xrpl4j.model.transactions.AmmBid;
import org.xrpl.xrpl4j.model.transactions.AmmClawback;
import org.xrpl.xrpl4j.model.transactions.AmmCreate;
import org.xrpl.xrpl4j.model.transactions.AmmDelete;
import org.xrpl.xrpl4j.model.transactions.AmmDeposit;
import org.xrpl.xrpl4j.model.transactions.AmmVote;
import org.xrpl.xrpl4j.model.transactions.AmmWithdraw;
import org.xrpl.xrpl4j.model.transactions.Amount;
import org.xrpl.xrpl4j.model.transactions.Batch;
import org.xrpl.xrpl4j.model.transactions.BatchSigner;
import org.xrpl.xrpl4j.model.transactions.BatchSignerWrapper;
import org.xrpl.xrpl4j.model.transactions.CheckCancel;
import org.xrpl.xrpl4j.model.transactions.CheckCash;
import org.xrpl.xrpl4j.model.transactions.CheckCreate;
import org.xrpl.xrpl4j.model.transactions.Clawback;
import org.xrpl.xrpl4j.model.transactions.Credential;
import org.xrpl.xrpl4j.model.transactions.CredentialAccept;
import org.xrpl.xrpl4j.model.transactions.CredentialCreate;
import org.xrpl.xrpl4j.model.transactions.CredentialDelete;
import org.xrpl.xrpl4j.model.transactions.CredentialType;
import org.xrpl.xrpl4j.model.transactions.CredentialUri;
import org.xrpl.xrpl4j.model.transactions.CredentialWrapper;
import org.xrpl.xrpl4j.model.transactions.DelegateSet;
import org.xrpl.xrpl4j.model.transactions.DepositPreAuth;
import org.xrpl.xrpl4j.model.transactions.DidDelete;
import org.xrpl.xrpl4j.model.transactions.DidSet;
import org.xrpl.xrpl4j.model.transactions.EscrowCancel;
import org.xrpl.xrpl4j.model.transactions.EscrowCreate;
import org.xrpl.xrpl4j.model.transactions.EscrowFinish;
import org.xrpl.xrpl4j.model.transactions.Hash256;
import org.xrpl.xrpl4j.model.transactions.ImmutableBatch.Builder;
import org.xrpl.xrpl4j.model.transactions.ImmutablePayment;
import org.xrpl.xrpl4j.model.transactions.ImmutableXChainBridge;
import org.xrpl.xrpl4j.model.transactions.IssuedCurrencyAmount;
import org.xrpl.xrpl4j.model.transactions.LoanSet;
import org.xrpl.xrpl4j.model.transactions.MpTokenAuthorize;
import org.xrpl.xrpl4j.model.transactions.MpTokenIssuanceCreate;
import org.xrpl.xrpl4j.model.transactions.MpTokenIssuanceDestroy;
import org.xrpl.xrpl4j.model.transactions.MpTokenIssuanceId;
import org.xrpl.xrpl4j.model.transactions.MpTokenIssuanceSet;
import org.xrpl.xrpl4j.model.transactions.MptCurrencyAmount;
import org.xrpl.xrpl4j.model.transactions.NfTokenAcceptOffer;
import org.xrpl.xrpl4j.model.transactions.NfTokenBurn;
import org.xrpl.xrpl4j.model.transactions.NfTokenCancelOffer;
import org.xrpl.xrpl4j.model.transactions.NfTokenCreateOffer;
import org.xrpl.xrpl4j.model.transactions.NfTokenId;
import org.xrpl.xrpl4j.model.transactions.NfTokenMint;
import org.xrpl.xrpl4j.model.transactions.NfTokenModify;
import org.xrpl.xrpl4j.model.transactions.OfferCancel;
import org.xrpl.xrpl4j.model.transactions.OfferCreate;
import org.xrpl.xrpl4j.model.transactions.OracleDelete;
import org.xrpl.xrpl4j.model.transactions.OracleDocumentId;
import org.xrpl.xrpl4j.model.transactions.OracleSet;
import org.xrpl.xrpl4j.model.transactions.Payment;
import org.xrpl.xrpl4j.model.transactions.PaymentChannelClaim;
import org.xrpl.xrpl4j.model.transactions.PaymentChannelCreate;
import org.xrpl.xrpl4j.model.transactions.PaymentChannelFund;
import org.xrpl.xrpl4j.model.transactions.PermissionedDomainDelete;
import org.xrpl.xrpl4j.model.transactions.PermissionedDomainSet;
import org.xrpl.xrpl4j.model.transactions.RawTransactionWrapper;
import org.xrpl.xrpl4j.model.transactions.SetRegularKey;
import org.xrpl.xrpl4j.model.transactions.SignerListSet;
import org.xrpl.xrpl4j.model.transactions.SignerWrapper;
import org.xrpl.xrpl4j.model.transactions.TicketCreate;
import org.xrpl.xrpl4j.model.transactions.TradingFee;
import org.xrpl.xrpl4j.model.transactions.Transaction;
import org.xrpl.xrpl4j.model.transactions.TrustSet;
import org.xrpl.xrpl4j.model.transactions.VaultClawback;
import org.xrpl.xrpl4j.model.transactions.VaultCreate;
import org.xrpl.xrpl4j.model.transactions.VaultData;
import org.xrpl.xrpl4j.model.transactions.VaultDelete;
import org.xrpl.xrpl4j.model.transactions.VaultDeposit;
import org.xrpl.xrpl4j.model.transactions.VaultSet;
import org.xrpl.xrpl4j.model.transactions.VaultWithdraw;
import org.xrpl.xrpl4j.model.transactions.XChainAccountCreateCommit;
import org.xrpl.xrpl4j.model.transactions.XChainAddAccountCreateAttestation;
import org.xrpl.xrpl4j.model.transactions.XChainAddClaimAttestation;
import org.xrpl.xrpl4j.model.transactions.XChainBridge;
import org.xrpl.xrpl4j.model.transactions.XChainClaim;
import org.xrpl.xrpl4j.model.transactions.XChainClaimId;
import org.xrpl.xrpl4j.model.transactions.XChainCommit;
import org.xrpl.xrpl4j.model.transactions.XChainCount;
import org.xrpl.xrpl4j.model.transactions.XChainCreateBridge;
import org.xrpl.xrpl4j.model.transactions.XChainCreateClaimId;
import org.xrpl.xrpl4j.model.transactions.XChainModifyBridge;
import org.xrpl.xrpl4j.model.transactions.XrpCurrencyAmount;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * Unit tests for {@link SignatureUtils}.
 */
public class SignatureUtilsTest {

  private static final String HEX_PUBLIC_KEY = "027535A4E90B2189CF9885563F45C4F454B3BFAB21930089C3878A9427B4D648D9";
  public static final ImmutableXChainBridge XCHAIN_BRIDGE = XChainBridge.builder()
    .lockingChainDoor(Address.of("rMAXACCrp3Y8PpswXcg3bKggHX76V3F8M4")).lockingChainIssue(Issue.XRP)
    .issuingChainDoor(Address.of("rHb9CJAWyB4rj91VRWn96DkukG4bwdtyTh"))
    .issuingChainIssue(
      IouIssue.builder().currency("TST").issuer(Address.of("rHb9CJAWyB4rj91VRWn96DkukG4bwdtyTh")).build()
    )
    .build();

  PublicKey sourcePublicKey;

  @Mock
  Transaction transactionMock;

  @Mock
  Signature signatureMock;

  @Mock
  SignerWrapper signer1;

  @Mock
  SignerWrapper signer2;

  @Mock
  ObjectMapper objectMapperMock;

  @Mock
  XrplBinaryCodec xrplBinaryCodecMock;

  SignatureUtils signatureUtils;

  KeyPair signer1KeyPair;
  KeyPair signer2KeyPair;

  @BeforeEach
  public void setUp() throws JsonProcessingException {
    openMocks(this);

    this.sourcePublicKey = PublicKey.fromBase16EncodedPublicKey(HEX_PUBLIC_KEY);

    when(objectMapperMock.writeValueAsString(any())).thenReturn("{foo}"); // <-- Unused JSON value.
    when(xrplBinaryCodecMock.encodeForSigning(anyString())).thenReturn("ED");
    when(xrplBinaryCodecMock.encodeForMultiSigning(any(), anyString())).thenReturn("ED");
    when(xrplBinaryCodecMock.encode(anyString())).thenReturn("0123456789"); // <-- Unused HEX value.
    this.signatureUtils = new SignatureUtils(objectMapperMock, xrplBinaryCodecMock);

    this.signer1KeyPair = Seed.secp256k1Seed().deriveKeyPair();
    this.signer2KeyPair = Seed.secp256k1Seed().deriveKeyPair();
  }

  @Test
  void constructorWithNullObjectMapper() {
    assertThrows(NullPointerException.class, () -> new SignatureUtils(null, XrplBinaryCodec.getInstance()));
  }

  @Test
  void constructorWithNullBinaryCodec() {
    assertThrows(NullPointerException.class, () -> new SignatureUtils(new ObjectMapper(), null));
  }

  // ////////////////
  // toSignableBytes (Transaction)
  // ////////////////

  @Test
  public void toSignableBytesWithNullTransaction() {
    assertThrows(NullPointerException.class, () -> signatureUtils.toSignableBytes((Transaction) null));
  }

  @Test
  public void toMultiSignableBytesWithNullTransaction() {
    assertThrows(NullPointerException.class,
      () -> signatureUtils.toMultiSignableBytes(null, sourcePublicKey.deriveAddress()));
  }

  @Test
  public void toMultiSignableBytesWithNullSignerAddress() {
    assertThrows(NullPointerException.class, () -> signatureUtils.toMultiSignableBytes(transactionMock, null));
  }

  @Test
  public void toSignableBytesWithJsonException() throws JsonProcessingException {
    doThrow(new JsonParseException(mock(JsonParser.class), "", mock(JsonLocation.class))).when(objectMapperMock)
      .writeValueAsString(any());
    assertThrows(RuntimeException.class, () -> signatureUtils.toSignableBytes(transactionMock));
  }

  @Test
  public void toMutliSignableBytesWithJsonException() throws JsonProcessingException {
    doThrow(new JsonParseException(mock(JsonParser.class), "", mock(JsonLocation.class))).when(objectMapperMock)
      .writeValueAsString(any());
    assertThrows(RuntimeException.class,
      () -> signatureUtils.toMultiSignableBytes(transactionMock, mock(Address.class)));
  }

  @Test
  public void toSignableBytes() throws JsonProcessingException {
    UnsignedByteArray actual = signatureUtils.toSignableBytes(transactionMock);
    assertThat(actual.length()).isEqualTo(1);

    verify(objectMapperMock).writeValueAsString(transactionMock);
    verifyNoMoreInteractions(objectMapperMock);
    verify(xrplBinaryCodecMock).encodeForSigning(anyString());
    verifyNoMoreInteractions(xrplBinaryCodecMock);
  }

  // ////////////////
  // toSignableBytes (UnsignedClaim)
  // ////////////////

  @Test
  void unsignedClaimToSignableBytesWhenNull() {
    assertThrows(NullPointerException.class, () -> signatureUtils.toSignableBytes((UnsignedClaim) null));
  }

  @Test
  void unsignedClaimToSignableBytes() throws JsonProcessingException {
    when(xrplBinaryCodecMock.encodeForSigningClaim(any())).thenReturn("ABCD1234");
    UnsignedClaim unsignedClaim = UnsignedClaim.builder().amount(XrpCurrencyAmount.of(UnsignedLong.ONE))
      .channel(Hash256.of("ABCDABCDABCDABCDABCDABCDABCDABCDABCDABCDABCDABCDABCDABCDABCDABCD")).build();
    assertThat(signatureUtils.toSignableBytes(unsignedClaim).hexValue()).isEqualTo("ABCD1234");

    verify(objectMapperMock).writeValueAsString(any());
    verifyNoMoreInteractions(objectMapperMock);
    verify(xrplBinaryCodecMock).encodeForSigningClaim(any());
    verifyNoMoreInteractions(xrplBinaryCodecMock);
  }

  @Test
  public void unsignedClaimToSignableBytesWithJsonException() throws JsonProcessingException {
    UnsignedClaim unsignedClaim = UnsignedClaim.builder().amount(XrpCurrencyAmount.of(UnsignedLong.ONE))
      .channel(Hash256.of("ABCDABCDABCDABCDABCDABCDABCDABCDABCDABCDABCDABCDABCDABCDABCDABCD")).build();
    doThrow(new JsonParseException(mock(JsonParser.class), "", mock(JsonLocation.class))).when(objectMapperMock)
      .writeValueAsString(unsignedClaim);
    assertThrows(RuntimeException.class, () -> signatureUtils.toSignableBytes(unsignedClaim));
  }

  @Test
  void unsignedClaimToSignableBytesActual() {
    UnsignedClaim unsignedClaim = UnsignedClaim.builder().amount(XrpCurrencyAmount.of(UnsignedLong.ONE))
      .channel(Hash256.of("ABCDABCDABCDABCDABCDABCDABCDABCDABCDABCDABCDABCDABCDABCDABCDABCD")).build();
    assertThat(SignatureUtils.getInstance().toSignableBytes(unsignedClaim).hexValue()).isEqualTo(
      "434C4D00ABCDABCDABCDABCDABCDABCDABCDABCDABCDABCDABCDABCDABCDABCDABCDABCD0000000000000001");
  }

  // ////////////////
  // toSignableBytes (AttestationClaim)
  // ////////////////

  @Test
  void attestationClaimToSignableBytesWhenNull() {
    assertThrows(NullPointerException.class, () -> signatureUtils.toSignableBytes((AttestationClaim) null));
  }

  @Test
  void attestationClaimToSignableBytes() throws JsonProcessingException {
    when(xrplBinaryCodecMock.encode(any())).thenReturn("ABCD1234");
    final AttestationClaim unsignedAttestation = AttestationClaim.builder().xChainBridge(
        XChainBridge.builder().lockingChainDoor(AddressConstants.GENESIS_ACCOUNT).lockingChainIssue(Issue.XRP)
          .issuingChainDoor(AddressConstants.GENESIS_ACCOUNT).issuingChainIssue(Issue.XRP).build())
      .otherChainSource(AddressConstants.GENESIS_ACCOUNT).amount(XrpCurrencyAmount.ofDrops(10))
      .attestationRewardAccount(AddressConstants.GENESIS_ACCOUNT).wasLockingChainSend(true)
      .xChainClaimId(XChainClaimId.of(UnsignedLong.ONE)).destination(AddressConstants.GENESIS_ACCOUNT).build();
    assertThat(signatureUtils.toSignableBytes(unsignedAttestation).hexValue()).isEqualTo("ABCD1234");

    verify(objectMapperMock).writeValueAsString(any());
    verifyNoMoreInteractions(objectMapperMock);
    verify(xrplBinaryCodecMock).encode(any());
    verifyNoMoreInteractions(xrplBinaryCodecMock);
  }

  @Test
  public void attestationClaimToSignableBytesWithJsonException() throws JsonProcessingException {
    final AttestationClaim unsignedAttestation = AttestationClaim.builder().xChainBridge(
        XChainBridge.builder().lockingChainDoor(AddressConstants.GENESIS_ACCOUNT).lockingChainIssue(Issue.XRP)
          .issuingChainDoor(AddressConstants.GENESIS_ACCOUNT).issuingChainIssue(Issue.XRP).build())
      .otherChainSource(AddressConstants.GENESIS_ACCOUNT).amount(XrpCurrencyAmount.ofDrops(10))
      .attestationRewardAccount(AddressConstants.GENESIS_ACCOUNT).wasLockingChainSend(true)
      .xChainClaimId(XChainClaimId.of(UnsignedLong.ONE)).destination(AddressConstants.GENESIS_ACCOUNT).build();
    doThrow(new JsonParseException(mock(JsonParser.class), "", mock(JsonLocation.class))).when(objectMapperMock)
      .writeValueAsString(unsignedAttestation);
    assertThrows(RuntimeException.class, () -> signatureUtils.toSignableBytes(unsignedAttestation));
  }

  @Test
  void attestationClaimToSignableBytesActual() {
    final AttestationClaim unsignedAttestation = AttestationClaim.builder().xChainBridge(
        XChainBridge.builder().lockingChainDoor(AddressConstants.GENESIS_ACCOUNT).lockingChainIssue(Issue.XRP)
          .issuingChainDoor(AddressConstants.GENESIS_ACCOUNT).issuingChainIssue(Issue.XRP).build())
      .otherChainSource(AddressConstants.GENESIS_ACCOUNT).amount(XrpCurrencyAmount.ofDrops(10))
      .attestationRewardAccount(AddressConstants.GENESIS_ACCOUNT).wasLockingChainSend(true)
      .xChainClaimId(XChainClaimId.of(UnsignedLong.ONE)).destination(AddressConstants.GENESIS_ACCOUNT).build();
    assertThat(SignatureUtils.getInstance().toSignableBytes(unsignedAttestation).hexValue()).isEqualTo(
      "3014000000000000000161400000000000000A8314B5F762798A53D543A014CAF8B297CFF8F2F937E" +
        "8801214B5F762798A53D543A014CAF8B297CFF8F2F937E8801514B5F762798A53D543A014CAF8B297CFF8F2F937E8001013" +
        "01011914B5F762798A53D543A014CAF8B297CFF8F2F937E8000000000000000000000000000000000000000014B5F762798" +
        "A53D543A014CAF8B297CFF8F2F937E80000000000000000000000000000000000000000");
  }

  // ////////////////
  // toSignableBytes (AttestationCreateAccount)
  // ////////////////

  @Test
  void attestationCreateAccountToSignableBytesWhenNull() {
    assertThrows(NullPointerException.class, () -> signatureUtils.toSignableBytes((AttestationCreateAccount) null));
  }

  @Test
  void attestationCreateToSignableBytes() throws JsonProcessingException {
    when(xrplBinaryCodecMock.encode(any())).thenReturn("ABCD1234");
    final AttestationCreateAccount unsignedAttestation = AttestationCreateAccount.builder().xChainBridge(
        XChainBridge.builder().lockingChainDoor(AddressConstants.GENESIS_ACCOUNT).lockingChainIssue(Issue.XRP)
          .issuingChainDoor(AddressConstants.GENESIS_ACCOUNT).issuingChainIssue(Issue.XRP).build())
      .otherChainSource(AddressConstants.GENESIS_ACCOUNT).amount(XrpCurrencyAmount.ofDrops(10))
      .attestationRewardAccount(AddressConstants.GENESIS_ACCOUNT).wasLockingChainSend(true)
      .destination(AddressConstants.GENESIS_ACCOUNT).xChainAccountCreateCount(XChainCount.of(UnsignedLong.ONE))
      .signatureReward(XrpCurrencyAmount.ofDrops(200)).build();

    assertThat(signatureUtils.toSignableBytes(unsignedAttestation).hexValue()).isEqualTo("ABCD1234");

    verify(objectMapperMock).writeValueAsString(any());
    verifyNoMoreInteractions(objectMapperMock);
    verify(xrplBinaryCodecMock).encode(any());
    verifyNoMoreInteractions(xrplBinaryCodecMock);
  }

  @Test
  public void attestationCreateToSignableBytesWithJsonException() throws JsonProcessingException {
    final AttestationCreateAccount unsignedAttestation = AttestationCreateAccount.builder().xChainBridge(
        XChainBridge.builder().lockingChainDoor(AddressConstants.GENESIS_ACCOUNT).lockingChainIssue(Issue.XRP)
          .issuingChainDoor(AddressConstants.GENESIS_ACCOUNT).issuingChainIssue(Issue.XRP).build())
      .otherChainSource(AddressConstants.GENESIS_ACCOUNT).amount(XrpCurrencyAmount.ofDrops(10))
      .attestationRewardAccount(AddressConstants.GENESIS_ACCOUNT).wasLockingChainSend(true)
      .destination(AddressConstants.GENESIS_ACCOUNT).xChainAccountCreateCount(XChainCount.of(UnsignedLong.ONE))
      .signatureReward(XrpCurrencyAmount.ofDrops(200)).build();

    doThrow(new JsonParseException(mock(JsonParser.class), "", mock(JsonLocation.class))).when(objectMapperMock)
      .writeValueAsString(unsignedAttestation);
    assertThrows(RuntimeException.class, () -> signatureUtils.toSignableBytes(unsignedAttestation));
  }

  @Test
  void attestationCreateToSignableBytesActual() {
    final AttestationCreateAccount unsignedAttestation = AttestationCreateAccount.builder().xChainBridge(
        XChainBridge.builder().lockingChainDoor(AddressConstants.GENESIS_ACCOUNT).lockingChainIssue(Issue.XRP)
          .issuingChainDoor(AddressConstants.GENESIS_ACCOUNT).issuingChainIssue(Issue.XRP).build())
      .otherChainSource(AddressConstants.GENESIS_ACCOUNT).amount(XrpCurrencyAmount.ofDrops(10))
      .attestationRewardAccount(AddressConstants.GENESIS_ACCOUNT).wasLockingChainSend(true)
      .destination(AddressConstants.GENESIS_ACCOUNT).xChainAccountCreateCount(XChainCount.of(UnsignedLong.ONE))
      .signatureReward(XrpCurrencyAmount.ofDrops(200)).build();

    assertThat(SignatureUtils.getInstance().toSignableBytes(unsignedAttestation).hexValue()).isEqualTo(
      "3015000000000000000161400000000000000A601D40000000000000C88314B5F762798A53D543A014C" +
        "AF8B297CFF8F2F937E8801214B5F762798A53D543A014CAF8B297CFF8F2F937E8801514B5F762798A53D543A014CAF8B297CF" +
        "F8F2F937E800101301011914B5F762798A53D543A014CAF8B297CFF8F2F937E80000000000000000000000000000000000000" +
        "00014B5F762798A53D543A014CAF8B297CFF8F2F937E80000000000000000000000000000000000000000");
  }

  // ////////////////
  // toSignableBytes (Batch)
  // ////////////////

  @Test
  void batchToSignableBytesWhenNull() {
    assertThrows(NullPointerException.class, () -> signatureUtils.toSignableBytes((Batch) null));
  }

  @Test
  void batchToSignableBytes() throws JsonProcessingException {
    Payment payment1 = createPayment1();
    Payment payment2 = createPayment2();

    Batch batch = createBatchTransaction(payment1, payment2);
    Address batchSignerAddress = sourcePublicKey.deriveAddress();

    when(xrplBinaryCodecMock.encodeForBatchInnerSigning(any(Batch.class), any(Address.class))).thenReturn(
      UnsignedByteArray.fromHex("ABCD1234"));

    when(xrplBinaryCodecMock.encodeForSigning(anyString())).thenReturn("4321DCBA");

    UnsignedByteArray innerBytes = signatureUtils.toSignableInnerBytes(batch, batchSignerAddress);
    assertThat(innerBytes.hexValue()).isEqualTo("ABCD1234");

    UnsignedByteArray outerBytes = signatureUtils.toSignableBytes(batch);
    assertThat(outerBytes.hexValue()).isEqualTo("4321DCBA");

    verify(xrplBinaryCodecMock).encodeForBatchInnerSigning(batch, batchSignerAddress);
    verify(xrplBinaryCodecMock).encodeForSigning(anyString());
    verifyNoMoreInteractions(xrplBinaryCodecMock);
    verify(objectMapperMock).writeValueAsString(batch);
    verifyNoMoreInteractions(objectMapperMock);
  }

  @Test
  void batchToSignableBytesWithRuntimeException() {
    Payment payment1 = createPayment1();
    Payment payment2 = createPayment2();

    Batch batch = createBatchTransaction(payment1, payment2);
    Address batchSignerAddress = sourcePublicKey.deriveAddress();
    final Address nestedSignerAddress = Address.of("rDgZZ3wyprx4ZqrGQUkquE9Fs2Xs8XBcdw");

    when(xrplBinaryCodecMock.encodeForBatchInnerSigning(any(Batch.class), any(Address.class))).thenThrow(
      new RuntimeException("codec error"));
    assertThrows(RuntimeException.class, () -> signatureUtils.toSignableInnerBytes(batch, batchSignerAddress));

    when(xrplBinaryCodecMock.encodeForBatchInnerMultiSigning(any(Batch.class), any(Address.class), any(Address.class)))
      .thenThrow(new RuntimeException("codec error"));
    assertThrows(RuntimeException.class,
      () -> signatureUtils.toMultiSignableInnerBytes(batch, batchSignerAddress, nestedSignerAddress));
  }

  @Test
  void toSignableInnerBytesWithNullBatch() {
    assertThrows(NullPointerException.class,
      () -> signatureUtils.toSignableInnerBytes((Batch) null, sourcePublicKey.deriveAddress()));
  }

  @Test
  void toSignableInnerBytesWithNullBatchSignerAddress() {
    Batch batch = createBatchTransaction(createPayment1(), createPayment2());
    assertThrows(NullPointerException.class, () -> signatureUtils.toSignableInnerBytes(batch, null));
  }

  @Test
  void toMultiSignableInnerBytesWithNullBatch() {
    Address nestedSignerAddress = sourcePublicKey.deriveAddress();
    assertThrows(NullPointerException.class,
      () -> signatureUtils.toMultiSignableInnerBytes(null, sourcePublicKey.deriveAddress(), nestedSignerAddress));
  }

  @Test
  void toMultiSignableInnerBytesWithNullBatchSignerAddress() {
    Batch batch = createBatchTransaction(createPayment1(), createPayment2());
    Address nestedSignerAddress = sourcePublicKey.deriveAddress();
    assertThrows(NullPointerException.class,
      () -> signatureUtils.toMultiSignableInnerBytes(batch, null, nestedSignerAddress));
  }

  @Test
  void toMultiSignableInnerBytesWithNullNestedSignerAddress() {
    Batch batch = createBatchTransaction(createPayment1(), createPayment2());
    assertThrows(NullPointerException.class,
      () -> signatureUtils.toMultiSignableInnerBytes(batch, sourcePublicKey.deriveAddress(), null));
  }

  @Test
  void batchToMultiSignableInnerBytes() throws JsonProcessingException {
    Payment payment1 = createPayment1();
    Payment payment2 = createPayment2();

    Batch batch = createBatchTransaction(payment1, payment2);
    Address batchSignerAddress = sourcePublicKey.deriveAddress();
    Address nestedSignerAddress = Address.of("rDgZZ3wyprx4ZqrGQUkquE9Fs2Xs8XBcdw");

    when(xrplBinaryCodecMock.encodeForBatchInnerMultiSigning(
      any(Batch.class), any(Address.class), any(Address.class))).thenReturn(
      UnsignedByteArray.fromHex("DEADBEEF"));

    UnsignedByteArray innerBytes = signatureUtils.toMultiSignableInnerBytes(batch, batchSignerAddress,
      nestedSignerAddress);
    assertThat(innerBytes.hexValue()).isEqualTo("DEADBEEF");

    verify(xrplBinaryCodecMock).encodeForBatchInnerMultiSigning(batch, batchSignerAddress, nestedSignerAddress);
    verifyNoMoreInteractions(xrplBinaryCodecMock);
  }

  // ////////////////
  // Actual encoding tests (using SignatureUtils.getInstance())
  // ////////////////

  @Test
  void toSignableBytesActual() {
    Payment payment = createPayment1();
    UnsignedByteArray bytes = SignatureUtils.getInstance().toSignableBytes(payment);
    assertThat(bytes).isNotNull();
    assertThat(bytes.hexValue()).isNotEmpty();
  }

  @Test
  void toMultiSignableBytesActual() {
    Payment payment = createPayment1();
    UnsignedByteArray bytes = SignatureUtils.getInstance()
      .toMultiSignableBytes(payment, sourcePublicKey.deriveAddress());
    assertThat(bytes).isNotNull();
    assertThat(bytes.hexValue()).isNotEmpty();
  }

  @Test
  void batchToSignableInnerBytesActual() {
    Batch batch = createBatchTransaction(createPayment1(), createPayment2());
    UnsignedByteArray bytes = SignatureUtils.getInstance().toSignableInnerBytes(batch,
      sourcePublicKey.deriveAddress());
    assertThat(bytes).isNotNull();
    assertThat(bytes.hexValue()).isNotEmpty();
  }

  @Test
  void batchToMultiSignableInnerBytesActual() {
    Batch batch = createBatchTransaction(createPayment1(), createPayment2());
    Address batchSignerAddress = sourcePublicKey.deriveAddress();
    Address nestedSignerAddress = Address.of("rDgZZ3wyprx4ZqrGQUkquE9Fs2Xs8XBcdw");
    UnsignedByteArray bytes = SignatureUtils.getInstance()
      .toMultiSignableInnerBytes(batch, batchSignerAddress, nestedSignerAddress);
    assertThat(bytes).isNotNull();
    assertThat(bytes.hexValue()).isNotEmpty();
  }

  // ////////////////
  // toCounterpartySignableBytes (LoanSet)
  // ////////////////

  @Test
  void toCounterpartySignableBytesWithNullTransaction() {
    assertThrows(NullPointerException.class, () -> signatureUtils.toCounterpartySignableBytes(null));
  }

  @Test
  void toCounterpartySignableBytes() throws JsonProcessingException {
    LoanSet loanSet = createLoanSet();

    when(xrplBinaryCodecMock.encodeForSigningCounterparty(anyString())).thenReturn("CAFE1234");

    UnsignedByteArray actual = signatureUtils.toCounterpartySignableBytes(loanSet);
    assertThat(actual.hexValue()).isEqualTo("CAFE1234");

    verify(objectMapperMock).writeValueAsString(loanSet);
    verifyNoMoreInteractions(objectMapperMock);
    verify(xrplBinaryCodecMock).encodeForSigningCounterparty(anyString());
    verifyNoMoreInteractions(xrplBinaryCodecMock);
  }

  @Test
  void toCounterpartySignableBytesWithJsonException() throws JsonProcessingException {
    LoanSet loanSet = createLoanSet();
    doThrow(new JsonParseException(mock(JsonParser.class), "", mock(JsonLocation.class)))
      .when(objectMapperMock).writeValueAsString(loanSet);
    assertThrows(RuntimeException.class, () -> signatureUtils.toCounterpartySignableBytes(loanSet));
  }

  // ////////////////
  // toSponsorSignableBytes (Transaction)
  // ////////////////

  @Test
  void toSponsorSignableBytesWithNullTransaction() {
    assertThrows(NullPointerException.class, () -> signatureUtils.toSponsorSignableBytes(null));
  }

  @Test
  void toSponsorSignableBytes() throws JsonProcessingException {
    Payment payment = createPayment1();

    when(xrplBinaryCodecMock.encodeForSigningSponsor(anyString())).thenReturn("CAFE1234");

    UnsignedByteArray actual = signatureUtils.toSponsorSignableBytes(payment);
    assertThat(actual.hexValue()).isEqualTo("CAFE1234");

    verify(objectMapperMock).writeValueAsString(payment);
    verifyNoMoreInteractions(objectMapperMock);
    verify(xrplBinaryCodecMock).encodeForSigningSponsor(anyString());
    verifyNoMoreInteractions(xrplBinaryCodecMock);
  }

  @Test
  void toSponsorSignableBytesWithJsonException() throws JsonProcessingException {
    Payment payment = createPayment1();
    doThrow(new JsonParseException(mock(JsonParser.class), "", mock(JsonLocation.class)))
      .when(objectMapperMock).writeValueAsString(payment);
    assertThrows(RuntimeException.class, () -> signatureUtils.toSponsorSignableBytes(payment));
  }

  // ////////////////
  // toCounterpartyMultiSignableBytes (LoanSet)
  // ////////////////

  @Test
  void toCounterpartyMultiSignableBytesWithNullTransaction() {
    assertThrows(NullPointerException.class,
      () -> signatureUtils.toCounterpartyMultiSignableBytes(null, sourcePublicKey.deriveAddress()));
  }

  @Test
  void toCounterpartyMultiSignableBytesWithNullAddress() {
    LoanSet loanSet = createLoanSet();
    assertThrows(NullPointerException.class, () -> signatureUtils.toCounterpartyMultiSignableBytes(loanSet, null));
  }

  @Test
  void toCounterpartyMultiSignableBytes() throws JsonProcessingException {
    LoanSet loanSet = createLoanSet();

    when(xrplBinaryCodecMock.encodeForMultiSigningCounterparty(anyString(), anyString())).thenReturn("CAFE1234");

    UnsignedByteArray actual = signatureUtils.toCounterpartyMultiSignableBytes(
      loanSet, sourcePublicKey.deriveAddress()
    );
    assertThat(actual.hexValue()).isEqualTo("CAFE1234");

    verify(objectMapperMock).writeValueAsString(loanSet);
    verifyNoMoreInteractions(objectMapperMock);
    verify(xrplBinaryCodecMock).encodeForMultiSigningCounterparty(anyString(), anyString());
    verifyNoMoreInteractions(xrplBinaryCodecMock);
  }

  @Test
  void toCounterpartyMultiSignableBytesWithJsonException() throws JsonProcessingException {
    LoanSet loanSet = createLoanSet();
    doThrow(new JsonParseException(mock(JsonParser.class), "", mock(JsonLocation.class)))
      .when(objectMapperMock).writeValueAsString(loanSet);
    assertThrows(RuntimeException.class,
      () -> signatureUtils.toCounterpartyMultiSignableBytes(loanSet, sourcePublicKey.deriveAddress()));
  }

  @Test
  void toCounterpartyMultiSignableBytesActual() {
    LoanSet loanSet = createLoanSet();
    Address signerAddress = sourcePublicKey.deriveAddress();

    UnsignedByteArray counterpartyBytes = SignatureUtils.getInstance()
      .toCounterpartyMultiSignableBytes(loanSet, signerAddress);
    assertThat(counterpartyBytes).isNotNull();
    assertThat(counterpartyBytes.hexValue()).isNotEmpty();

    // Should differ from normal multiSignableBytes because SigningPubKey is preserved
    UnsignedByteArray normalMultiSignBytes = SignatureUtils.getInstance()
      .toMultiSignableBytes(loanSet, signerAddress);
    assertThat(counterpartyBytes.hexValue()).isNotEqualTo(normalMultiSignBytes.hexValue());
  }

  // ////////////////
  // toSponsorMultiSignableBytes (Transaction)
  // ////////////////

  @Test
  void toSponsorMultiSignableBytesWithNullTransaction() {
    assertThrows(NullPointerException.class,
      () -> signatureUtils.toSponsorMultiSignableBytes(null, sourcePublicKey.deriveAddress()));
  }

  @Test
  void toSponsorMultiSignableBytesWithNullAddress() {
    Payment payment = createPayment1();
    assertThrows(NullPointerException.class, () -> signatureUtils.toSponsorMultiSignableBytes(payment, null));
  }

  @Test
  void toSponsorMultiSignableBytes() throws JsonProcessingException {
    Payment payment = createPayment1();

    when(xrplBinaryCodecMock.encodeForMultiSigningSponsor(anyString(), anyString())).thenReturn("CAFE1234");

    UnsignedByteArray actual = signatureUtils.toSponsorMultiSignableBytes(
      payment, sourcePublicKey.deriveAddress()
    );
    assertThat(actual.hexValue()).isEqualTo("CAFE1234");

    verify(objectMapperMock).writeValueAsString(payment);
    verifyNoMoreInteractions(objectMapperMock);
    verify(xrplBinaryCodecMock).encodeForMultiSigningSponsor(anyString(), anyString());
    verifyNoMoreInteractions(xrplBinaryCodecMock);
  }

  @Test
  void toSponsorMultiSignableBytesWithJsonException() throws JsonProcessingException {
    Payment payment = createPayment1();
    doThrow(new JsonParseException(mock(JsonParser.class), "", mock(JsonLocation.class)))
      .when(objectMapperMock).writeValueAsString(payment);
    assertThrows(RuntimeException.class,
      () -> signatureUtils.toSponsorMultiSignableBytes(payment, sourcePublicKey.deriveAddress()));
  }

  @Test
  void toSponsorMultiSignableBytesActual() {
    // Create a payment with a SigningPubKey set so we can verify
    // that toSponsorMultiSignableBytes preserves it (unlike toMultiSignableBytes)
    Payment paymentWithSigningPubKey = Payment.builder()
      .account(sourcePublicKey.deriveAddress())
      .fee(XrpCurrencyAmount.ofDrops(0))
      .sequence(UnsignedInteger.valueOf(1))
      .amount(XrpCurrencyAmount.ofDrops(1000))
      .destination(Seed.ed25519Seed().deriveKeyPair().publicKey().deriveAddress())
      .signingPublicKey(sourcePublicKey)
      .build();

    Address signerAddress = sourcePublicKey.deriveAddress();

    UnsignedByteArray sponsorBytes = SignatureUtils.getInstance()
      .toSponsorMultiSignableBytes(paymentWithSigningPubKey, signerAddress);
    assertThat(sponsorBytes).isNotNull();
    assertThat(sponsorBytes.hexValue()).isNotEmpty();

    // Should differ from normal multiSignableBytes because SigningPubKey is preserved
    UnsignedByteArray normalMultiSignBytes = SignatureUtils.getInstance()
      .toMultiSignableBytes(paymentWithSigningPubKey, signerAddress);
    assertThat(sponsorBytes.hexValue()).isNotEqualTo(normalMultiSignBytes.hexValue());
  }

  // ////////////////
  // Batch edge cases
  // ////////////////

  @Test
  void batchToSignableBytesWithSingleInnerTransaction() {
    assertThrows(IllegalArgumentException.class, () -> {
      Batch.builder().account(sourcePublicKey.deriveAddress()).fee(XrpCurrencyAmount.ofDrops(10))
        .sequence(UnsignedInteger.valueOf(6)).flags(BatchFlags.ALL_OR_NOTHING)
        .addRawTransactions(RawTransactionWrapper.of(createPayment1())).signingPublicKey(sourcePublicKey).build();
    });
  }

  @Test
  void batchToSignableBytesWithManyWellKnownInnerTransactions() {
    Builder batchBuilder = Batch.builder().account(sourcePublicKey.deriveAddress()).fee(XrpCurrencyAmount.ofDrops(10))
      .sequence(UnsignedInteger.valueOf(6)).flags(BatchFlags.ALL_OR_NOTHING);

    // We use deterministic seeds so that the destination addresses are deterministic, so we can generate the same
    // signature each test-run.
    final List<Seed> deterministicSeeds = IntStream.rangeClosed(1, 8)
      .mapToObj(i -> Seed.ed25519SeedFromPassphrase(Passphrase.of("shh" + i))).collect(Collectors.toList());

    for (int i = 0; i < 8; i++) {
      final Seed seed = deterministicSeeds.get(i);
      batchBuilder.addRawTransactions(RawTransactionWrapper.of(
        createInnerPaymentHelper(seed.deriveKeyPair().publicKey().deriveAddress(),
          seed.deriveKeyPair().publicKey().deriveAddress())));
    }

    Batch batch = batchBuilder.signingPublicKey(sourcePublicKey).build();
    Address batchSignerAddress = sourcePublicKey.deriveAddress();
    UnsignedByteArray bytes = SignatureUtils.getInstance().toSignableInnerBytes(batch, batchSignerAddress);
    assertThat(bytes).isNotNull();
    assertThat(bytes.hexValue()).isNotEmpty();

    // Regression Guard: This value reflects current stable behavior captured from a known-good run. It ensures that
    // future refactors do not inadvertently change the output of this established implementation.
    // Note: the last 40 hex chars are the batchSignerAddress account ID (sourcePublicKey.deriveAddress()).
    assertThat(bytes.hexValue()).isEqualTo(
      "424348008C51B130E125AC3269E279D675691B09E57C7CED0000000600010000000000086AE6957F40DE369AD007F1C7D" +
        "CABE1B80E415857E317990E0116A9381649E91BC05EF8A5DB6C5767176E74B2436782FE806CF27BA5889BE8885964EC53DC5EA4C" +
        "A771E2F9EC90459E4FD192069270CF1CA111CECB2E576BC51EA9BE8DEEF21F68877A84706E711E8929EE53008E7A684BB94FAF40" +
        "38179375DF7DA2800465671E00067040F059E0ED0260A273505948A101188DD35DEABC476A7ED403B5DE587649A49BAAC5A101938" +
        "AB3AF6546C0BBF65AA9EC33EF30E4EF9B5D116568077407E10EFAC96EABBC2ED1A14759617E6881942EC8C137B4974B1D83E07B4" +
        "7C2EB82358840E4B6B237493029D7297933216EA16BC3EDEF3F10478577A1BE98055BE8C51B130E1" +
        "25AC3269E279D675691B09E57C7CED");
  }

  @Test
  void batchToSignableBytesWithManyRandomInnerTransactions() {
    Builder batchBuilder = Batch.builder().account(sourcePublicKey.deriveAddress()).fee(XrpCurrencyAmount.ofDrops(10))
      .sequence(UnsignedInteger.valueOf(6)).flags(BatchFlags.ALL_OR_NOTHING);

    for (int i = 0; i < 8; i++) {
      final Address sourceAddress = Seed.ed25519Seed().deriveKeyPair().publicKey().deriveAddress();
      final Address destinationAddress = Seed.ed25519Seed().deriveKeyPair().publicKey().deriveAddress();
      batchBuilder.addRawTransactions(
        RawTransactionWrapper.of(createInnerPaymentHelper(sourceAddress, destinationAddress)));
    }

    Batch batch = batchBuilder.signingPublicKey(sourcePublicKey).build();
    UnsignedByteArray bytes = SignatureUtils.getInstance().toSignableInnerBytes(batch,
      sourcePublicKey.deriveAddress());
    assertThat(bytes).isNotNull();
    assertThat(bytes.hexValue()).isNotEmpty();
  }

  @Test
  void batchToSignableBytesWithWellKnownMixedTransactionTypes() {
    final Seed deterministicSenderSeed = Seed.ed25519SeedFromPassphrase(Passphrase.of("sender"));
    final Seed deterministicDestinationSeed = Seed.ed25519SeedFromPassphrase(Passphrase.of("destination"));

    final Payment payment = this.createInnerPaymentHelper(
      deterministicSenderSeed.deriveKeyPair().publicKey().deriveAddress(),
      deterministicDestinationSeed.deriveKeyPair().publicKey().deriveAddress());

    final AccountSet accountSet = AccountSet.builder()
      .account(deterministicSenderSeed.deriveKeyPair().publicKey().deriveAddress()).fee(XrpCurrencyAmount.ofDrops(0))
      .sequence(UnsignedInteger.valueOf(3)).flags(AccountSetTransactionFlags.INNER_BATCH_TXN).build();

    final Batch batch = Batch.builder().account(deterministicSenderSeed.deriveKeyPair().publicKey().deriveAddress())
      .fee(XrpCurrencyAmount.ofDrops(10)).sequence(UnsignedInteger.valueOf(6)).flags(BatchFlags.ALL_OR_NOTHING)
      .addRawTransactions(RawTransactionWrapper.of(payment), RawTransactionWrapper.of(accountSet))
      .signingPublicKey(sourcePublicKey).build();

    UnsignedByteArray bytes = SignatureUtils.getInstance().toSignableInnerBytes(batch,
      sourcePublicKey.deriveAddress());

    assertThat(bytes).isNotNull();
    assertThat(bytes.hexValue()).isNotEmpty();
    // Note: the last 40 hex chars are the batchSignerAddress account ID (sourcePublicKey.deriveAddress()).
    assertThat(bytes.hexValue()).isEqualTo(
      "424348006AEFACB89787F7E3B6B3CB68FBDBF9F1658DE8E20000000600010000000000022ECA1C69512AB1846736340F2" +
        "622CF324660B09F3D6C1724B74326E917C7207F2E0010DA9DB4F815BC8743C63D3B9BFC0A1E548B08A624B617A22B1B39112ABB" +
        "8C51B130E125AC3269E279D675691B09E57C7CED");
  }

  @Test
  void batchToSignableBytesWithRandomMixedTransactionTypes() {
    Payment payment = createPayment1();
    AccountSet accountSet = AccountSet.builder().account(Seed.ed25519Seed().deriveKeyPair().publicKey().deriveAddress())
      .fee(XrpCurrencyAmount.ofDrops(0)).sequence(UnsignedInteger.valueOf(3))
      .flags(AccountSetTransactionFlags.INNER_BATCH_TXN).build();

    Batch batch = Batch.builder().account(sourcePublicKey.deriveAddress()).fee(XrpCurrencyAmount.ofDrops(10))
      .sequence(UnsignedInteger.valueOf(6)).flags(BatchFlags.ALL_OR_NOTHING)
      .addRawTransactions(RawTransactionWrapper.of(payment), RawTransactionWrapper.of(accountSet))
      .signingPublicKey(sourcePublicKey).build();
    UnsignedByteArray bytes = SignatureUtils.getInstance().toSignableInnerBytes(
      batch, sourcePublicKey.deriveAddress()
    );
    assertThat(bytes).isNotNull();
    assertThat(bytes.hexValue()).isNotEmpty();
  }

  // ////////////////
  // toMultiSignableBytes
  // ////////////////

  @Test
  public void toMultiSignableBytes() throws JsonProcessingException {
    UnsignedByteArray actual = signatureUtils.toMultiSignableBytes(transactionMock, sourcePublicKey.deriveAddress());
    assertThat(actual.length()).isEqualTo(1);

    verify(objectMapperMock).writeValueAsString(transactionMock);
    verifyNoMoreInteractions(objectMapperMock);
    verify(xrplBinaryCodecMock).encodeForMultiSigning(anyString(), anyString());
    verifyNoMoreInteractions(xrplBinaryCodecMock);
  }

  @Test
  public void toMultiSignableBytesWithJsonException() throws JsonProcessingException {
    doThrow(new JsonParseException(mock(JsonParser.class), "", mock(JsonLocation.class))).when(objectMapperMock)
      .writeValueAsString(any());
    assertThrows(RuntimeException.class,
      () -> signatureUtils.toMultiSignableBytes(transactionMock, sourcePublicKey.deriveAddress()));
  }

  // //////////////////////////
  // addSignatureToTransaction
  // //////////////////////////

  @Test
  public void addSignatureToTransactionWithEmptySigningPublicKey() {
    Payment payment = Payment.builder()
      .account(sourcePublicKey.deriveAddress())
      .fee(XrpCurrencyAmount.ofDrops(UnsignedLong.ONE))
      .sequence(UnsignedInteger.ONE)
      .destination(sourcePublicKey.deriveAddress())
      .amount(XrpCurrencyAmount.ofDrops(12345))
      .signingPublicKey(PublicKey.MULTI_SIGN_PUBLIC_KEY) // <-- The crux of the test
      .build();
    final Signature signature = Signature.builder().value(UnsignedByteArray.of(new byte[0])).build();
    final IllegalArgumentException result = assertThrows(IllegalArgumentException.class,
      () -> SingleSignedTransaction.builder()
        .unsignedTransaction(payment)
        .signature(signature)
        .signedTransaction(payment.withTransactionSignature(signature))
        .build()
    );
    assertThat(result).hasMessageContaining(
      "Transactions to be single-signed must not set `signingPublicKey` to the multisig (empty) public key."
    );
  }

  @Test
  public void addSignatureToTransactionPayment() {
    Payment payment = Payment.builder().account(sourcePublicKey.deriveAddress())
      .fee(XrpCurrencyAmount.ofDrops(UnsignedLong.ONE)).sequence(UnsignedInteger.ONE)
      .destination(sourcePublicKey.deriveAddress()).amount(XrpCurrencyAmount.ofDrops(12345))
      .signingPublicKey(sourcePublicKey).build();
    addSignatureToTransactionHelper(payment);
  }

  @Test
  public void addSignatureToTransactionAccountSet() {
    AccountSet accountSet = AccountSet.builder().account(sourcePublicKey.deriveAddress())
      .fee(XrpCurrencyAmount.ofDrops(UnsignedLong.ONE)).sequence(UnsignedInteger.ONE).signingPublicKey(sourcePublicKey)
      .build();
    addSignatureToTransactionHelper(accountSet);
  }

  @Test
  public void addSignatureToTransactionAccountDelete() {
    AccountDelete accountDelete = AccountDelete.builder().account(sourcePublicKey.deriveAddress())
      .destination(sourcePublicKey.deriveAddress()).fee(XrpCurrencyAmount.ofDrops(UnsignedLong.ONE))
      .sequence(UnsignedInteger.ONE).signingPublicKey(sourcePublicKey).build();
    addSignatureToTransactionHelper(accountDelete);
  }

  @Test
  public void addSignatureToTransactionCheckCancel() {
    CheckCancel checkCancel = CheckCancel.builder().account(sourcePublicKey.deriveAddress())
      .fee(XrpCurrencyAmount.ofDrops(UnsignedLong.ONE)).sequence(UnsignedInteger.ONE).signingPublicKey(sourcePublicKey)
      .checkId(Hash256.of("0123456789012345678901234567890123456789012345678901234567891234")).build();
    addSignatureToTransactionHelper(checkCancel);
  }

  @Test
  public void addSignatureToTransactionCheckCash() {
    CheckCash checkCash = CheckCash.builder().account(sourcePublicKey.deriveAddress())
      .fee(XrpCurrencyAmount.ofDrops(UnsignedLong.ONE)).sequence(UnsignedInteger.ONE).signingPublicKey(sourcePublicKey)
      .checkId(Hash256.of("0123456789012345678901234567890123456789012345678901234567891234"))
      .amount(XrpCurrencyAmount.ofDrops(100)).build();
    addSignatureToTransactionHelper(checkCash);
  }

  @Test
  public void addSignatureToTransactionCheckCreate() {
    CheckCreate checkCreate = CheckCreate.builder().account(sourcePublicKey.deriveAddress())
      .fee(XrpCurrencyAmount.ofDrops(UnsignedLong.ONE)).sequence(UnsignedInteger.ONE).signingPublicKey(sourcePublicKey)
      .destination(sourcePublicKey.deriveAddress()).sendMax(XrpCurrencyAmount.ofDrops(100)).build();
    addSignatureToTransactionHelper(checkCreate);
  }

  @Test
  public void addSignatureToTransactionDepositPreAuth() {
    DepositPreAuth depositPreAuth = DepositPreAuth.builder().account(sourcePublicKey.deriveAddress())
      .fee(XrpCurrencyAmount.ofDrops(UnsignedLong.ONE)).sequence(UnsignedInteger.ONE).signingPublicKey(sourcePublicKey)
      .authorize(sourcePublicKey.deriveAddress()).build();
    addSignatureToTransactionHelper(depositPreAuth);
  }

  @Test
  public void addSignatureToTransactionEscrowCancel() {
    EscrowCancel escrowCancel = EscrowCancel.builder().account(sourcePublicKey.deriveAddress())
      .fee(XrpCurrencyAmount.ofDrops(UnsignedLong.ONE)).sequence(UnsignedInteger.ONE).signingPublicKey(sourcePublicKey)
      .offerSequence(UnsignedInteger.ONE).owner(sourcePublicKey.deriveAddress()).build();
    addSignatureToTransactionHelper(escrowCancel);
  }

  @Test
  public void addSignatureToTransactionEscrowFinish() {
    EscrowFinish escrowFinish = EscrowFinish.builder().account(sourcePublicKey.deriveAddress())
      .fee(XrpCurrencyAmount.ofDrops(UnsignedLong.ONE)).sequence(UnsignedInteger.ONE).signingPublicKey(sourcePublicKey)
      .offerSequence(UnsignedInteger.ONE).owner(sourcePublicKey.deriveAddress()).build();
    addSignatureToTransactionHelper(escrowFinish);
  }

  @Test
  public void addSignatureToTransactionEscrowCreate() {
    EscrowCreate escrowCreate = EscrowCreate.builder().account(sourcePublicKey.deriveAddress())
      .fee(XrpCurrencyAmount.ofDrops(UnsignedLong.ONE)).sequence(UnsignedInteger.ONE).signingPublicKey(sourcePublicKey)
      .amount(XrpCurrencyAmount.ofDrops(100)).destination(sourcePublicKey.deriveAddress()).build();
    addSignatureToTransactionHelper(escrowCreate);
  }

  @Test
  public void addSignatureToTransactionTrustSet() {
    TrustSet trustSet = TrustSet.builder().account(sourcePublicKey.deriveAddress())
      .fee(XrpCurrencyAmount.ofDrops(UnsignedLong.ONE)).sequence(UnsignedInteger.ONE).signingPublicKey(sourcePublicKey)
      .limitAmount(
        IssuedCurrencyAmount.builder().issuer(sourcePublicKey.deriveAddress()).currency("USD").value("10").build())
      .build();
    addSignatureToTransactionHelper(trustSet);
  }

  @Test
  public void addSignatureToTransactionOfferOfferCreate() {
    OfferCreate offerCreate = OfferCreate.builder().account(sourcePublicKey.deriveAddress())
      .fee(XrpCurrencyAmount.ofDrops(UnsignedLong.ONE)).sequence(UnsignedInteger.ONE).signingPublicKey(sourcePublicKey)
      .takerPays(XrpCurrencyAmount.ofDrops(100)).takerGets(XrpCurrencyAmount.ofDrops(100)).build();
    addSignatureToTransactionHelper(offerCreate);
  }

  @Test
  public void addSignatureToTransactionOfferCancel() {
    OfferCancel offerCancel = OfferCancel.builder().account(sourcePublicKey.deriveAddress())
      .fee(XrpCurrencyAmount.ofDrops(UnsignedLong.ONE)).sequence(UnsignedInteger.ONE).signingPublicKey(sourcePublicKey)
      .build();
    addSignatureToTransactionHelper(offerCancel);
  }

  @Test
  public void addSignatureToTransactionPaymentChannelCreate() {
    PaymentChannelCreate paymentChannelCreate = PaymentChannelCreate.builder().account(sourcePublicKey.deriveAddress())
      .fee(XrpCurrencyAmount.ofDrops(UnsignedLong.ONE)).sequence(UnsignedInteger.ONE).signingPublicKey(sourcePublicKey)
      .amount(XrpCurrencyAmount.ofDrops(100)).destination(sourcePublicKey.deriveAddress())
      .settleDelay(UnsignedInteger.ONE).publicKey("123").build();
    addSignatureToTransactionHelper(paymentChannelCreate);
  }

  @Test
  public void addSignatureToTransactionPaymentChannelClaim() {
    PaymentChannelClaim paymentChannelClaim = PaymentChannelClaim.builder().account(sourcePublicKey.deriveAddress())
      .fee(XrpCurrencyAmount.ofDrops(UnsignedLong.ONE)).sequence(UnsignedInteger.ONE).signingPublicKey(sourcePublicKey)
      .channel(Hash256.of("0123456789012345678901234567890123456789012345678901234567891234")).build();
    addSignatureToTransactionHelper(paymentChannelClaim);
  }

  @Test
  public void addSignatureToTransactionPaymentChannelFund() {
    PaymentChannelFund paymentChannelFund = PaymentChannelFund.builder().account(sourcePublicKey.deriveAddress())
      .fee(XrpCurrencyAmount.ofDrops(UnsignedLong.ONE)).sequence(UnsignedInteger.ONE).signingPublicKey(sourcePublicKey)
      .channel(Hash256.of("0123456789012345678901234567890123456789012345678901234567891234"))
      .amount(XrpCurrencyAmount.ofDrops(100L)).build();
    addSignatureToTransactionHelper(paymentChannelFund);
  }

  @Test
  public void addSignatureToTransactionSetRegularKey() {
    SetRegularKey setRegularKey = SetRegularKey.builder().account(sourcePublicKey.deriveAddress())
      .fee(XrpCurrencyAmount.ofDrops(UnsignedLong.ONE)).sequence(UnsignedInteger.ONE).signingPublicKey(sourcePublicKey)
      .build();
    addSignatureToTransactionHelper(setRegularKey);
  }

  @Test
  public void addSignatureToTransactionSignerListSet() {
    SignerListSet signerListSet = SignerListSet.builder().account(sourcePublicKey.deriveAddress())
      .fee(XrpCurrencyAmount.ofDrops(UnsignedLong.ONE)).sequence(UnsignedInteger.ONE).signingPublicKey(sourcePublicKey)
      .signerQuorum(UnsignedInteger.ONE).build();
    addSignatureToTransactionHelper(signerListSet);
  }

  @Test
  public void addSignatureToTransactionNfTokenAcceptOffer() {

    Hash256 offer = Hash256.of("000B013A95F14B0044F78A264E41713C64B5F89242540EE208C3098E00000D65");
    NfTokenAcceptOffer nfTokenAcceptOffer = NfTokenAcceptOffer.builder().account(sourcePublicKey.deriveAddress())
      .fee(XrpCurrencyAmount.ofDrops(1)).signingPublicKey(sourcePublicKey).buyOffer(offer).build();
    addSignatureToTransactionHelper(nfTokenAcceptOffer);
  }

  @Test
  public void addSignatureToTransactionNfTokenModify() {
    NfTokenId id = NfTokenId.of("000B013A95F14B0044F78A264E41713C64B5F89242540EE208C3098E00000D65");
    NfTokenModify nfTokenModify = NfTokenModify.builder().fee(XrpCurrencyAmount.ofDrops(1))
      .account(sourcePublicKey.deriveAddress()).signingPublicKey(sourcePublicKey).nfTokenId(id).build();
    addSignatureToTransactionHelper(nfTokenModify);
  }

  @Test
  public void addSignatureToTransactionNfTokenBurn() {
    NfTokenId id = NfTokenId.of("000B013A95F14B0044F78A264E41713C64B5F89242540EE208C3098E00000D65");
    NfTokenBurn nfTokenBurn = NfTokenBurn.builder().fee(XrpCurrencyAmount.ofDrops(1))
      .account(sourcePublicKey.deriveAddress()).signingPublicKey(sourcePublicKey).nfTokenId(id).build();
    addSignatureToTransactionHelper(nfTokenBurn);
  }

  @Test
  public void addSignatureToTransactionNfTokenCancelOffer() {
    Hash256 offer = Hash256.of("000B013A95F14B0044F78A264E41713C64B5F89242540EE208C3098E00000D65");
    List<Hash256> offers = new ArrayList<>();
    offers.add(offer);
    NfTokenCancelOffer nfTokenCancelOffer = NfTokenCancelOffer.builder().account(sourcePublicKey.deriveAddress())
      .signingPublicKey(sourcePublicKey).fee(XrpCurrencyAmount.ofDrops(1)).tokenOffers(offers).build();
    addSignatureToTransactionHelper(nfTokenCancelOffer);
  }

  @Test
  public void addSignatureToTransactionNfTokenCreateOffer() {
    NfTokenId id = NfTokenId.of("000B013A95F14B0044F78A264E41713C64B5F89242540EE208C3098E00000D65");
    NfTokenCreateOffer nfTokenCreateOffer = NfTokenCreateOffer.builder().account(sourcePublicKey.deriveAddress())
      .signingPublicKey(sourcePublicKey).fee(XrpCurrencyAmount.ofDrops(1)).nfTokenId(id)
      .amount(XrpCurrencyAmount.ofDrops(2000L)).build();
    addSignatureToTransactionHelper(nfTokenCreateOffer);
  }

  @Test
  public void addSignatureToTransactionNfTokenMint() {
    UnsignedLong taxon = UnsignedLong.valueOf(146999694L);
    NfTokenMint nfTokenMint = NfTokenMint.builder().fee(XrpCurrencyAmount.ofDrops(1))
      .account(sourcePublicKey.deriveAddress()).signingPublicKey(sourcePublicKey).tokenTaxon(taxon).build();
    addSignatureToTransactionHelper(nfTokenMint);
  }

  @Test
  void addSignatureToTicketCreate() {
    TicketCreate ticketCreate = TicketCreate.builder().account(sourcePublicKey.deriveAddress())
      .fee(XrpCurrencyAmount.ofDrops(UnsignedLong.ONE)).sequence(UnsignedInteger.ONE).ticketCount(UnsignedInteger.ONE)
      .signingPublicKey(sourcePublicKey).build();

    addSignatureToTransactionHelper(ticketCreate);
  }

  @Test
  void addSignatureToAmmBid() {
    AmmBid bid = AmmBid.builder().account(sourcePublicKey.deriveAddress()).asset(Issue.XRP)
      .asset2(IouIssue.builder().issuer(Address.of("rP9jPyP5kyvFRb6ZiRghAGw5u8SGAmU4bd")).currency("TST").build())
      .addAuthAccounts(AuthAccountWrapper.of(AuthAccount.of(Address.of("rMKXGCbJ5d8LbrqthdG46q3f969MVK2Qeg"))),
        AuthAccountWrapper.of(AuthAccount.of(Address.of("rBepJuTLFJt3WmtLXYAxSjtBWAeQxVbncv"))))
      .fee(XrpCurrencyAmount.ofDrops(10)).sequence(UnsignedInteger.valueOf(9)).signingPublicKey(sourcePublicKey)
      .build();

    addSignatureToTransactionHelper(bid);
  }

  @Test
  void addSignatureToAmmCreate() {
    AmmCreate ammCreate = AmmCreate.builder().account(sourcePublicKey.deriveAddress()).amount(
        IssuedCurrencyAmount.builder().currency("TST").issuer(Address.of("rP9jPyP5kyvFRb6ZiRghAGw5u8SGAmU4bd"))
          .value("25").build()).amount2(XrpCurrencyAmount.ofDrops(250000000)).fee(XrpCurrencyAmount.ofDrops(10))
      .sequence(UnsignedInteger.valueOf(6)).tradingFee(TradingFee.of(UnsignedInteger.valueOf(500)))
      .signingPublicKey(sourcePublicKey).build();

    addSignatureToTransactionHelper(ammCreate);
  }

  @Test
  void addSignatureToAmmBidWithMptAsset() {
    MptIssue mptIssue = MptIssue.of(MpTokenIssuanceId.of("00000002430427B80BD2D09D36B70B969E12801065F22308"));
    AmmBid bid = AmmBid.builder()
      .account(sourcePublicKey.deriveAddress())
      .asset(mptIssue)
      .asset2(Issue.XRP)
      .fee(XrpCurrencyAmount.ofDrops(10))
      .sequence(UnsignedInteger.valueOf(9))
      .signingPublicKey(sourcePublicKey)
      .build();

    addSignatureToTransactionHelper(bid);
  }

  @Test
  void addSignatureToAmmCreateWithMptAmount() {
    MptIssue mptIssue = MptIssue.of(MpTokenIssuanceId.of("00000002430427B80BD2D09D36B70B969E12801065F22308"));
    AmmCreate ammCreate = AmmCreate.builder()
      .account(sourcePublicKey.deriveAddress())
      .amount(MptCurrencyAmount.builder().mptIssuanceId(mptIssue.mptIssuanceId()).value("500").build())
      .amount2(XrpCurrencyAmount.ofDrops(250000000))
      .fee(XrpCurrencyAmount.ofDrops(10))
      .sequence(UnsignedInteger.valueOf(6))
      .tradingFee(TradingFee.of(UnsignedInteger.valueOf(500)))
      .signingPublicKey(sourcePublicKey)
      .build();

    addSignatureToTransactionHelper(ammCreate);
  }

  @Test
  void addSignatureToAmmClawback() {
    AmmClawback ammClawback = AmmClawback.builder().account(sourcePublicKey.deriveAddress())
      .holder(sourcePublicKey.deriveAddress()).amount(
        IssuedCurrencyAmount.builder().currency("TST").issuer(Address.of("rP9jPyP5kyvFRb6ZiRghAGw5u8SGAmU4bd"))
          .value("25").build()).asset(Issue.XRP)
      .asset2(IouIssue.builder().issuer(Address.of("rP9jPyP5kyvFRb6ZiRghAGw5u8SGAmU4bd")).currency("TST").build())
      .fee(XrpCurrencyAmount.ofDrops(10)).sequence(UnsignedInteger.valueOf(6)).signingPublicKey(sourcePublicKey)
      .build();

    addSignatureToTransactionHelper(ammClawback);
  }

  @Test
  void addMultiSignaturesToAmmClawback() {
    AmmClawback ammClawback = AmmClawback.builder().account(sourcePublicKey.deriveAddress())
      .holder(sourcePublicKey.deriveAddress()).amount(
        IssuedCurrencyAmount.builder().currency("TST").issuer(Address.of("rP9jPyP5kyvFRb6ZiRghAGw5u8SGAmU4bd"))
          .value("25").build()).asset(Issue.XRP)
      .asset2(IouIssue.builder().issuer(Address.of("rP9jPyP5kyvFRb6ZiRghAGw5u8SGAmU4bd")).currency("TST").build())
      .fee(XrpCurrencyAmount.ofDrops(10)).sequence(UnsignedInteger.valueOf(6)).build();

    addMultiSignatureToTransactionHelper(ammClawback);
  }

  @Test
  void addSignatureToBatch() {
    Payment payment1 = createPayment1();
    Payment payment2 = createPayment2();

    Batch batch = createBatchTransaction(payment1, payment2);

    addSignatureToTransactionHelper(batch);
  }

  @Test
  void addMultiSignaturesToBatch() {
    Payment payment1 = createPayment1();
    Payment payment2 = createPayment2();

    Batch batch = Batch.builder().account(sourcePublicKey.deriveAddress()).fee(XrpCurrencyAmount.ofDrops(10))
      .sequence(UnsignedInteger.valueOf(6)).flags(BatchFlags.ALL_OR_NOTHING)
      .addRawTransactions(RawTransactionWrapper.of(payment1), RawTransactionWrapper.of(payment2)).build();

    addMultiSignatureToTransactionHelper(batch);
  }

  @Test
  void addSignatureToAmmDeposit() {
    AmmDeposit deposit = AmmDeposit.builder().account(sourcePublicKey.deriveAddress())
      .fee(XrpCurrencyAmount.ofDrops(10)).flags(AmmDepositFlags.LIMIT_LP_TOKEN).asset(Issue.XRP)
      .asset2(IouIssue.builder().issuer(Address.of("rP9jPyP5kyvFRb6ZiRghAGw5u8SGAmU4bd")).currency("TST").build())
      .lpTokenOut(IssuedCurrencyAmount.builder().currency("039C99CD9AB0B70B32ECDA51EAAE471625608EA2")
        .issuer(Address.of("rE54zDvgnghAoPopCgvtiqWNq3dU5y836S")).value("100").build())
      .signingPublicKey(sourcePublicKey).build();

    addSignatureToTransactionHelper(deposit);
  }

  @Test
  void addSignatureToAmmVote() {
    AmmVote vote = AmmVote.builder().account(sourcePublicKey.deriveAddress()).asset(Issue.XRP)
      .asset2(IouIssue.builder().currency("TST").issuer(Address.of("rP9jPyP5kyvFRb6ZiRghAGw5u8SGAmU4bd")).build())
      .fee(XrpCurrencyAmount.ofDrops(10)).sequence(UnsignedInteger.valueOf(8))
      .tradingFee(TradingFee.of(UnsignedInteger.valueOf(600))).signingPublicKey(sourcePublicKey).build();

    addSignatureToTransactionHelper(vote);
  }

  @Test
  void addSignatureToAmmWithdraw() {
    AmmWithdraw withdraw = AmmWithdraw.builder().account(sourcePublicKey.deriveAddress())
      .fee(XrpCurrencyAmount.ofDrops(10))
      .asset(IouIssue.builder().issuer(Address.of("rP9jPyP5kyvFRb6ZiRghAGw5u8SGAmU4bd")).currency("TST").build())
      .asset2(Issue.XRP).flags(AmmWithdrawFlags.WITHDRAW_ALL).signingPublicKey(sourcePublicKey).build();

    addSignatureToTransactionHelper(withdraw);
  }

  @Test
  void addSignatureToAmmDelete() {
    AmmDelete ammDelete = AmmDelete.builder().asset(Issue.XRP)
      .asset2(IouIssue.builder().issuer(Address.of("rP9jPyP5kyvFRb6ZiRghAGw5u8SGAmU4bd")).currency("TST").build())
      .account(Address.of("rJVUeRqDFNs2xqA7ncVE6ZoAhPUoaJJSQm")).fee(XrpCurrencyAmount.ofDrops(10))
      .sequence(UnsignedInteger.valueOf(9)).flags(TransactionFlags.UNSET).signingPublicKey(sourcePublicKey).build();

    addSignatureToTransactionHelper(ammDelete);
  }

  @Test
  void addSignatureToClawback() {
    Clawback clawback = Clawback.builder().account(sourcePublicKey.deriveAddress()).fee(XrpCurrencyAmount.ofDrops(10))
      .sequence(UnsignedInteger.ONE).signingPublicKey(sourcePublicKey).amount(
        IssuedCurrencyAmount.builder().currency("FOO").issuer(Address.of("rsA2LpzuawewSBQXkiju3YQTMzW13pAAdW"))
          .value("314.159").build()).build();

    addSignatureToTransactionHelper(clawback);
  }

  @Test
  void addSignatureToXChainAccountCreateCommit() {
    XChainAccountCreateCommit commit = XChainAccountCreateCommit.builder().account(sourcePublicKey.deriveAddress())
      .fee(XrpCurrencyAmount.ofDrops(1)).sequence(UnsignedInteger.ONE)
      .destination(Address.of("rD323VyRjgzzhY4bFpo44rmyh2neB5d8Mo")).amount(XrpCurrencyAmount.ofDrops(20000000))
      .signatureReward(XrpCurrencyAmount.ofDrops(100)).signingPublicKey(sourcePublicKey).xChainBridge(XCHAIN_BRIDGE)
      .build();

    addSignatureToTransactionHelper(commit);
  }

  @Test
  void addSignatureToXChainAddAccountCreateAttestation() {
    XChainAddAccountCreateAttestation transaction = XChainAddAccountCreateAttestation.builder()
      .account(sourcePublicKey.deriveAddress()).otherChainSource(Address.of("rUzB7yg1LcFa7m3q1hfrjr5w53vcWzNh3U"))
      .destination(Address.of("rJMfWNVbyjcCtds8kpoEjEbYQ41J5B6MUd")).amount(XrpCurrencyAmount.ofDrops(2000000000))
      .publicKey(sourcePublicKey).wasLockingChainSend(true)
      .attestationRewardAccount(Address.of("rpFp36UHW6FpEcZjZqq5jSJWY6UCj3k4Es"))
      .attestationSignerAccount(Address.of("rpWLegmW9WrFBzHUj7brhQNZzrxgLj9oxw"))
      .xChainAccountCreateCount(XChainCount.of(UnsignedLong.valueOf(2))).signatureReward(XrpCurrencyAmount.ofDrops(204))
      .xChainBridge(XCHAIN_BRIDGE).fee(XrpCurrencyAmount.ofDrops(20)).sequence(UnsignedInteger.ONE)
      .signingPublicKey(sourcePublicKey).signature(Signature.fromBase16(
        "F95675BA8FDA21030DE1B687937A79E8491CE51832D6BEEBC071484FA5AF5B8A0E" +
          "9AFF11A4AA46F09ECFFB04C6A8DAE8284AF3ED8128C7D0046D842448478500")).build();

    addSignatureToTransactionHelper(transaction);
  }

  @Test
  void addSignatureToXChainAddClaimAttestation() {
    XChainAddClaimAttestation transaction = XChainAddClaimAttestation.builder().account(sourcePublicKey.deriveAddress())
      .amount(XrpCurrencyAmount.ofDrops(10000000))
      .attestationRewardAccount(Address.of("rsqvD8WFFEBBv4nztpoW9YYXJ7eRzLrtc3"))
      .attestationSignerAccount(Address.of("rsqvD8WFFEBBv4nztpoW9YYXJ7eRzLrtc3"))
      .destination(Address.of("rJdTJRJZ6GXCCRaamHJgEqVzB7Zy4557Pi")).fee(XrpCurrencyAmount.ofDrops(20))
      .lastLedgerSequence(UnsignedInteger.valueOf(19))
      .otherChainSource(Address.of("raFcdz1g8LWJDJWJE2ZKLRGdmUmsTyxaym")).sequence(UnsignedInteger.valueOf(9))
      .publicKey(sourcePublicKey).signingPublicKey(sourcePublicKey).signature(Signature.fromBase16(
        "F95675BA8FDA21030DE1B687937A79E8491CE51832D6BEEBC071484FA5AF5B8A0E" +
          "9AFF11A4AA46F09ECFFB04C6A8DAE8284AF3ED8128C7D0046D842448478500")).wasLockingChainSend(true)
      .xChainBridge(XCHAIN_BRIDGE).xChainClaimId(XChainClaimId.of(UnsignedLong.ONE)).build();

    addSignatureToTransactionHelper(transaction);
  }

  @Test
  void addSignatureToXChainClaim() {
    XChainClaim transaction = XChainClaim.builder().account(sourcePublicKey.deriveAddress())
      .fee(XrpCurrencyAmount.ofDrops(12)).sequence(UnsignedInteger.ONE).signingPublicKey(sourcePublicKey)
      .amount(XrpCurrencyAmount.ofDrops(10000)).xChainClaimId(XChainClaimId.of(UnsignedLong.valueOf(0x13F)))
      .destination(Address.of("rahDmoXrtPdh7sUdrPjini3gcnTVYjbjjw")).xChainBridge(XCHAIN_BRIDGE).build();

    addSignatureToTransactionHelper(transaction);
  }

  @Test
  void addSignatureToXChainCommit() {
    XChainCommit transaction = XChainCommit.builder().fee(XrpCurrencyAmount.ofDrops(10)).sequence(UnsignedInteger.ONE)
      .account(sourcePublicKey.deriveAddress()).amount(XrpCurrencyAmount.ofDrops(10000))
      .xChainClaimId(XChainClaimId.of(UnsignedLong.valueOf(0x13f))).xChainBridge(XCHAIN_BRIDGE)
      .signingPublicKey(sourcePublicKey).build();

    addSignatureToTransactionHelper(transaction);
  }

  @Test
  void addSignatureToXChainCreateBridge() {
    XChainCreateBridge transaction = XChainCreateBridge.builder().fee(XrpCurrencyAmount.ofDrops(10))
      .sequence(UnsignedInteger.ONE).account(sourcePublicKey.deriveAddress())
      .signatureReward(XrpCurrencyAmount.ofDrops(200)).xChainBridge(XCHAIN_BRIDGE).signingPublicKey(sourcePublicKey)
      .build();

    addSignatureToTransactionHelper(transaction);
  }

  @Test
  void addSignatureToXChainCreateClaimId() {
    XChainCreateClaimId transaction = XChainCreateClaimId.builder().fee(XrpCurrencyAmount.ofDrops(10))
      .sequence(UnsignedInteger.ONE).account(sourcePublicKey.deriveAddress())
      .otherChainSource(Address.of("rMTi57fNy2UkUb4RcdoUeJm7gjxVQvxzUo"))
      .signatureReward(XrpCurrencyAmount.ofDrops(100)).xChainBridge(XCHAIN_BRIDGE).signingPublicKey(sourcePublicKey)
      .build();

    addSignatureToTransactionHelper(transaction);
  }

  @Test
  void addSignatureToXChainModifyBridge() {
    XChainModifyBridge transaction = XChainModifyBridge.builder().fee(XrpCurrencyAmount.ofDrops(10))
      .sequence(UnsignedInteger.ONE).account(sourcePublicKey.deriveAddress()).xChainBridge(XCHAIN_BRIDGE)
      .signingPublicKey(sourcePublicKey).build();

    addSignatureToTransactionHelper(transaction);
  }

  @Test
  void addSignatureToDidSet() {
    DidSet transaction = DidSet.builder().account(sourcePublicKey.deriveAddress()).fee(XrpCurrencyAmount.ofDrops(10))
      .sequence(UnsignedInteger.valueOf(391)).signingPublicKey(sourcePublicKey).build();

    addSignatureToTransactionHelper(transaction);
  }

  @Test
  void addSignatureToDidDelete() {
    DidDelete transaction = DidDelete.builder().account(sourcePublicKey.deriveAddress())
      .fee(XrpCurrencyAmount.ofDrops(10)).sequence(UnsignedInteger.valueOf(391)).signingPublicKey(sourcePublicKey)
      .build();

    addSignatureToTransactionHelper(transaction);
  }

  @Test
  void addSignatureToDelegateSet() {
    DelegateSet transaction = DelegateSet.builder()
      .account(sourcePublicKey.deriveAddress())
      .fee(XrpCurrencyAmount.ofDrops(10))
      .sequence(UnsignedInteger.valueOf(391))
      .signingPublicKey(sourcePublicKey)
      .authorize(signer1KeyPair.publicKey().deriveAddress())
      .build();

    addSignatureToTransactionHelper(transaction);
  }

  @Test
  void addSignatureToOracleSet() {
    OracleSet transaction = OracleSet.builder().account(sourcePublicKey.deriveAddress())
      .fee(XrpCurrencyAmount.ofDrops(10)).sequence(UnsignedInteger.valueOf(391)).signingPublicKey(sourcePublicKey)
      .oracleDocumentId(OracleDocumentId.of(UnsignedInteger.ONE)).lastUpdateTime(UnsignedInteger.ONE).build();

    addSignatureToTransactionHelper(transaction);
  }

  @Test
  void addSignatureToOracleDelete() {
    OracleDelete transaction = OracleDelete.builder().account(sourcePublicKey.deriveAddress())
      .fee(XrpCurrencyAmount.ofDrops(10)).sequence(UnsignedInteger.valueOf(391)).signingPublicKey(sourcePublicKey)
      .oracleDocumentId(OracleDocumentId.of(UnsignedInteger.ONE)).build();

    addSignatureToTransactionHelper(transaction);
  }

  @Test
  void addSignatureToMpTokenAuthorize() {
    MpTokenAuthorize transaction = MpTokenAuthorize.builder().account(sourcePublicKey.deriveAddress())
      .fee(XrpCurrencyAmount.ofDrops(10)).sequence(UnsignedInteger.valueOf(391)).signingPublicKey(sourcePublicKey)
      .mpTokenIssuanceId(MpTokenIssuanceId.of(Strings.repeat("0", 48))).build();

    addSignatureToTransactionHelper(transaction);
  }

  @Test
  void addSignatureToMpTokenIssuanceCreate() {
    MpTokenIssuanceCreate transaction = MpTokenIssuanceCreate.builder().account(sourcePublicKey.deriveAddress())
      .fee(XrpCurrencyAmount.ofDrops(10)).sequence(UnsignedInteger.valueOf(391)).signingPublicKey(sourcePublicKey)
      .build();

    addSignatureToTransactionHelper(transaction);
  }

  @Test
  void addSignatureToMpTokenIssuanceDestroy() {
    MpTokenIssuanceDestroy transaction = MpTokenIssuanceDestroy.builder().account(sourcePublicKey.deriveAddress())
      .fee(XrpCurrencyAmount.ofDrops(10)).sequence(UnsignedInteger.valueOf(391)).signingPublicKey(sourcePublicKey)
      .mpTokenIssuanceId(MpTokenIssuanceId.of(Strings.repeat("0", 48))).build();

    addSignatureToTransactionHelper(transaction);
  }

  @Test
  void addSignatureToMpTokenIssuanceSet() {
    MpTokenIssuanceSet transaction = MpTokenIssuanceSet.builder().account(sourcePublicKey.deriveAddress())
      .fee(XrpCurrencyAmount.ofDrops(10)).sequence(UnsignedInteger.valueOf(391)).signingPublicKey(sourcePublicKey)
      .mpTokenIssuanceId(MpTokenIssuanceId.of(Strings.repeat("0", 48))).flags(MpTokenIssuanceSetFlags.LOCK).build();

    addSignatureToTransactionHelper(transaction);
  }

  @Test
  void addSignatureToCredentialCreate() {
    CredentialCreate transaction = CredentialCreate.builder().account(sourcePublicKey.deriveAddress())
      .subject(sourcePublicKey.deriveAddress()).fee(XrpCurrencyAmount.ofDrops(10))
      .sequence(UnsignedInteger.valueOf(391)).signingPublicKey(sourcePublicKey)
      .credentialType(CredentialType.ofPlainText("driver licence"))
      .uri(CredentialUri.ofPlainText("http://dl-gov-verify.ca")).build();

    addSignatureToTransactionHelper(transaction);
  }

  @Test
  void addSignatureToCredentialAccept() {
    CredentialAccept transaction = CredentialAccept.builder().account(sourcePublicKey.deriveAddress())
      .issuer(sourcePublicKey.deriveAddress()).fee(XrpCurrencyAmount.ofDrops(10)).sequence(UnsignedInteger.valueOf(391))
      .signingPublicKey(sourcePublicKey).credentialType(CredentialType.ofPlainText("driver licence")).build();

    addSignatureToTransactionHelper(transaction);
  }

  @Test
  void addSignatureToCredentialDelete() {
    CredentialDelete transaction = CredentialDelete.builder().account(sourcePublicKey.deriveAddress())
      .issuer(sourcePublicKey.deriveAddress()).fee(XrpCurrencyAmount.ofDrops(10)).sequence(UnsignedInteger.valueOf(391))
      .signingPublicKey(sourcePublicKey).credentialType(CredentialType.ofPlainText("driver licence")).build();

    addSignatureToTransactionHelper(transaction);
  }

  @Test
  void addSignatureToPermissionedDoaminSet() {
    List<CredentialWrapper> credentials = IntStream.range(0, 10).mapToObj(i -> CredentialWrapper.builder().credential(
        Credential.builder().issuer(Address.of("rsA2LpzuawewSBQXkiju3YQTMzW13pAAdW"))
          .credentialType(CredentialType.ofPlainText("Driver licence - " + i)).build()).build())
      .collect(Collectors.toList());

    PermissionedDomainSet transaction = PermissionedDomainSet.builder().account(sourcePublicKey.deriveAddress())
      .fee(XrpCurrencyAmount.ofDrops(10)).sequence(UnsignedInteger.valueOf(391)).signingPublicKey(sourcePublicKey)
      .acceptedCredentials(credentials).build();

    addSignatureToTransactionHelper(transaction);
  }

  @Test
  void addSignatureToPermissionedDoaminDelete() {
    PermissionedDomainDelete transaction = PermissionedDomainDelete.builder().account(sourcePublicKey.deriveAddress())
      .fee(XrpCurrencyAmount.ofDrops(10)).sequence(UnsignedInteger.valueOf(391)).signingPublicKey(sourcePublicKey)
      .domainId(Hash256.of("0123456789012345678901234567890123456789012345678901234567891234")).build();

    addSignatureToTransactionHelper(transaction);
  }

  @Test
  void addSignatureToVaultCreate() {
    VaultCreate transaction = VaultCreate.builder()
      .account(sourcePublicKey.deriveAddress())
      .asset(Issue.XRP)
      .fee(XrpCurrencyAmount.ofDrops(10))
      .sequence(UnsignedInteger.valueOf(391))
      .signingPublicKey(sourcePublicKey)
      .build();

    addSignatureToTransactionHelper(transaction);
  }

  @Test
  void addSignatureToVaultSet() {
    VaultSet transaction = VaultSet.builder()
      .account(sourcePublicKey.deriveAddress())
      .vaultId(Hash256.of("0123456789012345678901234567890123456789012345678901234567891234"))
      .fee(XrpCurrencyAmount.ofDrops(10))
      .sequence(UnsignedInteger.valueOf(391))
      .signingPublicKey(sourcePublicKey)
      .build();

    addSignatureToTransactionHelper(transaction);
  }

  @Test
  void addSignatureToVaultDelete() {
    VaultDelete transaction = VaultDelete.builder()
      .account(sourcePublicKey.deriveAddress())
      .vaultId(Hash256.of("0123456789012345678901234567890123456789012345678901234567891234"))
      .memoData(VaultData.of("48656C6C6F"))
      .fee(XrpCurrencyAmount.ofDrops(10))
      .sequence(UnsignedInteger.valueOf(391))
      .signingPublicKey(sourcePublicKey)
      .build();

    addSignatureToTransactionHelper(transaction);
  }

  @Test
  void addSignatureToVaultDeposit() {
    VaultDeposit transaction = VaultDeposit.builder()
      .account(sourcePublicKey.deriveAddress())
      .vaultId(Hash256.of("0123456789012345678901234567890123456789012345678901234567891234"))
      .amount(XrpCurrencyAmount.ofDrops(1000))
      .fee(XrpCurrencyAmount.ofDrops(10))
      .sequence(UnsignedInteger.valueOf(391))
      .signingPublicKey(sourcePublicKey)
      .build();

    addSignatureToTransactionHelper(transaction);
  }

  @Test
  void addSignatureToVaultWithdraw() {
    VaultWithdraw transaction = VaultWithdraw.builder()
      .account(sourcePublicKey.deriveAddress())
      .vaultId(Hash256.of("0123456789012345678901234567890123456789012345678901234567891234"))
      .amount(XrpCurrencyAmount.ofDrops(500))
      .fee(XrpCurrencyAmount.ofDrops(10))
      .sequence(UnsignedInteger.valueOf(391))
      .signingPublicKey(sourcePublicKey)
      .build();

    addSignatureToTransactionHelper(transaction);
  }

  @Test
  void addSignatureToVaultWithdrawWithCredentialIds() {
    VaultWithdraw transaction = VaultWithdraw.builder()
      .account(sourcePublicKey.deriveAddress())
      .vaultId(Hash256.of("0123456789012345678901234567890123456789012345678901234567891234"))
      .amount(XrpCurrencyAmount.ofDrops(500))
      .addCredentialIds(
        Hash256.of("000000000000000000000000000000000000000000000000000000000000000A"),
        Hash256.of("000000000000000000000000000000000000000000000000000000000000000B")
      )
      .fee(XrpCurrencyAmount.ofDrops(10))
      .sequence(UnsignedInteger.valueOf(391))
      .signingPublicKey(sourcePublicKey)
      .build();

    addSignatureToTransactionHelper(transaction);
  }

  @Test
  void addSignatureToVaultClawback() {
    VaultClawback transaction = VaultClawback.builder()
      .account(sourcePublicKey.deriveAddress())
      .vaultId(Hash256.of("0123456789012345678901234567890123456789012345678901234567891234"))
      .holder(sourcePublicKey.deriveAddress())
      .fee(XrpCurrencyAmount.ofDrops(10))
      .sequence(UnsignedInteger.valueOf(391))
      .signingPublicKey(sourcePublicKey)
      .build();

    addSignatureToTransactionHelper(transaction);
  }

  @Test
  public void addMultiSignaturesToTransactionPayment() {
    Payment payment = Payment.builder().account(sourcePublicKey.deriveAddress())
      .fee(XrpCurrencyAmount.ofDrops(UnsignedLong.ONE)).sequence(UnsignedInteger.ONE)
      .destination(sourcePublicKey.deriveAddress()).amount(XrpCurrencyAmount.ofDrops(12345)).build();
    addMultiSignatureToTransactionHelper(payment);
  }

  @Test
  public void addMultiSignaturesToTransactionAccountSet() {
    AccountSet accountSet = AccountSet.builder().account(sourcePublicKey.deriveAddress())
      .fee(XrpCurrencyAmount.ofDrops(UnsignedLong.ONE)).sequence(UnsignedInteger.ONE).build();
    addMultiSignatureToTransactionHelper(accountSet);
  }

  @Test
  public void addMultiSignaturesToTransactionAccountDelete() {
    AccountDelete accountDelete = AccountDelete.builder().account(sourcePublicKey.deriveAddress())
      .destination(sourcePublicKey.deriveAddress()).fee(XrpCurrencyAmount.ofDrops(UnsignedLong.ONE))
      .sequence(UnsignedInteger.ONE).build();
    addMultiSignatureToTransactionHelper(accountDelete);
  }

  @Test
  public void addMultiSignaturesToTransactionCheckCancel() {
    CheckCancel checkCancel = CheckCancel.builder().account(sourcePublicKey.deriveAddress())
      .fee(XrpCurrencyAmount.ofDrops(UnsignedLong.ONE)).sequence(UnsignedInteger.ONE)
      .checkId(Hash256.of("0123456789012345678901234567890123456789012345678901234567891234")).build();
    addMultiSignatureToTransactionHelper(checkCancel);
  }

  @Test
  public void addMultiSignaturesToTransactionCheckCash() {
    CheckCash checkCash = CheckCash.builder().account(sourcePublicKey.deriveAddress())
      .fee(XrpCurrencyAmount.ofDrops(UnsignedLong.ONE)).sequence(UnsignedInteger.ONE)
      .checkId(Hash256.of("0123456789012345678901234567890123456789012345678901234567891234"))
      .amount(XrpCurrencyAmount.ofDrops(100)).build();
    addMultiSignatureToTransactionHelper(checkCash);
  }

  @Test
  public void addMultiSignaturesToTransactionCheckCreate() {
    CheckCreate checkCreate = CheckCreate.builder().account(sourcePublicKey.deriveAddress())
      .fee(XrpCurrencyAmount.ofDrops(UnsignedLong.ONE)).sequence(UnsignedInteger.ONE)
      .destination(sourcePublicKey.deriveAddress()).sendMax(XrpCurrencyAmount.ofDrops(100)).build();
    addMultiSignatureToTransactionHelper(checkCreate);
  }

  @Test
  public void addMultiSignaturesToTransactionDepositPreAuth() {
    DepositPreAuth depositPreAuth = DepositPreAuth.builder().account(sourcePublicKey.deriveAddress())
      .fee(XrpCurrencyAmount.ofDrops(UnsignedLong.ONE)).sequence(UnsignedInteger.ONE)
      .authorize(sourcePublicKey.deriveAddress()).build();
    addMultiSignatureToTransactionHelper(depositPreAuth);
  }

  @Test
  public void addMultiSignaturesToTransactionEscrowCancel() {
    EscrowCancel escrowCancel = EscrowCancel.builder().account(sourcePublicKey.deriveAddress())
      .fee(XrpCurrencyAmount.ofDrops(UnsignedLong.ONE)).sequence(UnsignedInteger.ONE).offerSequence(UnsignedInteger.ONE)
      .owner(sourcePublicKey.deriveAddress()).build();
    addMultiSignatureToTransactionHelper(escrowCancel);
  }

  @Test
  public void addMultiSignaturesToTransactionEscrowFinish() {
    EscrowFinish escrowFinish = EscrowFinish.builder().account(sourcePublicKey.deriveAddress())
      .fee(XrpCurrencyAmount.ofDrops(UnsignedLong.ONE)).sequence(UnsignedInteger.ONE).offerSequence(UnsignedInteger.ONE)
      .owner(sourcePublicKey.deriveAddress()).build();
    addMultiSignatureToTransactionHelper(escrowFinish);
  }

  @Test
  public void addMultiSignaturesToTransactionEscrowCreate() {
    EscrowCreate escrowCreate = EscrowCreate.builder().account(sourcePublicKey.deriveAddress())
      .fee(XrpCurrencyAmount.ofDrops(UnsignedLong.ONE)).sequence(UnsignedInteger.ONE)
      .amount(XrpCurrencyAmount.ofDrops(100)).destination(sourcePublicKey.deriveAddress()).build();
    addMultiSignatureToTransactionHelper(escrowCreate);
  }

  @Test
  public void addMultiSignaturesToTransactionTrustSet() {
    TrustSet trustSet = TrustSet.builder().account(sourcePublicKey.deriveAddress())
      .fee(XrpCurrencyAmount.ofDrops(UnsignedLong.ONE)).sequence(UnsignedInteger.ONE).limitAmount(
        IssuedCurrencyAmount.builder().issuer(sourcePublicKey.deriveAddress()).currency("USD").value("10").build())
      .build();
    addMultiSignatureToTransactionHelper(trustSet);
  }

  @Test
  public void addMultiSignaturesToTransactionOfferOfferCreate() {
    OfferCreate offerCreate = OfferCreate.builder().account(sourcePublicKey.deriveAddress())
      .fee(XrpCurrencyAmount.ofDrops(UnsignedLong.ONE)).sequence(UnsignedInteger.ONE)
      .takerPays(XrpCurrencyAmount.ofDrops(100)).takerGets(XrpCurrencyAmount.ofDrops(100)).build();
    addMultiSignatureToTransactionHelper(offerCreate);
  }

  @Test
  public void addMultiSignaturesToTransactionOfferCancel() {
    OfferCancel offerCancel = OfferCancel.builder().account(sourcePublicKey.deriveAddress())
      .fee(XrpCurrencyAmount.ofDrops(UnsignedLong.ONE)).sequence(UnsignedInteger.ONE).build();
    addMultiSignatureToTransactionHelper(offerCancel);
  }

  @Test
  public void addMultiSignaturesToTransactionPaymentChannelCreate() {
    PaymentChannelCreate paymentChannelCreate = PaymentChannelCreate.builder().account(sourcePublicKey.deriveAddress())
      .fee(XrpCurrencyAmount.ofDrops(UnsignedLong.ONE)).sequence(UnsignedInteger.ONE)
      .amount(XrpCurrencyAmount.ofDrops(100)).destination(sourcePublicKey.deriveAddress())
      .settleDelay(UnsignedInteger.ONE).publicKey("123").build();
    addMultiSignatureToTransactionHelper(paymentChannelCreate);
  }

  @Test
  public void addMultiSignaturesToTransactionPaymentChannelClaim() {
    PaymentChannelClaim paymentChannelClaim = PaymentChannelClaim.builder().account(sourcePublicKey.deriveAddress())
      .fee(XrpCurrencyAmount.ofDrops(UnsignedLong.ONE)).sequence(UnsignedInteger.ONE)
      .channel(Hash256.of("0123456789012345678901234567890123456789012345678901234567891234")).build();
    addMultiSignatureToTransactionHelper(paymentChannelClaim);
  }

  @Test
  public void addMultiSignaturesToTransactionPaymentChannelFund() {
    PaymentChannelFund paymentChannelFund = PaymentChannelFund.builder().account(sourcePublicKey.deriveAddress())
      .fee(XrpCurrencyAmount.ofDrops(UnsignedLong.ONE)).sequence(UnsignedInteger.ONE)
      .channel(Hash256.of("0123456789012345678901234567890123456789012345678901234567891234"))
      .amount(XrpCurrencyAmount.ofDrops(100L)).build();
    addMultiSignatureToTransactionHelper(paymentChannelFund);
  }

  @Test
  public void addMultiSignaturesToTransactionSetRegularKey() {
    SetRegularKey setRegularKey = SetRegularKey.builder().account(sourcePublicKey.deriveAddress())
      .fee(XrpCurrencyAmount.ofDrops(UnsignedLong.ONE)).sequence(UnsignedInteger.ONE).build();
    addMultiSignatureToTransactionHelper(setRegularKey);
  }

  @Test
  public void addMultiSignaturesToTransactionSignerListSet() {
    SignerListSet signerListSet = SignerListSet.builder().account(sourcePublicKey.deriveAddress())
      .fee(XrpCurrencyAmount.ofDrops(UnsignedLong.ONE)).sequence(UnsignedInteger.ONE).signerQuorum(UnsignedInteger.ONE)
      .build();
    addMultiSignatureToTransactionHelper(signerListSet);
  }

  @Test
  public void addMultiSignaturesToTransactionNfTokenAcceptOffer() {

    Hash256 offer = Hash256.of("000B013A95F14B0044F78A264E41713C64B5F89242540EE208C3098E00000D65");
    NfTokenAcceptOffer nfTokenAcceptOffer = NfTokenAcceptOffer.builder().account(sourcePublicKey.deriveAddress())
      .fee(XrpCurrencyAmount.ofDrops(1)).buyOffer(offer).build();
    addMultiSignatureToTransactionHelper(nfTokenAcceptOffer);
  }

  @Test
  public void addMultiSignaturesToTransactionNfTokenModify() {
    NfTokenId id = NfTokenId.of("000B013A95F14B0044F78A264E41713C64B5F89242540EE208C3098E00000D65");
    NfTokenModify nfTokenModify = NfTokenModify.builder().fee(XrpCurrencyAmount.ofDrops(1))
      .account(sourcePublicKey.deriveAddress()).nfTokenId(id).build();
    addMultiSignatureToTransactionHelper(nfTokenModify);
  }

  @Test
  public void addMultiSignaturesToTransactionNfTokenBurn() {
    NfTokenId id = NfTokenId.of("000B013A95F14B0044F78A264E41713C64B5F89242540EE208C3098E00000D65");
    NfTokenBurn nfTokenBurn = NfTokenBurn.builder().fee(XrpCurrencyAmount.ofDrops(1))
      .account(sourcePublicKey.deriveAddress()).nfTokenId(id).build();
    addMultiSignatureToTransactionHelper(nfTokenBurn);
  }

  @Test
  public void addMultiSignaturesToTransactionNfTokenCancelOffer() {
    Hash256 offer = Hash256.of("000B013A95F14B0044F78A264E41713C64B5F89242540EE208C3098E00000D65");
    List<Hash256> offers = new ArrayList<>();
    offers.add(offer);
    NfTokenCancelOffer nfTokenCancelOffer = NfTokenCancelOffer.builder().account(sourcePublicKey.deriveAddress())
      .fee(XrpCurrencyAmount.ofDrops(1)).tokenOffers(offers).build();
    addMultiSignatureToTransactionHelper(nfTokenCancelOffer);
  }

  @Test
  public void addMultiSignaturesToTransactionNfTokenCreateOffer() {
    NfTokenId id = NfTokenId.of("000B013A95F14B0044F78A264E41713C64B5F89242540EE208C3098E00000D65");
    NfTokenCreateOffer nfTokenCreateOffer = NfTokenCreateOffer.builder().account(sourcePublicKey.deriveAddress())
      .fee(XrpCurrencyAmount.ofDrops(1)).nfTokenId(id).amount(XrpCurrencyAmount.ofDrops(2000L)).build();
    addMultiSignatureToTransactionHelper(nfTokenCreateOffer);
  }

  @Test
  public void addMultiSignaturesToTransactionNfTokenMint() {
    UnsignedLong taxon = UnsignedLong.valueOf(146999694L);
    NfTokenMint nfTokenMint = NfTokenMint.builder().fee(XrpCurrencyAmount.ofDrops(1))
      .account(sourcePublicKey.deriveAddress()).tokenTaxon(taxon).build();
    addMultiSignatureToTransactionHelper(nfTokenMint);
  }

  @Test
  void addMultiSignaturesToTicketCreate() {
    TicketCreate ticketCreate = TicketCreate.builder().account(sourcePublicKey.deriveAddress())
      .fee(XrpCurrencyAmount.ofDrops(UnsignedLong.ONE)).sequence(UnsignedInteger.ONE).ticketCount(UnsignedInteger.ONE)
      .build();

    addMultiSignatureToTransactionHelper(ticketCreate);
  }

  @Test
  void addMultiSignaturesToClawback() {
    Clawback clawback = Clawback.builder().account(sourcePublicKey.deriveAddress()).fee(XrpCurrencyAmount.ofDrops(10))
      .sequence(UnsignedInteger.ONE).amount(
        IssuedCurrencyAmount.builder().currency("FOO").issuer(Address.of("rsA2LpzuawewSBQXkiju3YQTMzW13pAAdW"))
          .value("314.159").build()).build();

    addMultiSignatureToTransactionHelper(clawback);
  }

  @Test
  void addMultiSignatureToAmmBid() {
    AmmBid bid = AmmBid.builder().account(sourcePublicKey.deriveAddress()).asset(Issue.XRP)
      .asset2(IouIssue.builder().issuer(Address.of("rP9jPyP5kyvFRb6ZiRghAGw5u8SGAmU4bd")).currency("TST").build())
      .addAuthAccounts(AuthAccountWrapper.of(AuthAccount.of(Address.of("rMKXGCbJ5d8LbrqthdG46q3f969MVK2Qeg"))),
        AuthAccountWrapper.of(AuthAccount.of(Address.of("rBepJuTLFJt3WmtLXYAxSjtBWAeQxVbncv"))))
      .fee(XrpCurrencyAmount.ofDrops(10)).sequence(UnsignedInteger.valueOf(9)).build();

    addMultiSignatureToTransactionHelper(bid);
  }

  @Test
  void addMultiSignatureToAmmCreate() {
    AmmCreate ammCreate = AmmCreate.builder().account(sourcePublicKey.deriveAddress()).amount(
        IssuedCurrencyAmount.builder().currency("TST").issuer(Address.of("rP9jPyP5kyvFRb6ZiRghAGw5u8SGAmU4bd"))
          .value("25").build()).amount2(XrpCurrencyAmount.ofDrops(250000000)).fee(XrpCurrencyAmount.ofDrops(10))
      .sequence(UnsignedInteger.valueOf(6)).tradingFee(TradingFee.of(UnsignedInteger.valueOf(500))).build();

    addMultiSignatureToTransactionHelper(ammCreate);
  }

  @Test
  void addMultiSignatureToAmmDeposit() {
    AmmDeposit deposit = AmmDeposit.builder().account(sourcePublicKey.deriveAddress())
      .fee(XrpCurrencyAmount.ofDrops(10)).flags(AmmDepositFlags.LIMIT_LP_TOKEN).asset(Issue.XRP)
      .asset2(IouIssue.builder().issuer(Address.of("rP9jPyP5kyvFRb6ZiRghAGw5u8SGAmU4bd")).currency("TST").build())
      .lpTokenOut(IssuedCurrencyAmount.builder().currency("039C99CD9AB0B70B32ECDA51EAAE471625608EA2")
        .issuer(Address.of("rE54zDvgnghAoPopCgvtiqWNq3dU5y836S")).value("100").build()).build();

    addMultiSignatureToTransactionHelper(deposit);
  }

  @Test
  void addMultiSignatureToAmmVote() {
    AmmVote vote = AmmVote.builder().account(sourcePublicKey.deriveAddress()).asset(Issue.XRP)
      .asset2(IouIssue.builder().currency("TST").issuer(Address.of("rP9jPyP5kyvFRb6ZiRghAGw5u8SGAmU4bd")).build())
      .fee(XrpCurrencyAmount.ofDrops(10)).sequence(UnsignedInteger.valueOf(8))
      .tradingFee(TradingFee.of(UnsignedInteger.valueOf(600))).build();

    addMultiSignatureToTransactionHelper(vote);
  }

  @Test
  void addMultiSignatureToAmmWithdraw() {
    AmmWithdraw withdraw = AmmWithdraw.builder().account(sourcePublicKey.deriveAddress())
      .fee(XrpCurrencyAmount.ofDrops(10))
      .asset(IouIssue.builder().issuer(Address.of("rP9jPyP5kyvFRb6ZiRghAGw5u8SGAmU4bd")).currency("TST").build())
      .asset2(Issue.XRP).flags(AmmWithdrawFlags.WITHDRAW_ALL).build();

    addMultiSignatureToTransactionHelper(withdraw);
  }

  @Test
  void addMultiSignatureToAmmDelete() {
    AmmDelete ammDelete = AmmDelete.builder().asset(Issue.XRP)
      .asset2(IouIssue.builder().issuer(Address.of("rP9jPyP5kyvFRb6ZiRghAGw5u8SGAmU4bd")).currency("TST").build())
      .account(Address.of("rJVUeRqDFNs2xqA7ncVE6ZoAhPUoaJJSQm")).fee(XrpCurrencyAmount.ofDrops(10))
      .sequence(UnsignedInteger.valueOf(9)).flags(TransactionFlags.UNSET).build();

    addMultiSignatureToTransactionHelper(ammDelete);
  }

  @Test
  void addMultiSignatureToXChainAccountCreateCommit() {
    XChainAccountCreateCommit transaction = XChainAccountCreateCommit.builder().account(sourcePublicKey.deriveAddress())
      .fee(XrpCurrencyAmount.ofDrops(1)).sequence(UnsignedInteger.ONE)
      .destination(Address.of("rD323VyRjgzzhY4bFpo44rmyh2neB5d8Mo")).amount(XrpCurrencyAmount.ofDrops(20000000))
      .signatureReward(XrpCurrencyAmount.ofDrops(100)).xChainBridge(XCHAIN_BRIDGE).build();

    addMultiSignatureToTransactionHelper(transaction);
  }

  @Test
  void addMultiSignatureToXChainAddAccountCreateAttestation() {
    XChainAddAccountCreateAttestation transaction = XChainAddAccountCreateAttestation.builder()
      .account(sourcePublicKey.deriveAddress()).otherChainSource(Address.of("rUzB7yg1LcFa7m3q1hfrjr5w53vcWzNh3U"))
      .destination(Address.of("rJMfWNVbyjcCtds8kpoEjEbYQ41J5B6MUd")).amount(XrpCurrencyAmount.ofDrops(2000000000))
      .publicKey(sourcePublicKey).wasLockingChainSend(true)
      .attestationRewardAccount(Address.of("rpFp36UHW6FpEcZjZqq5jSJWY6UCj3k4Es"))
      .attestationSignerAccount(Address.of("rpWLegmW9WrFBzHUj7brhQNZzrxgLj9oxw"))
      .xChainAccountCreateCount(XChainCount.of(UnsignedLong.valueOf(2))).signatureReward(XrpCurrencyAmount.ofDrops(204))
      .xChainBridge(XCHAIN_BRIDGE).fee(XrpCurrencyAmount.ofDrops(20)).sequence(UnsignedInteger.ONE).signature(
        Signature.fromBase16("F95675BA8FDA21030DE1B687937A79E8491CE51832D6BEEBC071484FA5AF5B8A0E" +
          "9AFF11A4AA46F09ECFFB04C6A8DAE8284AF3ED8128C7D0046D842448478500")).build();

    addMultiSignatureToTransactionHelper(transaction);
  }

  @Test
  void addMultiSignatureToXChainAddClaimAttestation() {
    XChainAddClaimAttestation transaction = XChainAddClaimAttestation.builder().account(sourcePublicKey.deriveAddress())
      .amount(XrpCurrencyAmount.ofDrops(10000000))
      .attestationRewardAccount(Address.of("rsqvD8WFFEBBv4nztpoW9YYXJ7eRzLrtc3"))
      .attestationSignerAccount(Address.of("rsqvD8WFFEBBv4nztpoW9YYXJ7eRzLrtc3"))
      .destination(Address.of("rJdTJRJZ6GXCCRaamHJgEqVzB7Zy4557Pi")).fee(XrpCurrencyAmount.ofDrops(20))
      .lastLedgerSequence(UnsignedInteger.valueOf(19))
      .otherChainSource(Address.of("raFcdz1g8LWJDJWJE2ZKLRGdmUmsTyxaym")).sequence(UnsignedInteger.valueOf(9))
      .publicKey(sourcePublicKey).signature(Signature.fromBase16(
        "F95675BA8FDA21030DE1B687937A79E8491CE51832D6BEEBC071484FA5AF5B8A0E" +
          "9AFF11A4AA46F09ECFFB04C6A8DAE8284AF3ED8128C7D0046D842448478500")).wasLockingChainSend(true)
      .xChainBridge(XCHAIN_BRIDGE).xChainClaimId(XChainClaimId.of(UnsignedLong.ONE)).build();

    addMultiSignatureToTransactionHelper(transaction);
  }

  @Test
  void addMultiSignatureToXChainClaim() {
    XChainClaim transaction = XChainClaim.builder().account(sourcePublicKey.deriveAddress())
      .fee(XrpCurrencyAmount.ofDrops(12)).sequence(UnsignedInteger.ONE).amount(XrpCurrencyAmount.ofDrops(10000))
      .xChainClaimId(XChainClaimId.of(UnsignedLong.valueOf(0x13F)))
      .destination(Address.of("rahDmoXrtPdh7sUdrPjini3gcnTVYjbjjw")).xChainBridge(XCHAIN_BRIDGE).build();

    addMultiSignatureToTransactionHelper(transaction);
  }

  @Test
  void addMultiSignatureToXChainCommit() {
    XChainCommit transaction = XChainCommit.builder().fee(XrpCurrencyAmount.ofDrops(10)).sequence(UnsignedInteger.ONE)
      .account(sourcePublicKey.deriveAddress()).amount(XrpCurrencyAmount.ofDrops(10000))
      .xChainClaimId(XChainClaimId.of(UnsignedLong.valueOf(0x13f))).xChainBridge(XCHAIN_BRIDGE).build();

    addMultiSignatureToTransactionHelper(transaction);
  }

  @Test
  void addMultiSignatureToXChainCreateBridge() {
    XChainCreateBridge transaction = XChainCreateBridge.builder().fee(XrpCurrencyAmount.ofDrops(10))
      .sequence(UnsignedInteger.ONE).account(sourcePublicKey.deriveAddress())
      .signatureReward(XrpCurrencyAmount.ofDrops(200)).xChainBridge(XCHAIN_BRIDGE).build();

    addMultiSignatureToTransactionHelper(transaction);
  }

  @Test
  void addMultiSignatureToXChainCreateClaimId() {
    XChainCreateClaimId transaction = XChainCreateClaimId.builder().fee(XrpCurrencyAmount.ofDrops(10))
      .sequence(UnsignedInteger.ONE).account(sourcePublicKey.deriveAddress())
      .otherChainSource(Address.of("rMTi57fNy2UkUb4RcdoUeJm7gjxVQvxzUo"))
      .signatureReward(XrpCurrencyAmount.ofDrops(100)).xChainBridge(XCHAIN_BRIDGE).build();

    addMultiSignatureToTransactionHelper(transaction);
  }

  @Test
  void addMultiSignatureToXChainModifyBridge() {
    XChainModifyBridge transaction = XChainModifyBridge.builder().fee(XrpCurrencyAmount.ofDrops(10))
      .sequence(UnsignedInteger.ONE).account(sourcePublicKey.deriveAddress()).xChainBridge(XCHAIN_BRIDGE).build();

    addMultiSignatureToTransactionHelper(transaction);
  }

  @Test
  void addMultiSignatureToDidSet() {
    DidSet transaction = DidSet.builder().account(sourcePublicKey.deriveAddress()).fee(XrpCurrencyAmount.ofDrops(10))
      .sequence(UnsignedInteger.valueOf(391)).build();

    addMultiSignatureToTransactionHelper(transaction);
  }

  @Test
  void addMultiSignatureToDidDelete() {
    DidDelete transaction = DidDelete.builder().account(sourcePublicKey.deriveAddress())
      .fee(XrpCurrencyAmount.ofDrops(10)).sequence(UnsignedInteger.valueOf(391)).build();

    addMultiSignatureToTransactionHelper(transaction);
  }

  @Test
  void addMultiSignatureToDelegateSet() {
    DelegateSet transaction = DelegateSet.builder()
      .account(sourcePublicKey.deriveAddress())
      .fee(XrpCurrencyAmount.ofDrops(10))
      .sequence(UnsignedInteger.valueOf(391))
      .authorize(signer1KeyPair.publicKey().deriveAddress())
      .build();

    addMultiSignatureToTransactionHelper(transaction);
  }

  @Test
  void addMultiSignatureToOracleSet() {
    OracleSet transaction = OracleSet.builder().account(sourcePublicKey.deriveAddress())
      .fee(XrpCurrencyAmount.ofDrops(10)).sequence(UnsignedInteger.valueOf(391))
      .oracleDocumentId(OracleDocumentId.of(UnsignedInteger.ONE)).lastUpdateTime(UnsignedInteger.ONE).build();

    addMultiSignatureToTransactionHelper(transaction);
  }

  @Test
  void addMultiSignatureToOracleDelete() {
    OracleDelete transaction = OracleDelete.builder().account(sourcePublicKey.deriveAddress())
      .fee(XrpCurrencyAmount.ofDrops(10)).sequence(UnsignedInteger.valueOf(391))
      .oracleDocumentId(OracleDocumentId.of(UnsignedInteger.ONE)).build();

    addMultiSignatureToTransactionHelper(transaction);
  }

  @Test
  void addMultiSignatureToMpTokenAuthorize() {
    MpTokenAuthorize transaction = MpTokenAuthorize.builder().account(sourcePublicKey.deriveAddress())
      .fee(XrpCurrencyAmount.ofDrops(10)).sequence(UnsignedInteger.valueOf(391))
      .mpTokenIssuanceId(MpTokenIssuanceId.of(Strings.repeat("0", 48))).build();

    addMultiSignatureToTransactionHelper(transaction);
  }

  @Test
  void addMultiSignatureToMpTokenIssuanceCreate() {
    MpTokenIssuanceCreate transaction = MpTokenIssuanceCreate.builder().account(sourcePublicKey.deriveAddress())
      .fee(XrpCurrencyAmount.ofDrops(10)).sequence(UnsignedInteger.valueOf(391)).build();

    addMultiSignatureToTransactionHelper(transaction);
  }

  @Test
  void addMultiSignatureToMpTokenIssuanceDestroy() {
    MpTokenIssuanceDestroy transaction = MpTokenIssuanceDestroy.builder().account(sourcePublicKey.deriveAddress())
      .fee(XrpCurrencyAmount.ofDrops(10)).sequence(UnsignedInteger.valueOf(391))
      .mpTokenIssuanceId(MpTokenIssuanceId.of(Strings.repeat("0", 48))).build();

    addMultiSignatureToTransactionHelper(transaction);
  }

  @Test
  void addMultiSignatureToMpTokenIssuanceSet() {
    MpTokenIssuanceSet transaction = MpTokenIssuanceSet.builder().account(sourcePublicKey.deriveAddress())
      .fee(XrpCurrencyAmount.ofDrops(10)).sequence(UnsignedInteger.valueOf(391))
      .mpTokenIssuanceId(MpTokenIssuanceId.of(Strings.repeat("0", 48))).flags(MpTokenIssuanceSetFlags.LOCK).build();

    addMultiSignatureToTransactionHelper(transaction);
  }

  @Test
  void addMultiSignatureToCredentialCreate() {
    CredentialCreate transaction = CredentialCreate.builder().account(sourcePublicKey.deriveAddress())
      .subject(sourcePublicKey.deriveAddress()).fee(XrpCurrencyAmount.ofDrops(10))
      .sequence(UnsignedInteger.valueOf(391)).credentialType(CredentialType.ofPlainText("driver licence"))
      .uri(CredentialUri.ofPlainText("http://dl-gov-verify.ca")).build();

    addMultiSignatureToTransactionHelper(transaction);
  }

  @Test
  void addMultiSignatureToCredentialAccept() {
    CredentialAccept transaction = CredentialAccept.builder().account(sourcePublicKey.deriveAddress())
      .issuer(sourcePublicKey.deriveAddress()).fee(XrpCurrencyAmount.ofDrops(10)).sequence(UnsignedInteger.valueOf(391))
      .credentialType(CredentialType.ofPlainText("driver licence")).build();

    addMultiSignatureToTransactionHelper(transaction);
  }

  @Test
  void addMultiSignatureToCredentialDelete() {
    CredentialDelete transaction = CredentialDelete.builder().account(sourcePublicKey.deriveAddress())
      .issuer(sourcePublicKey.deriveAddress()).fee(XrpCurrencyAmount.ofDrops(10)).sequence(UnsignedInteger.valueOf(391))
      .credentialType(CredentialType.ofPlainText("driver licence")).build();

    addMultiSignatureToTransactionHelper(transaction);
  }

  @Test
  void addMultiSignatureToPermissionedDomainSet() {
    List<CredentialWrapper> credentials = IntStream.range(0, 10).mapToObj(i -> CredentialWrapper.builder().credential(
        Credential.builder().issuer(Address.of("rsA2LpzuawewSBQXkiju3YQTMzW13pAAdW"))
          .credentialType(CredentialType.ofPlainText("Driver licence - " + i)).build()).build())
      .collect(Collectors.toList());

    PermissionedDomainSet transaction = PermissionedDomainSet.builder().account(sourcePublicKey.deriveAddress())
      .fee(XrpCurrencyAmount.ofDrops(10)).sequence(UnsignedInteger.valueOf(391)).acceptedCredentials(credentials)
      .build();

    addMultiSignatureToTransactionHelper(transaction);
  }

  @Test
  void addMultiSignatureToPermissionedDomainDelete() {
    PermissionedDomainDelete transaction = PermissionedDomainDelete.builder().account(sourcePublicKey.deriveAddress())
      .fee(XrpCurrencyAmount.ofDrops(10)).sequence(UnsignedInteger.valueOf(391))
      .domainId(Hash256.of("0123456789012345678901234567890123456789012345678901234567891234")).build();

    addMultiSignatureToTransactionHelper(transaction);
  }

  @Test
  void addMultiSignatureToVaultCreate() {
    VaultCreate transaction = VaultCreate.builder()
      .account(sourcePublicKey.deriveAddress())
      .asset(Issue.XRP)
      .fee(XrpCurrencyAmount.ofDrops(10))
      .sequence(UnsignedInteger.valueOf(391))
      .build();

    addMultiSignatureToTransactionHelper(transaction);
  }

  @Test
  void addMultiSignatureToVaultSet() {
    VaultSet transaction = VaultSet.builder()
      .account(sourcePublicKey.deriveAddress())
      .vaultId(Hash256.of("0123456789012345678901234567890123456789012345678901234567891234"))
      .fee(XrpCurrencyAmount.ofDrops(10))
      .sequence(UnsignedInteger.valueOf(391))
      .build();

    addMultiSignatureToTransactionHelper(transaction);
  }

  @Test
  void addMultiSignatureToVaultDelete() {
    VaultDelete transaction = VaultDelete.builder()
      .account(sourcePublicKey.deriveAddress())
      .vaultId(Hash256.of("0123456789012345678901234567890123456789012345678901234567891234"))
      .memoData(VaultData.of("48656C6C6F"))
      .fee(XrpCurrencyAmount.ofDrops(10))
      .sequence(UnsignedInteger.valueOf(391))
      .build();

    addMultiSignatureToTransactionHelper(transaction);
  }

  @Test
  void addMultiSignatureToVaultDeposit() {
    VaultDeposit transaction = VaultDeposit.builder()
      .account(sourcePublicKey.deriveAddress())
      .vaultId(Hash256.of("0123456789012345678901234567890123456789012345678901234567891234"))
      .amount(XrpCurrencyAmount.ofDrops(1000))
      .fee(XrpCurrencyAmount.ofDrops(10))
      .sequence(UnsignedInteger.valueOf(391))
      .build();

    addMultiSignatureToTransactionHelper(transaction);
  }

  @Test
  void addMultiSignatureToVaultWithdraw() {
    VaultWithdraw transaction = VaultWithdraw.builder()
      .account(sourcePublicKey.deriveAddress())
      .vaultId(Hash256.of("0123456789012345678901234567890123456789012345678901234567891234"))
      .amount(XrpCurrencyAmount.ofDrops(500))
      .fee(XrpCurrencyAmount.ofDrops(10))
      .sequence(UnsignedInteger.valueOf(391))
      .build();

    addMultiSignatureToTransactionHelper(transaction);
  }

  @Test
  void addMultiSignatureToVaultClawback() {
    VaultClawback transaction = VaultClawback.builder()
      .account(sourcePublicKey.deriveAddress())
      .vaultId(Hash256.of("0123456789012345678901234567890123456789012345678901234567891234"))
      .holder(sourcePublicKey.deriveAddress())
      .fee(XrpCurrencyAmount.ofDrops(10))
      .sequence(UnsignedInteger.valueOf(391))
      .build();

    addMultiSignatureToTransactionHelper(transaction);
  }

  @SuppressWarnings("OptionalGetWithoutIsPresent")
  private void addSignatureToTransactionHelper(final Transaction transaction) {
    Objects.requireNonNull(transaction);
    when(signatureMock.base16Value()).thenReturn("ED");
    Transaction signedTransaction = transaction.withTransactionSignature(signatureMock);
    SingleSignedTransaction<?> result = SingleSignedTransaction.builder()
      .unsignedTransaction(transaction)
      .signature(signatureMock)
      .signedTransaction(signedTransaction)
      .build();
    assertThat(result.unsignedTransaction()).isEqualTo(transaction);
    assertThat(result.signature().base16Value()).isEqualTo("ED");
    assertThat(result.signedTransaction().transactionSignature()).isPresent();
    assertThat(result.signedTransaction().transactionSignature().get().base16Value()).isEqualTo("ED");
  }

  private void addMultiSignatureToTransactionHelper(final Transaction transaction) {
    Objects.requireNonNull(transaction);

    Transaction signedTransaction = transaction.withSigners(Lists.newArrayList(signer1, signer2));

    assertThat(signedTransaction).usingRecursiveComparison().ignoringFields("signers").isEqualTo(transaction);
    assertThat(signedTransaction.signers()).asList().containsExactly(signer1, signer2);
  }

  private ImmutablePayment createPayment1() {
    return createInnerPaymentHelper(signer1KeyPair.publicKey().deriveAddress(),
      Seed.ed25519Seed().deriveKeyPair().publicKey().deriveAddress() // <-- Use a random seed for a random destination
    );
  }

  private ImmutablePayment createPayment2() {
    return createInnerPaymentHelper(signer2KeyPair.publicKey().deriveAddress(),
      Seed.ed25519Seed().deriveKeyPair().publicKey().deriveAddress() // <-- Use a random seed for a random destination
    );
  }

  private ImmutablePayment createInnerPaymentHelper(final Address sourceAddress, final Address destinationAddress) {
    Objects.requireNonNull(sourceAddress);
    Objects.requireNonNull(destinationAddress);

    return Payment.builder().account(sourceAddress).destination(destinationAddress)
      .amount(XrpCurrencyAmount.ofDrops(1000)).fee(XrpCurrencyAmount.ofDrops(0)) // <-- Must be set to 0
      .sequence(UnsignedInteger.valueOf(1)).flags(PaymentFlags.builder().tfInnerBatchTxn(true).build())
      // .signingPublicKey(...) // <-- Must be unset for an inner batch
      .build();
  }

  private LoanSet createLoanSet() {
    return LoanSet.builder()
      .account(sourcePublicKey.deriveAddress())
      .fee(XrpCurrencyAmount.ofDrops(30))
      .sequence(UnsignedInteger.ONE)
      .loanBrokerId(Hash256.of(Strings.padStart("ABC123", 64, '0')))
      .principalRequested(Amount.of("50000"))
      .signingPublicKey(sourcePublicKey)
      .transactionSignature(Signature.fromBase16("00112233"))
      .build();
  }

  private Batch createBatchTransaction(Payment payment1, Payment payment2) {
    return Batch.builder().account(sourcePublicKey.deriveAddress()).fee(XrpCurrencyAmount.ofDrops(10))
      .sequence(UnsignedInteger.valueOf(6)).flags(BatchFlags.ALL_OR_NOTHING)
      .addRawTransactions(RawTransactionWrapper.of(payment1), RawTransactionWrapper.of(payment2)).batchSigners(
        Lists.newArrayList(BatchSignerWrapper.of(
          BatchSigner.builder().account(payment1.account()).signingPublicKey(payment1.signingPublicKey())
            .transactionSignature(Signature.fromBase16("00112233")).build()), BatchSignerWrapper.of(
          BatchSigner.builder().account(payment2.account()).signingPublicKey(payment2.signingPublicKey())
            .transactionSignature(Signature.fromBase16("00112233")).build()))).signingPublicKey(sourcePublicKey)
      .build();
  }
}
