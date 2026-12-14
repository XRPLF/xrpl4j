package org.xrpl.xrpl4j.model;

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

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a method return value, parameter, or field as one that may be {@code null}.
 *
 * <p>Immutables recognizes any annotation whose simple name is {@code Nullable}: an annotated attribute skips the
 * generated null check and is not required by the generated builder. This project-local annotation exists so that
 * xrpl4j does not need an external dependency merely to supply an annotation with that name.</p>
 */
@Documented
@Retention(RetentionPolicy.CLASS)
@Target( {ElementType.METHOD, ElementType.PARAMETER, ElementType.FIELD})
public @interface Nullable {

}
