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

import eu.europa.ec.corelogic.model.PlenipoAccountDomain
import eu.europa.ec.corelogic.model.PlenipoLegalPrincipalDomain
import eu.europa.ec.corelogic.model.PlenipoLimitsDomain
import eu.europa.ec.corelogic.model.PresentationTransactionDataDomain
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertNull
import org.junit.Test

class TestPlenipoMandateExtensions {

    private fun payload(mandate: String, extra: String = ""): JsonObject = Json.parseToJsonElement(
        """{"type":"plenipo_mandate","credential_ids":["pid"],"transaction_data_hashes_alg":["sha-256"]$extra,"mandate":$mandate}"""
    ).jsonObject

    private val fullMandate = """{
        "v":"0.1","id":"6f1c","agent":{"jwk":{"kty":"EC","crv":"P-256","x":"a","y":"b"}},
        "actions":["payments.transfer","accounts.read"],"counterparties":["lumen-energia.example"],
        "limits":{"currency":"EUR","per_operation":15000,"total":40000},
        "nbf":1763000000,"exp":1765592000,"delegation":{"max_depth":1},
        "purpose":"Pay the electricity bill","status":{"status_list":{"uri":"https://p.example/s","idx":3}},
        "principal":{"type":"legal_person","euid":"IT.CCIAA.RM123","role":"director"}
    }"""

    @Test
    fun `maps every field of a mandate`() {
        assertEquals(
            PresentationTransactionDataDomain.PlenipoMandate(
                mandateId = "6f1c",
                purpose = "Pay the electricity bill",
                actions = listOf("payments.transfer", "accounts.read"),
                counterparties = listOf("lumen-energia.example"),
                limits = PlenipoLimitsDomain(currency = "EUR", perOperation = 15000, total = 40000),
                notBefore = 1763000000,
                expiresAt = 1765592000,
                maxDelegationDepth = 1,
                legalPrincipal = PlenipoLegalPrincipalDomain(euid = "IT.CCIAA.RM123", role = "director"),
                transactionDataHashAlgorithms = listOf("sha-256"),
            ),
            plenipoMandateDomainOrNull(payload(fullMandate)),
        )
    }

    @Test
    fun `a mandate without counterparties, limits or delegation allows any counterparty and no delegation`() {
        val mapped = plenipoMandateDomainOrNull(
            payload("""{"v":"0.1","id":"x","agent":{"jwk":{}},"actions":["*"],"nbf":1,"exp":2}""")
        ) as PresentationTransactionDataDomain.PlenipoMandate
        assertEquals(emptyList<String>(), mapped.counterparties)
        assertNull(mapped.limits)
        assertNull(mapped.maxDelegationDepth)
        assertNull(mapped.purpose)
    }

    @Test
    fun `other transaction data types are not Plenipo mandates`() {
        assertNull(plenipoMandateDomainOrNull(Json.parseToJsonElement("""{"type":"qes_approval"}""").jsonObject))
    }

    @Test
    fun `an unknown member, a wrong type or a broken value is declined`() {
        val unavailable = PresentationTransactionDataDomain.Unavailable
        val base = """"v":"0.1","id":"x","agent":{"jwk":{}},"actions":["a"],"nbf":1,"exp":2"""
        // A member this build cannot show could restrict or widen the mandate without the person seeing it.
        assertEquals(unavailable, plenipoMandateDomainOrNull(payload("{$base,\"scope_extra\":true}")))
        assertEquals(unavailable, plenipoMandateDomainOrNull(payload("{$base}", extra = ""","note":"x"""")))
        assertEquals(unavailable, plenipoMandateDomainOrNull(payload("{$base,\"limits\":{\"currency\":\"EUR\",\"daily\":5}}")))
        assertEquals(unavailable, plenipoMandateDomainOrNull(payload("{$base,\"limits\":{\"currency\":\"EUR\",\"total\":\"5\"}}")))
        assertEquals(unavailable, plenipoMandateDomainOrNull(payload("{$base,\"limits\":{\"currency\":\"EUR\",\"total\":-5}}")))
        assertEquals(unavailable, plenipoMandateDomainOrNull(payload("{$base,\"counterparties\":[]}")))
        assertEquals(unavailable, plenipoMandateDomainOrNull(payload("""{"v":"0.2","id":"x","agent":{},"actions":["a"],"nbf":1,"exp":2}""")))
        // A numeric version is not the 0.1 format, whatever its value.
        assertEquals(unavailable, plenipoMandateDomainOrNull(payload("""{"v":1,"id":"x","agent":{},"actions":["a"],"nbf":1,"exp":2}""")))
        assertEquals(unavailable, plenipoMandateDomainOrNull(payload("""{"v":"0.1","id":"x","agent":{},"actions":[],"nbf":1,"exp":2}""")))
        assertEquals(unavailable, plenipoMandateDomainOrNull(payload("""{"v":"0.1","id":"x","agent":{},"actions":["a"],"nbf":5,"exp":2}""")))
        assertEquals(unavailable, plenipoMandateDomainOrNull(payload("""{"v":"0.1","id":"x","agent":{},"actions":["a"],"nbf":1.5,"exp":2}""")))
    }

    @Test
    fun `maps the limits per day, week and month`() {
        fun limitsOf(limits: String) = plenipoMandateDomainOrNull(
            payload("""{"v":"0.1","id":"m-0.15","agent":{"jwk":{}},"actions":["payments.transfer"],"limits":$limits,"nbf":1,"exp":2}""")
        )
        val all = limitsOf("""{"currency":"EUR","total":27000,"per_day":5000,"per_week":7000,"per_month":9000}""")
            as PresentationTransactionDataDomain.PlenipoMandate
        assertEquals(
            PlenipoLimitsDomain(currency = "EUR", perOperation = null, total = 27000, perDay = 5000, perWeek = 7000, perMonth = 9000),
            all.limits,
        )
        val monthOnly = limitsOf("""{"currency":"EUR","per_month":9000}""") as PresentationTransactionDataDomain.PlenipoMandate
        assertEquals(9000L, monthOnly.limits?.perMonth)
        val unavailable = PresentationTransactionDataDomain.Unavailable
        assertEquals(unavailable, limitsOf("""{"currency":"EUR","per_month":-1}"""))
        assertEquals(unavailable, limitsOf("""{"currency":"EUR","per_day":"5000"}"""))
        // A period the specification does not define is declined, not left out of the screen.
        assertEquals(unavailable, limitsOf("""{"currency":"EUR","per_month":9000,"per_year":90000}"""))
    }

    @Test
    fun `maps payee accounts, the number of payments and the confirmation threshold`() {
        val mapped = plenipoMandateDomainOrNull(
            payload(
                """{"v":"0.1","id":"m-0.11","agent":{"jwk":{}},"actions":["payments.transfer"],
                "counterparties":["lumen-energia.example"],
                "accounts":[{"iban":"IT60X0542811101000000123456","name":"Lumen Energia S.p.A."}],
                "limits":{"currency":"EUR","per_operation":15000,"total":40000,"max_operations":3,"confirm_above":5000},
                "nbf":1,"exp":2}"""
            )
        ) as PresentationTransactionDataDomain.PlenipoMandate
        assertEquals(listOf(PlenipoAccountDomain(iban = "IT60X0542811101000000123456", name = "Lumen Energia S.p.A.")), mapped.accounts)
        assertEquals(
            PlenipoLimitsDomain(currency = "EUR", perOperation = 15000, total = 40000, maxOperations = 3, confirmAbove = 5000),
            mapped.limits,
        )
    }

    @Test
    fun `a wallet confirmation of one payment is shown, not declined`() {
        // The one-time mandate of docs/spec.md section 6.2, as createPaymentConfirmation builds it.
        val mapped = plenipoMandateDomainOrNull(
            payload(
                """{"v":"0.1","id":"c0nf1rm-1","agent":{"jwk":{}},"actions":["payments.transfer"],
                "counterparties":["acquaviva.example"],
                "accounts":[{"iban":"IT60X0542811101000000123456","name":"Acquaviva S.r.l."}],
                "limits":{"currency":"EUR","per_operation":18000,"total":18000,"max_operations":1},
                "nbf":1,"exp":301,"purpose":"Confirm one payment of 180.00 EUR to acquaviva.example"}"""
            )
        )
        assertTrue(mapped is PresentationTransactionDataDomain.PlenipoMandate)
        assertEquals(1L, (mapped as PresentationTransactionDataDomain.PlenipoMandate).limits?.maxOperations)
    }

    @Test
    fun `a payee account the bank would not compare as shown is declined`() {
        val unavailable = PresentationTransactionDataDomain.Unavailable
        fun withAccounts(accounts: String, limits: String = "") = payload(
            """{"v":"0.1","id":"x","agent":{"jwk":{}},"actions":["a"],"accounts":$accounts$limits,"nbf":1,"exp":2}"""
        )
        val good = """{"iban":"IT60X0542811101000000123456","name":"Lumen"}"""
        assertEquals(unavailable, plenipoMandateDomainOrNull(withAccounts("[]")))
        // Wrong check digits, spaces, lowercase: not the electronic form the verifier compares.
        assertEquals(unavailable, plenipoMandateDomainOrNull(withAccounts("""[{"iban":"IT61X0542811101000000123456","name":"Lumen"}]""")))
        assertEquals(unavailable, plenipoMandateDomainOrNull(withAccounts("""[{"iban":"IT60 X054 2811 1010 0000 0123 456","name":"Lumen"}]""")))
        assertEquals(unavailable, plenipoMandateDomainOrNull(withAccounts("""[{"iban":"it60x0542811101000000123456","name":"Lumen"}]""")))
        // A right-to-left override or a zero-width character makes the person read another name.
        assertEquals(unavailable, plenipoMandateDomainOrNull(withAccounts("""[{"iban":"IT60X0542811101000000123456","name":"Lumen\u202Eanigre"}]""")))
        assertEquals(unavailable, plenipoMandateDomainOrNull(withAccounts("""[{"iban":"IT60X0542811101000000123456","name":"Lu\u200Bmen"}]""")))
        assertEquals(unavailable, plenipoMandateDomainOrNull(withAccounts("""[{"iban":"IT60X0542811101000000123456","name":" Lumen"}]""")))
        assertEquals(unavailable, plenipoMandateDomainOrNull(withAccounts("""[{"iban":"IT60X0542811101000000123456","name":""}]""")))
        assertEquals(unavailable, plenipoMandateDomainOrNull(withAccounts("""[{"iban":"IT60X0542811101000000123456","name":"Lumen","bic":"X"}]""")))
        assertEquals(unavailable, plenipoMandateDomainOrNull(withAccounts("[$good,$good]")))
        assertEquals(unavailable, plenipoMandateDomainOrNull(withAccounts("[$good]", ""","limits":{"currency":"EUR","max_operations":0}""")))
        assertEquals(unavailable, plenipoMandateDomainOrNull(withAccounts("[$good]", ""","limits":{"currency":"EUR","max_operations":1000001}""")))
        assertEquals(unavailable, plenipoMandateDomainOrNull(withAccounts("[$good]", ""","limits":{"currency":"EUR","confirm_above":-1}""")))
        assertEquals(unavailable, plenipoMandateDomainOrNull(withAccounts("[$good]", ""","limits":{"currency":"EUR"}""")))
    }

    @Test
    fun `checks the IBAN as ISO 13616 does`() {
        assertTrue(isValidIban("IT60X0542811101000000123456"))
        assertTrue(isValidIban("DE89370400440532013000"))
        assertFalse(isValidIban("DE89370400440532013001"))
        assertFalse(isValidIban("IT60X05428111010000001234"))
    }
}
