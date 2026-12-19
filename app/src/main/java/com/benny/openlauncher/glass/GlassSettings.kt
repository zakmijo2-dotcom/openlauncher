package com.benny.openlauncher.glass

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Immutable snapshot of the liquid-glass appearance settings. */
data class GlassConfig(
    val enabled: Boolean = true,
    val blur: Int = 18,
    val opacity: Int = 28,
    val radiusDp: Int = 28,
    val border: Boolean = true,
)

/**
 * Liquid-glass appearance settings, stored in the app's "app" prefs file.
 *
 * The [SharedPreferences] instance is cached after the first call (any entry
 * point lazily initializes it) and kept strongly referenced together with its
 * change listener, so [config] always reflects the latest persisted values.
 * The static-looking API is preserved for Java callers via [JvmStatic]/[JvmField].
 */
object GlassSettings {

    @JvmField
    val KEY_ENABLED: String = "glass_enabled"

    @JvmField
    val KEY_BLUR: String = "glass_blur"

    @JvmField
    val KEY_OPACITY: String = "glass_opacity"

    @JvmField
    val KEY_RADIUS: String = "glass_radius"

    @JvmField
    val KEY_BORDER: String = "glass_border"

    private const val PREFS_NAME = "app"

    private val _config = MutableStateFlow(GlassConfig())

    /** Hot stream of the current settings; emits on every relevant prefs change. */
    val config: StateFlow<GlassConfig> = _config.asStateFlow()

    @Volatile
    private var cachedPrefs: SharedPreferences? = null

    // Strongly held by this object: SharedPreferences only keeps a weak
    // reference to its listeners, so a local listener would be GC'd.
    private val listener =
        SharedPreferences.OnSharedPreferenceChangeListener { prefs, key ->
            when (key) {
                null, KEY_ENABLED, KEY_BLUR, KEY_OPACITY, KEY_RADIUS, KEY_BORDER ->
                    _config.value = read(prefs)
            }
        }

    /** Eagerly initialize the cache and [config]; optional, any call does it lazily. */
    @JvmStatic
    fun init(context: Context) {
        prefs(context)
    }

    @JvmStatic
    fun prefs(context: Context): SharedPreferences {
        cachedPrefs?.let { return it }
        return synchronized(this) {
            cachedPrefs?.let { return@synchronized it }
            val appContext = context.applicationContext ?: context
            val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            // Register before reading so no change can slip between the two.
            prefs.registerOnSharedPreferenceChangeListener(listener)
            _config.value = read(prefs)
            cachedPrefs = prefs
            prefs
        }
    }

    @JvmStatic
    fun enabled(context: Context): Boolean {
        prefs(context)
        return _config.value.enabled
    }

    @JvmStatic
    fun blur(context: Context): Int {
        prefs(context)
        return _config.value.blur
    }

    @JvmStatic
    fun opacity(context: Context): Int {
        prefs(context)
        return _config.value.opacity
    }

    @JvmStatic
    fun radiusDp(context: Context): Int {
        prefs(context)
        return _config.value.radiusDp
    }

    @JvmStatic
    fun border(context: Context): Boolean {
        prefs(context)
        return _config.value.border
    }

    private fun read(prefs: SharedPreferences): GlassConfig = GlassConfig(
        enabled = prefs.getBoolean(KEY_ENABLED, true),
        blur = prefs.getInt(KEY_BLUR, 18).coerceIn(0, 40),
        opacity = prefs.getInt(KEY_OPACITY, 28).coerceIn(0, 90),
        radiusDp = prefs.getInt(KEY_RADIUS, 28).coerceIn(0, 48),
        border = prefs.getBoolean(KEY_BORDER, true),
    )
}
