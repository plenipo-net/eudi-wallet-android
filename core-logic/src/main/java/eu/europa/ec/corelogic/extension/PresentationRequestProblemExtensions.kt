/*
 * Copyright (c) 2026 Plenipo contributors
 *
 * Licensed under the EUPL, Version 1.2 or - as soon they will be approved by the European
 * Commission - subsequent versions of the EUPL (the "Licence"); You may not use this work
 * except in compliance with the Licence.
 *
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/software/page/eupl
 *
 * Unless required by applicable law or agreed to in writing, software distributed under
 * the Licence is distributed on an "AS IS" basis, WITHOUT WARRANTIES OR CONDITIONS OF
 * ANY KIND, either express or implied. See the Licence for the specific language
 * governing permissions and limitations under the Licence.
 */

package eu.europa.ec.corelogic.extension

/**
 * Failures of a remote presentation request that the person can do something about, recognised
 * from the message the wallet core gives them. The core shows them as exception text (for example
 * `InvalidTransactionData(cause=java.lang.IllegalArgumentException: ...)`), which tells the person
 * nothing.
 */
enum class PresentationRequestProblem {
    /** The request asks for a credential the wallet does not hold, for example no PID yet. */
    NO_MATCHING_CREDENTIAL,

    /** The request object could not be read: it expired, was already used, or the link is old. */
    REQUEST_UNAVAILABLE,
}

/**
 * The [PresentationRequestProblem] behind this failure, or null when it is none of them and the
 * caller keeps its usual message. The whole cause chain is searched, since the core wraps the
 * original exception.
 */
fun Throwable.toPresentationRequestProblemOrNull(): PresentationRequestProblem? {
    var throwable: Throwable? = this
    var depth = 0
    while (throwable != null && depth < 8) {
        val text = throwable.toString()
        if (text.contains("references no Credential the wallet can present", ignoreCase = true)) {
            return PresentationRequestProblem.NO_MATCHING_CREDENTIAL
        }
        if (text.contains("InvalidJarJwt", ignoreCase = true) ||
            text.contains("JAR JWT parse error", ignoreCase = true)
        ) {
            return PresentationRequestProblem.REQUEST_UNAVAILABLE
        }
        throwable = throwable.cause
        depth++
    }
    return null
}
