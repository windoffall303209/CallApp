package com.example.touchapplauncher.voice.matching

import com.example.touchapplauncher.data.VoiceSampleEntity
import com.example.touchapplauncher.voice.audio.RecordedAudio
import com.example.touchapplauncher.voice.mfcc.MfccCodec
import com.example.touchapplauncher.voice.mfcc.MfccExtractor

class VoiceSearchEngine(
    private val mfccExtractor: MfccExtractor = MfccExtractor(),
    private val dtwMatcher: DtwMatcher = DtwMatcher(),
    private val scoreNormalizer: ScoreNormalizer = ScoreNormalizer()
) {
    fun extractForStorage(audio: RecordedAudio): Array<FloatArray> {
        return mfccExtractor.extract(audio.samples)
    }

    fun search(audio: RecordedAudio, samples: List<VoiceSampleEntity>): VoiceSearchResult {
        if (samples.isEmpty() || audio.samples.isEmpty()) {
            return VoiceSearchResult.NoMatch(emptyList())
        }

        val queryMfcc = mfccExtractor.extract(audio.samples)
        if (queryMfcc.isEmpty()) return VoiceSearchResult.NoMatch(emptyList())

        val durationFiltered = samples.filter { sample ->
            val ratio = audio.durationMs.toFloat() / sample.durationMs.coerceAtLeast(1L)
            ratio in MIN_DURATION_RATIO..MAX_DURATION_RATIO
        }.ifEmpty { samples }

        val bestByTarget = linkedMapOf<String, VoiceCandidate>()
        var bestDistance = Float.POSITIVE_INFINITY

        durationFiltered.forEach { sample ->
            val sampleMfcc = runCatching { MfccCodec.decode(sample.mfccBlob) }.getOrDefault(emptyArray())
            if (sampleMfcc.isEmpty()) return@forEach
            val distance = dtwMatcher.distance(queryMfcc, sampleMfcc, bestDistance * EARLY_ABANDON_MARGIN)
            val score = scoreNormalizer.toScore(distance)
            val candidate = VoiceCandidate(
                sampleId = sample.id,
                packageName = sample.targetPackageName,
                appName = sample.targetName,
                score = score,
                distance = distance
            )
            if (distance < bestDistance) bestDistance = distance
            val old = bestByTarget[sample.targetPackageName]
            if (old == null || candidate.score > old.score) {
                bestByTarget[sample.targetPackageName] = candidate
            }
        }

        val ranked = bestByTarget.values.sortedWith(
            compareByDescending<VoiceCandidate> { it.score }.thenBy { it.distance }
        )
        if (ranked.isEmpty()) return VoiceSearchResult.NoMatch(emptyList())

        val safe = ranked.filter { it.score >= SAFE_ZONE_MIN }
        if (safe.isEmpty()) return VoiceSearchResult.NoMatch(ranked.take(MAX_VISIBLE_CANDIDATES))

        if (safe.size == 1) {
            val best = safe.first()
            val second = ranked.getOrNull(1)
            if (best.score >= DIRECT_SCORE_MIN && (second == null || best.score - second.score >= DIRECT_MARGIN)) {
                return VoiceSearchResult.DirectMatch(best, candidates = ranked.take(MAX_VISIBLE_CANDIDATES))
            }

            val adaptiveWindow = 100f - best.score
            val secondaryThreshold = best.score - adaptiveWindow
            val adaptiveCandidates = ranked.filter { it.score >= secondaryThreshold }
            return if (adaptiveCandidates.size > 1) {
                VoiceSearchResult.ReducedMenu(adaptiveCandidates)
            } else {
                VoiceSearchResult.DirectMatch(best, learn = false, candidates = ranked.take(MAX_VISIBLE_CANDIDATES))
            }
        }

        return VoiceSearchResult.TargetGroup(safe.take(MAX_GROUP_CANDIDATES))
    }

    companion object {
        private const val MIN_DURATION_RATIO = 0.5f
        private const val MAX_DURATION_RATIO = 2.0f
        private const val SAFE_ZONE_MIN = 85f
        private const val DIRECT_SCORE_MIN = 90f
        private const val MAX_VISIBLE_CANDIDATES = 10
        private const val MAX_GROUP_CANDIDATES = 5
        private const val DIRECT_MARGIN = 6f
        private const val EARLY_ABANDON_MARGIN = 1.25f
    }
}
