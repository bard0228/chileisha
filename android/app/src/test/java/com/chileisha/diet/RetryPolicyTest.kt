package com.chileisha.diet

import com.chileisha.diet.worker.RetryClassifier
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class RetryPolicyTest {

    @Test
    fun transientNetworkErrors_triggerAutoRetryUnderLimit() {
        assertTrue(RetryClassifier.shouldRetry(UnknownHostException("Unable to resolve host"), runAttemptCount = 0))
        assertTrue(RetryClassifier.shouldRetry(SocketTimeoutException("timeout"), runAttemptCount = 2))
        assertFalse(RetryClassifier.shouldRetry(UnknownHostException("Unable to resolve host"), runAttemptCount = 3))
    }

    @Test
    fun configOrAuthErrors_failImmediatelyWithoutRetry() {
        assertFalse(RetryClassifier.shouldRetry(IllegalStateException("Gemini HTTP 404: model not found"), runAttemptCount = 0))
        assertFalse(RetryClassifier.shouldRetry(IllegalArgumentException("尚未設定 Gemini API Key"), runAttemptCount = 0))
    }
}
