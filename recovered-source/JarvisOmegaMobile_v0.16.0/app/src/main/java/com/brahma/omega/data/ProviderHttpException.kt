package com.brahma.omega.data

import org.json.JSONObject

internal enum class ProviderFailureKind {
    INVALID_REQUEST,
    AUTHENTICATION,
    PERMISSION_OR_PROJECT_ACCESS,
    MODEL_OR_ENDPOINT_NOT_FOUND,
    QUOTA_OR_RATE_LIMIT,
    PROVIDER_UNAVAILABLE,
    OTHER_HTTP_ERROR
}

/** Provider error with bounded, redacted details; never stores the request body or credentials. */
internal class ProviderHttpException private constructor(
    val provider: String,
    val httpStatus: Int,
    val providerStatus: String?,
    val failureKind: ProviderFailureKind,
    val requestId: String?,
    safeDetail: String?
) : IllegalStateException(buildMessage(provider, httpStatus, providerStatus, failureKind, requestId, safeDetail)) {
    companion object {
        private const val MAX_DETAIL_CHARS = 400
        private const val MAX_ERROR_CHARS = 1000

        fun from(provider: String, httpStatus: Int, body: String, requestId: String?): ProviderHttpException {
            val error = runCatching { JSONObject(body).optJSONObject("error") }.getOrNull()
            val status = error?.optString("status")?.takeIf { it.isNotBlank() && it != "null" }?.take(80)
            val detail = error?.optString("message")?.takeIf { it.isNotBlank() && it != "null" }
                ?.let(::redact)?.take(MAX_DETAIL_CHARS)
            return ProviderHttpException(
                provider = provider.take(40),
                httpStatus = httpStatus,
                providerStatus = status,
                failureKind = classify(httpStatus),
                requestId = requestId?.takeIf { it.isNotBlank() }?.let(::redact)?.take(100),
                safeDetail = detail
            )
        }

        internal fun classify(status: Int): ProviderFailureKind = when (status) {
            400 -> ProviderFailureKind.INVALID_REQUEST
            401 -> ProviderFailureKind.AUTHENTICATION
            403 -> ProviderFailureKind.PERMISSION_OR_PROJECT_ACCESS
            404 -> ProviderFailureKind.MODEL_OR_ENDPOINT_NOT_FOUND
            408, 425, in 500..599 -> ProviderFailureKind.PROVIDER_UNAVAILABLE
            429 -> ProviderFailureKind.QUOTA_OR_RATE_LIMIT
            else -> ProviderFailureKind.OTHER_HTTP_ERROR
        }

        private fun redact(value: String): String {
            var safe = value
            safe = safe.replace(Regex("(?i)AIza[0-9A-Za-z_-]{20,}"), "[REDACTED]")
            safe = safe.replace(Regex("(?i)(Bearer\\s+)[A-Za-z0-9._~+/-]+=*"), "$1[REDACTED]")
            safe = safe.replace(Regex("(?i)(api[_ -]?key\\s*[:=]\\s*)[^\\s,;]+"), "$1[REDACTED]")
            return safe.replace(Regex("[\\r\\n\\t]+"), " ").trim()
        }

        private fun buildMessage(
            provider: String,
            httpStatus: Int,
            providerStatus: String?,
            kind: ProviderFailureKind,
            requestId: String?,
            detail: String?
        ): String = buildString {
            append(provider)
            append(" request failed (HTTP ")
            append(httpStatus)
            append("): ")
            append(when (kind) {
                ProviderFailureKind.INVALID_REQUEST -> "The provider rejected the request format or parameters."
                ProviderFailureKind.AUTHENTICATION -> "The API key was rejected. Check that it is valid and enabled."
                ProviderFailureKind.PERMISSION_OR_PROJECT_ACCESS -> "The API project or key does not have permission to use this service or model."
                ProviderFailureKind.MODEL_OR_ENDPOINT_NOT_FOUND -> "The model or endpoint was not found. Verify the model ID and project access."
                ProviderFailureKind.QUOTA_OR_RATE_LIMIT -> "The provider quota or rate limit was reached."
                ProviderFailureKind.PROVIDER_UNAVAILABLE -> "The provider is temporarily unavailable. Try again later."
                ProviderFailureKind.OTHER_HTTP_ERROR -> "The provider returned an HTTP error."
            })
            if (!providerStatus.isNullOrBlank()) append(" Provider status: ").append(providerStatus).append(".")
            if (!detail.isNullOrBlank()) append(" Detail: ").append(detail)
            if (!requestId.isNullOrBlank()) append(" Request ID: ").append(requestId).append(".")
        }.take(MAX_ERROR_CHARS)
    }
}
