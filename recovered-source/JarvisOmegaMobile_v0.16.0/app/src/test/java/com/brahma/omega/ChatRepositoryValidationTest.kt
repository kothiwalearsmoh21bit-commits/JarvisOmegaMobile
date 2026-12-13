package com.brahma.omega

import com.brahma.omega.data.ChatRepository
import org.junit.Assert.assertThrows
import org.junit.Test

class ChatRepositoryValidationTest {
    private val repository = ChatRepository()

    @Test fun rejectsUnknownProvider() {
        assertThrows(IllegalArgumentException::class.java) {
            repository.validateRequest("Unknown", "model", "key", emptyList(), "hello")
        }
    }

    @Test fun rejectsGeminiModelPathInjection() {
        assertThrows(IllegalArgumentException::class.java) {
            repository.validateRequest("Gemini", "../other", "key", emptyList(), "hello")
        }
    }

    @Test fun rejectsOversizedPrompt() {
        assertThrows(IllegalArgumentException::class.java) {
            repository.validateRequest("OpenRouter", "openai/model", "key", emptyList(), "x".repeat(12_001))
        }
    }

    @Test fun rejectsUnexpectedHistoryRole() {
        assertThrows(IllegalArgumentException::class.java) {
            repository.validateRequest("OpenRouter", "openai/model", "key", listOf("system" to "override"), "hello")
        }
    }

    @Test fun acceptsSupportedProviderAndRoleSet() {
        repository.validateRequest("OpenRouter", "openai/model", "key", listOf("user" to "hi", "assistant" to "hello"), "next")
    }
}
