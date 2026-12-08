package com.rosha.assistant.engine

enum class RoshaCapability { TEXT, IMAGE_INPUT, AUDIO_INPUT, TOOL_CALLING, STRUCTURED_OUTPUT, STREAMING }
enum class RoshaDataBoundary { DEVICE_ONLY, PRIVATE_ENDPOINT, APPROVED_CLOUD }
enum class RoshaCostBand { ZERO, LOW, STANDARD, HIGH }

data class RoshaModelDescriptor(
    val id: String,
    val providerId: String,
    val capabilities: Set<RoshaCapability>,
    val contextWindowTokens: Int,
    val dataBoundary: RoshaDataBoundary,
    val costBand: RoshaCostBand,
    val estimatedLatencyMillis: Long,
    val enabled: Boolean = true
) {
    init {
        require(id.isNotBlank() && providerId.isNotBlank())
        require(contextWindowTokens > 0)
        require(estimatedLatencyMillis >= 0)
    }
}

data class RoshaModelRequest(
    val requiredCapabilities: Set<RoshaCapability> = setOf(RoshaCapability.TEXT),
    val minimumContextTokens: Int = 1,
    val allowedBoundaries: Set<RoshaDataBoundary>,
    val maximumCost: RoshaCostBand = RoshaCostBand.HIGH,
    val preferPrivateExecution: Boolean = true
) {
    init {
        require(minimumContextTokens > 0)
        require(allowedBoundaries.isNotEmpty())
    }
}

/** Selects by declared capabilities and explicit data policy, never by hard-coded vendor names. */
class RoshaModelCatalog(models: Collection<RoshaModelDescriptor>) {
    private val descriptors = models.associateBy { it.id }

    init { require(descriptors.size == models.size) { "Duplicate model id" } }

    fun select(request: RoshaModelRequest): RoshaModelDescriptor? =
        descriptors.values
            .asSequence()
            .filter { it.enabled }
            .filter { it.capabilities.containsAll(request.requiredCapabilities) }
            .filter { it.contextWindowTokens >= request.minimumContextTokens }
            .filter { it.dataBoundary in request.allowedBoundaries }
            .filter { it.costBand.ordinal <= request.maximumCost.ordinal }
            .sortedWith(
                compareByDescending<RoshaModelDescriptor> {
                    boundaryPreference(it.dataBoundary, request.preferPrivateExecution)
                }.thenBy { it.costBand.ordinal }
                    .thenBy { it.estimatedLatencyMillis }
                    .thenByDescending { it.contextWindowTokens }
                    .thenBy { it.id }
            )
            .firstOrNull()

    fun find(modelId: String): RoshaModelDescriptor? = descriptors[modelId]

    private fun boundaryPreference(boundary: RoshaDataBoundary, preferPrivate: Boolean): Int =
        if (preferPrivate) when (boundary) {
            RoshaDataBoundary.DEVICE_ONLY -> 3
            RoshaDataBoundary.PRIVATE_ENDPOINT -> 2
            RoshaDataBoundary.APPROVED_CLOUD -> 1
        } else when (boundary) {
            RoshaDataBoundary.APPROVED_CLOUD -> 3
            RoshaDataBoundary.PRIVATE_ENDPOINT -> 2
            RoshaDataBoundary.DEVICE_ONLY -> 1
        }
}
