package com.ggspace.free

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.map

val COLORS = intArrayOf(0xFF39FF88.toInt(), 0xFFFF3355.toInt(), 0xFF3399FF.toInt(), 0xFFB44CFF.toInt(), -1)

data class State(
    val on: Boolean = true, val shape: Int = 0, val color: Int = 0,
    val size: Float = 28f, val thick: Float = 2f, val alpha: Float = 1f,
    val x: Float = 0f, val y: Float = 0f,
    val added: Set<String> = emptySet(), val removed: Set<String> = emptySet()
)

private val Context.store by preferencesDataStore("gg")
private val ON = booleanPreferencesKey("on")
private val SHAPE = intPreferencesKey("shape")
private val COLOR = intPreferencesKey("color")
private val SIZE = floatPreferencesKey("size")
private val THICK = floatPreferencesKey("thick")
private val ALPHA = floatPreferencesKey("alpha")
private val X = floatPreferencesKey("x")
private val Y = floatPreferencesKey("y")
private val ADDED = stringSetPreferencesKey("added")
private val REMOVED = stringSetPreferencesKey("removed")

private fun read(p: Preferences) = State(
    p[ON] ?: true, p[SHAPE] ?: 0, p[COLOR] ?: 0, p[SIZE] ?: 28f, p[THICK] ?: 2f, p[ALPHA] ?: 1f,
    p[X] ?: 0f, p[Y] ?: 0f, p[ADDED] ?: emptySet(), p[REMOVED] ?: emptySet()
)

class Repository(private val c: Context) {
    val state = c.store.data.map(::read)
    suspend fun update(f: (State) -> State) {
        c.store.edit { p ->
            val s = f(read(p))
            p[ON] = s.on; p[SHAPE] = s.shape; p[COLOR] = s.color; p[SIZE] = s.size
            p[THICK] = s.thick; p[ALPHA] = s.alpha; p[X] = s.x; p[Y] = s.y
            p[ADDED] = s.added; p[REMOVED] = s.removed
        }
    }
}
