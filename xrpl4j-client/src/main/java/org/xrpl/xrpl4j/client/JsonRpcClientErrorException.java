package org.xrpl.xrpl4j.client;

/*-
 * ========================LICENSE_START=================================
 * xrpl4j :: client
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

import java.util.Optional;

/**
 * Wrapper for errors related to calling rippled JSON RPC API.
 */
public class JsonRpcClientErrorException extends Exception {

  private final String errorCode;

  /**
   * Constructs an exception for an error that did not come from an error response, such as a connection failure.
   *
   * @param error A {@link String} describing the error.
   */
  public JsonRpcClientErrorException(String error) {
    super(error);
    this.errorCode = null;
  }

  /**
   * Constructs an exception for an error response returned by the server.
   *
   * @param errorCode    The value of the {@code error} field in the response, such as {@code txnNotFound}.
   * @param errorMessage A human-readable description of the error.
   */
  public JsonRpcClientErrorException(String errorCode, String errorMessage) {
    super(String.format("%s (%s)", errorCode, errorMessage));
    this.errorCode = errorCode;
  }

  /**
   * Constructs an exception that wraps another, such as a failure to deserialize a response.
   *
   * @param cause The {@link Throwable} that caused this exception.
   */
  public JsonRpcClientErrorException(Throwable cause) {
    super(cause);
    this.errorCode = null;
  }

  /**
   * The error code returned by the server, if this exception was constructed from an error response.
   *
   * @return An optionally-present {@link String} containing the value of the response's {@code error} field. Empty
   *   when the request failed for another reason, such as a connection failure or a response that could not be
   *   deserialized.
   */
  public Optional<String> errorCode() {
    return Optional.ofNullable(errorCode);
  }
}
