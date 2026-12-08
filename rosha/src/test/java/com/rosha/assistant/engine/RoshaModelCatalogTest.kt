package com.rosha.assistant.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RoshaModelCatalogTest {
    private val local = RoshaModelDescriptor(
        "edge-text", "edge", setOf(RoshaCapability.TEXT), 8_000,
        RoshaDataBoundary.DEVICE_ONLY, RoshaCostBand.ZERO, 80
    )
    private val cloud = RoshaModelDescriptor(
        "cloud-text", "cloud", setOf(RoshaCapability.TEXT, RoshaCapability.TOOL_CALLING), 64_000,
        RoshaDataBoundary.APPROVED_CLOUD, RoshaCostBand.LOW, 400
    )

    @Test fun privacyBoundaryExcludesCloudEvenWhenCloudHasMoreCapabilities() {
        val catalog = RoshaModelCatalog(listOf(local, cloud))
        val selected = catalog.select(
            RoshaModelRequest(
                requiredCapabilities = setOf(RoshaCapability.TEXT),
                allowedBoundaries = setOf(RoshaDataBoundary.DEVICE_ONLY)
            )
        )
        assertEquals("edge-text", selected?.id)
    }

    @Test fun requiredCapabilitiesAreEnforced() {
        val catalog = RoshaModelCatalog(listOf(local))
        val selected = catalog.select(
            RoshaModelRequest(
                requiredCapabilities = setOf(RoshaCapability.TEXT, RoshaCapability.TOOL_CALLING),
                allowedBoundaries = setOf(RoshaDataBoundary.DEVICE_ONLY)
            )
        )
        assertNull(selected)
    }

    @Test fun privateExecutionIsPreferredWhenBothAreAllowed() {
        val catalog = RoshaModelCatalog(listOf(cloud, local))
        val selected = catalog.select(
            RoshaModelRequest(allowedBoundaries = RoshaDataBoundary.entries.toSet())
        )
        assertEquals("edge-text", selected?.id)
    }
}
