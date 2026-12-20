/*
 * Copyright (c) 2026 European Commission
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

package eu.europa.ec.corelogic.model

/** Display metadata shared by live requests and recorded presentations. */
sealed interface PresentationTransactionDataDomain {
    /**
     * A QES approval. Every field is shown to the user: the approval sent back is a hash of the
     * whole transaction data, so all of it is bound.
     */
    data class QesApproval(
        val displayName: String?,
        val credentialIds: List<String>,
        val credentialId: String?,
        val signatureQualifier: String?,
        val numSignatures: Int,
        val hashAlgorithmOid: String,
        val documentDigests: List<QesDocumentDigestDomain>,
        val locations: List<String> = emptyList(),
        val transactionDataHashAlgorithms: List<String> = emptyList(),
    ) : PresentationTransactionDataDomain

    /** A QES request; as with [QesApproval], every field is shown. */
    data class Qes(
        val displayName: String?,
        val credentialIds: List<String>,
        val signatureRequests: List<QesSignatureRequestDomain>,
        val transactionDataHashAlgorithms: List<String> = emptyList(),
    ) : PresentationTransactionDataDomain

    /**
     * A Plenipo mandate (`plenipo_mandate`): what an AI agent may do on the person's behalf. The
     * verifier binds the exact bytes, so every field that limits the agent is shown; a mandate with a
     * field this build does not know is mapped to [Unavailable] and the request is declined.
     */
    data class PlenipoMandate(
        val mandateId: String,
        val purpose: String?,
        val actions: List<String>,
        /** Empty when the mandate allows any counterparty. */
        val counterparties: List<String>,
        /** Payee accounts (IBAN and holder); empty when the mandate allows any account. */
        val accounts: List<PlenipoAccountDomain> = emptyList(),
        val limits: PlenipoLimitsDomain?,
        /** Seconds since the epoch. */
        val notBefore: Long,
        val expiresAt: Long,
        /** Null when the agent may not delegate. */
        val maxDelegationDepth: Int?,
        val legalPrincipal: PlenipoLegalPrincipalDomain?,
        val transactionDataHashAlgorithms: List<String> = emptyList(),
    ) : PresentationTransactionDataDomain

    data object Unavailable : PresentationTransactionDataDomain
}

/** Amounts in ISO 4217 minor units. */
data class PlenipoLimitsDomain(
    val currency: String,
    val perOperation: Long?,
    val total: Long?,
    /** The most that can be spent in one calendar day, week (from Monday) and month, in UTC. */
    val perDay: Long? = null,
    val perWeek: Long? = null,
    val perMonth: Long? = null,
    /** Number of calls that move money allowed under the mandate. */
    val maxOperations: Long? = null,
    /** A payment above this amount needs the person's confirmation in the wallet. */
    val confirmAbove: Long? = null,
)

/** A payee account: an IBAN in electronic form and the name of its holder. */
data class PlenipoAccountDomain(
    val iban: String,
    val name: String,
)

data class PlenipoLegalPrincipalDomain(
    val euid: String,
    val role: String?,
)

data class QesDocumentDigestDomain(
    val label: String?,
    val hash: String,
    val hashType: String,
    val signedProperties: List<SigningAttributeDomain>?,
    val href: String?,
    val checksum: DocumentChecksumDomain?,
    val oneTimePassword: String?,
    val circumstantialData: String? = null,
    val accessMode: String? = null,
)

data class QesSignatureRequestDomain(
    val label: String?,
    val signatureQualifier: String,
    val responseUri: String?,
    val signatureFormat: String?,
    val conformanceLevel: String?,
    val signedProperties: List<SigningAttributeDomain>?,
    val href: String?,
    val checksum: DocumentChecksumDomain?,
    val oneTimePassword: String?,
    val signedEnvelopeProperty: String? = null,
    val referenceUri: String? = null,
    val circumstantialData: String? = null,
    val signAlgo: String? = null,
    val signAlgoParams: String? = null,
    val accessMode: String? = null,
    val inlineDocument: QesInlineDocumentDomain? = null,
)

/**
 * A document the request carries itself rather than by reference: its [documentType] (`sod`, the
 * original document, or `sfd`, a formatted one) and its size, null when the content is not valid
 * Base64. The content is not kept.
 */
data class QesInlineDocumentDomain(
    val documentType: String,
    val sizeInBytes: Int?,
)

/** Expected document checksum, not a verification result. */
data class DocumentChecksumDomain(
    val value: String,
    val algorithmOid: String,
)

data class SigningAttributeDomain(
    val name: String,
    val value: String?,
)