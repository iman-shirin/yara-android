package com.yara.assistant

import org.junit.Assert.assertEquals
import org.junit.Test

class YaraSpeechRecognitionPolicyTest {
    @Test
    fun onDeviceRecognitionIsPreferredEvenWhenRemoteIsAllowed() {
        assertEquals(
            SpeechRecognitionMode.ON_DEVICE,
            YaraSpeechRecognitionPolicy.select(
                apiLevel = 34,
                onDeviceAvailable = true,
                remoteAllowed = true
            )
        )
    }

    @Test
    fun remoteRecognitionRequiresExplicitOptInWhenOnDeviceIsUnavailable() {
        assertEquals(
            SpeechRecognitionMode.UNAVAILABLE,
            YaraSpeechRecognitionPolicy.select(
                apiLevel = 34,
                onDeviceAvailable = false,
                remoteAllowed = false
            )
        )
        assertEquals(
            SpeechRecognitionMode.REMOTE,
            YaraSpeechRecognitionPolicy.select(
                apiLevel = 34,
                onDeviceAvailable = false,
                remoteAllowed = true
            )
        )
    }

    @Test
    fun olderAndroidRequiresExplicitRemoteOptIn() {
        assertEquals(
            SpeechRecognitionMode.UNAVAILABLE,
            YaraSpeechRecognitionPolicy.select(
                apiLevel = 30,
                onDeviceAvailable = true,
                remoteAllowed = false
            )
        )
        assertEquals(
            SpeechRecognitionMode.REMOTE,
            YaraSpeechRecognitionPolicy.select(
                apiLevel = 30,
                onDeviceAvailable = false,
                remoteAllowed = true
            )
        )
    }
}
