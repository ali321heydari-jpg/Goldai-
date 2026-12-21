package com.goldai.analyst.analysis

/**
 * Application-level orchestration for the Android research flow.
 *
 * The coordinator is intentionally credential-agnostic: the caller supplies the
 * configured HTTPS gateway client. It validates the mapped provider responses again
 * through the consensus engine and never turns a provider opinion into an order.
 */
data class AiResearchRun(
    val requestId: String,
    val providerResponses: List<AiAnalysisResponse>,
    val providerFailures: Map<AiProviderMode, String>,
    val consensus: AiConsensusResult?,
    val failure: String? = null
) {
    val isComplete: Boolean get() = failure == null
}

class AiResearchCoordinator(
    private val gatewayClient: PadraAiGatewayClient,
    private val maxDataAgeMillis: Long = OfflineTechnicalAnalysisEngine.DEFAULT_MAX_DATA_AGE_MILLIS
) {
    suspend fun analyze(
        input: GatewayAnalysisInput,
        request: AiAnalysisRequest,
        nowMillis: Long
    ): AiResearchRun {
        if (maxDataAgeMillis < 0L) {
            return failed(request.requestId, "حداکثر سن داده معتبر نیست.")
        }
        if (input.validationError() != null) {
            return failed(request.requestId, input.validationError()!!)
        }
        if (request.validationError() != null) {
            return failed(request.requestId, request.validationError()!!)
        }
        if (input.requestId != request.requestId || input.asOfMillis != request.dataAsOfMillis) {
            return failed(request.requestId, "شناسه یا زمان داده درخواست‌ها یکسان نیست.")
        }

        return when (val result = gatewayClient.analyze(input, request, nowMillis)) {
            is GatewayAnalysisResult.Failure -> failed(request.requestId, result.message)
            is GatewayAnalysisResult.Success -> {
                val mapping = result.mapping
                if (mapping.envelopeError != null) {
                    AiResearchRun(
                        requestId = request.requestId,
                        providerResponses = emptyList(),
                        providerFailures = mapping.failedProviders,
                        consensus = null,
                        failure = mapping.envelopeError
                    )
                } else {
                    val assessments = mapping.responses.map { response ->
                        AiAssessment(
                            provider = response.provider.toConsensusProvider(),
                            modelVersion = response.modelVersion,
                            bias = response.bias,
                            generatedAtMillis = response.generatedAtMillis,
                            dataAsOfMillis = response.dataAsOfMillis,
                            confidence = response.confidence,
                            evidenceReferences = response.evidenceIds,
                            limitations = response.limitations
                        )
                    }
                    val consensus = AiConsensusEngine.evaluate(
                        assessments = assessments,
                        nowMillis = nowMillis,
                        maxDataAgeMillis = maxDataAgeMillis
                    )
                    AiResearchRun(
                        requestId = request.requestId,
                        providerResponses = mapping.responses,
                        providerFailures = mapping.failedProviders,
                        consensus = consensus
                    )
                }
            }
        }
    }

    private fun AiProviderMode.toConsensusProvider(): AiProvider = when (this) {
        AiProviderMode.OPENAI -> AiProvider.OPENAI
        AiProviderMode.GEMINI -> AiProvider.GEMINI
        AiProviderMode.PADRA_LOCAL -> AiProvider.PADRA_LOCAL
    }

    private fun failed(requestId: String, message: String) = AiResearchRun(
        requestId = requestId,
        providerResponses = emptyList(),
        providerFailures = emptyMap(),
        consensus = null,
        failure = message
    )
}
