package com.clix.player

import android.media.audiofx.AudioEffect
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.Virtualizer
import java.util.UUID

/** System-reported audio effect availability shared by the Equalizer and Device Capabilities. */
data class AudioEffectSupportSnapshot(
    val equalizer: Boolean,
    val bassBoost: Boolean,
    val virtualizer: Boolean,
    val loudnessEnhancer: Boolean
) {
    fun supportedLabels(): List<String> = buildList {
        if (equalizer) add("Equalizer")
        if (bassBoost) add("Bass Boost")
        if (virtualizer) add("Virtualizer")
        if (loudnessEnhancer) add("Loudness enhancement")
    }
}

object AudioEffectSupport {
    fun detect(): AudioEffectSupportSnapshot {
        val descriptors = runCatching { AudioEffect.queryEffects()?.toList().orEmpty() }.getOrDefault(emptyList())
        fun supports(type: UUID?): Boolean = type != null && descriptors.any { it.type == type }
        val loudnessType = AudioEffect.EFFECT_TYPE_LOUDNESS_ENHANCER
        return AudioEffectSupportSnapshot(
            equalizer = supports(Equalizer.EFFECT_TYPE_EQUALIZER),
            bassBoost = supports(BassBoost.EFFECT_TYPE_BASS_BOOST),
            virtualizer = supports(Virtualizer.EFFECT_TYPE_VIRTUALIZER),
            loudnessEnhancer = supports(loudnessType)
        )
    }
}

internal data class AttachedClixAudioEffects(
    val bassBoost: BassBoost?,
    val virtualizer: Virtualizer?,
    val loudnessEnhancer: LoudnessEnhancer?
)

/** Owns only the additional effects; the equalizer itself remains in ClixEqualizerEffect. */
internal object ClixAuxiliaryAudioEffects {
    private var sessionId: Int = 0
    private var attached: AttachedClixAudioEffects? = null

    @Synchronized
    fun attach(audioSessionId: Int): AttachedClixAudioEffects? {
        if (audioSessionId <= 0) return null
        if (sessionId == audioSessionId && attached != null) return attached
        release()
        val support = AudioEffectSupport.detect()
        val next = AttachedClixAudioEffects(
            bassBoost = if (support.bassBoost) runCatching { BassBoost(0, audioSessionId) }.getOrNull() else null,
            virtualizer = if (support.virtualizer) runCatching { Virtualizer(0, audioSessionId) }.getOrNull() else null,
            loudnessEnhancer = if (support.loudnessEnhancer) runCatching { LoudnessEnhancer(audioSessionId) }.getOrNull() else null
        )
        if (next.bassBoost == null && next.virtualizer == null && next.loudnessEnhancer == null) return null
        sessionId = audioSessionId
        attached = next
        return next
    }

    @Synchronized
    fun release() {
        attached?.let { effects ->
            runCatching { effects.bassBoost?.enabled = false }
            runCatching { effects.virtualizer?.enabled = false }
            runCatching { effects.loudnessEnhancer?.enabled = false }
            runCatching { effects.bassBoost?.release() }
            runCatching { effects.virtualizer?.release() }
            runCatching { effects.loudnessEnhancer?.release() }
        }
        attached = null
        sessionId = 0
    }
}

object ClixEqualizerEffect {
    private var attachedSessionId: Int = 0
    private var attachedEffect: Equalizer? = null

    @Synchronized
    fun attach(sessionId: Int): Equalizer? {
        if (sessionId <= 0) return null
        if (attachedSessionId == sessionId && attachedEffect != null) return attachedEffect
        release()
        return try {
            Equalizer(0, sessionId).apply { enabled = true }.also {
                attachedSessionId = sessionId
                attachedEffect = it
            }
        } catch (_: Exception) {
            attachedSessionId = 0
            attachedEffect = null
            null
        }
    }

    @Synchronized
    fun release() {
        try { attachedEffect?.enabled = false } catch (_: Exception) { }
        try { attachedEffect?.release() } catch (_: Exception) { }
        attachedEffect = null
        attachedSessionId = 0
    }
}
