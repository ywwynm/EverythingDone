package com.ywwynm.everythingdone.speech

import android.content.Context

object SpeechPreferences {
    private fun prefs(context: Context) = context.getSharedPreferences("offline-speech", Context.MODE_PRIVATE)
    fun enabled(context: Context) = prefs(context).getBoolean("enabled", false)
    fun setEnabled(context: Context, enabled: Boolean) { prefs(context).edit().putBoolean("enabled", enabled).apply() }
    fun saveAudio(context: Context) = prefs(context).getBoolean("save-audio", false)
    fun setSaveAudio(context: Context, save: Boolean) { prefs(context).edit().putBoolean("save-audio", save).apply() }
    fun variant(context: Context) = SpeechVariant.entries.firstOrNull { it.chunkMs == prefs(context).getInt("chunk-ms", 480) } ?: SpeechVariant.MS480
    fun setVariant(context: Context, variant: SpeechVariant) { prefs(context).edit().putInt("chunk-ms", variant.chunkMs).apply() }
}
