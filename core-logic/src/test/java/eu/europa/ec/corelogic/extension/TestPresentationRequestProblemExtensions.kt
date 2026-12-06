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

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TestPresentationRequestProblemExtensions {

    @Test
    fun `a request for a credential the wallet does not hold is NO_MATCHING_CREDENTIAL`() {
        // Given: the text the wallet core gave on 6 December 2026, with no PID in the wallet
        val failure = IllegalStateException(
            "InvalidTransactionData(cause=java.lang.IllegalArgumentException: Transaction data " +
                "'plenipo_mandate' references no Credential the wallet can present: pid)"
        )

        // Then
        assertEquals(PresentationRequestProblem.NO_MATCHING_CREDENTIAL, failure.toPresentationRequestProblemOrNull())
    }

    @Test
    fun `the cause chain is searched`() {
        val failure = RuntimeException(
            "wrapped",
            IllegalArgumentException("Transaction data 'x' references no Credential the wallet can present: pid"),
        )

        assertEquals(PresentationRequestProblem.NO_MATCHING_CREDENTIAL, failure.toPresentationRequestProblemOrNull())
    }

    @Test
    fun `a request object that cannot be parsed is REQUEST_UNAVAILABLE`() {
        // Given: an expired or used request, answered with an error body instead of a JWT
        val failure = IllegalStateException("InvalidJarJwt(cause=JAR JWT parse error)")

        assertEquals(PresentationRequestProblem.REQUEST_UNAVAILABLE, failure.toPresentationRequestProblemOrNull())
    }

    @Test
    fun `any other failure keeps its own message`() {
        assertNull(IllegalStateException("Untrusted x5c").toPresentationRequestProblemOrNull())
        assertNull(RuntimeException().toPresentationRequestProblemOrNull())
    }
}
