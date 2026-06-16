package com.example.touchapplauncher.voice.matching

data class VoiceCandidate(
    val sampleId: Long,
    val packageName: String,
    val appName: String,
    val score: Float,
    val distance: Float
)

sealed interface VoiceSearchResult {
    val candidates: List<VoiceCandidate>

    data class NoMatch(
        override val candidates: List<VoiceCandidate>,
        val allowLearning: Boolean = true
    ) : VoiceSearchResult

    data class DirectMatch(
        val candidate: VoiceCandidate,
        val learn: Boolean = false,
        override val candidates: List<VoiceCandidate>
    ) : VoiceSearchResult

    data class ReducedMenu(
        override val candidates: List<VoiceCandidate>
    ) : VoiceSearchResult

    data class TargetGroup(
        override val candidates: List<VoiceCandidate>
    ) : VoiceSearchResult
}
