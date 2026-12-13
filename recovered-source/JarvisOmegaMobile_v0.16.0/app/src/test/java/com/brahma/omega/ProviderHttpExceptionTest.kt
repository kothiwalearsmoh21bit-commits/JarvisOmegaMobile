package com.brahma.omega

import com.brahma.omega.data.ProviderFailureKind
import com.brahma.omega.data.ProviderHttpException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProviderHttpExceptionTest {
    @Test fun classifiesCommonProviderFailures() {
        assertEquals(ProviderFailureKind.INVALID_REQUEST, ProviderHttpException.classify(400))
        assertEquals(ProviderFailureKind.AUTHENTICATION, ProviderHttpException.classify(401))
        assertEquals(ProviderFailureKind.PERMISSION_OR_PROJECT_ACCESS, ProviderHttpException.classify(403))
        assertEquals(ProviderFailureKind.MODEL_OR_ENDPOINT_NOT_FOUND, ProviderHttpException.classify(404))
        assertEquals(ProviderFailureKind.QUOTA_OR_RATE_LIMIT, ProviderHttpException.classify(429))
        assertEquals(ProviderFailureKind.PROVIDER_UNAVAILABLE, ProviderHttpException.classify(503))
    }

    @Test fun preservesProviderDetailAndRequestId() {
        val error = ProviderHttpException.from(
            "Gemini",
            404,
            """{"error":{"code":404,"message":"Requested model was not found","status":"NOT_FOUND"}}""",
            "request-123"
        )
        assertTrue(error.message.orEmpty().contains("HTTP 404"))
        assertTrue(error.message.orEmpty().contains("NOT_FOUND"))
        assertTrue(error.message.orEmpty().contains("Requested model was not found"))
        assertTrue(error.message.orEmpty().contains("request-123"))
    }

    @Test fun redactsGoogleApiKeyFromProviderDetail() {
        val secret = "AIza" + "A".repeat(35)
        val error = ProviderHttpException.from(
            "Gemini",
            400,
            """{"error":{"message":"Invalid credential $secret"}}""",
            null
        )
        assertFalse(error.message.orEmpty().contains(secret))
        assertTrue(error.message.orEmpty().contains("[REDACTED]"))
    }

    @Test fun boundsUntrustedProviderMessage() {
        val longMessage = "x".repeat(2000)
        val error = ProviderHttpException.from(
            "Gemini",
            400,
            org.json.JSONObject().put("error", org.json.JSONObject().put("message", longMessage)).toString(),
            null
        )
        assertTrue(error.message.orEmpty().length <= 1000)
    }
}
