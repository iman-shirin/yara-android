package com.yara.assistant

import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class PrivateEndpointPolicyTest {
    @Test
    fun acceptsHttpsEndpointsRegardlessOfHost() {
        assertNull(PrivateEndpointPolicy.validationError("https://api.example.com/v1"))
    }

    @Test
    fun acceptsHttpOnlyForLoopbackAndPrivateNetworks() {
        listOf(
            "http://localhost:11434/v1",
            "http://127.0.0.1:11434/v1",
            "http://10.0.0.8:11434/v1",
            "http://172.16.0.4:11434/v1",
            "http://172.31.255.9:11434/v1",
            "http://192.168.1.20:11434/v1",
            "http://100.100.100.100:11434/v1",
            "http://ollama.local:11434/v1"
        ).forEach { url ->
            assertNull("$url should be allowed", PrivateEndpointPolicy.validationError(url))
        }
    }

    @Test
    fun rejectsCleartextPublicHostsAndUnsupportedSchemes() {
        assertNotNull(PrivateEndpointPolicy.validationError("http://api.example.com/v1"))
        assertNotNull(PrivateEndpointPolicy.validationError("http://8.8.8.8/v1"))
        assertNotNull(PrivateEndpointPolicy.validationError("ftp://192.168.1.20/model"))
    }

    @Test
    fun rejectsMalformedUrlsAndPublicIpv4Ranges() {
        assertNotNull(PrivateEndpointPolicy.validationError("not a url"))
        assertNotNull(PrivateEndpointPolicy.validationError("http://172.32.0.1:11434/v1"))
        assertNotNull(PrivateEndpointPolicy.validationError("http://192.0.2.10:11434/v1"))
        assertNotNull(PrivateEndpointPolicy.validationError("http://100.128.0.1:11434/v1"))
    }
    @Test
    fun acceptsIpv6LoopbackAndLocalAddresses() {
        listOf(
            "http://[::1]:11434/v1",
            "http://[fd00::1]:11434/v1",
            "http://[fe80::1]:11434/v1"
        ).forEach { url ->
            assertNull("$url should be allowed", PrivateEndpointPolicy.validationError(url))
        }
    }

    @Test
    fun rejectsCredentialsQueryFragmentsAndInvalidPortsInBaseUrl() {
        assertNotNull(PrivateEndpointPolicy.validationError("http://user:pass@192.168.1.20:11434/v1"))
        assertNotNull(PrivateEndpointPolicy.validationError("https://api.example.com/v1?token=secret"))
        assertNotNull(PrivateEndpointPolicy.validationError("https://api.example.com/v1#fragment"))
        assertNotNull(PrivateEndpointPolicy.validationError("http://192.168.1.20:70000/v1"))
    }

}
