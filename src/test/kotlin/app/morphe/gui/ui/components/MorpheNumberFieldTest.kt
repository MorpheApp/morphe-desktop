/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.ui.components

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.use
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import java.util.Locale
import javax.swing.JPanel
import kotlin.test.AfterTest
import kotlin.test.assertEquals
import java.awt.event.KeyEvent as AwtKeyEvent

@OptIn(InternalComposeUiApi::class)
class MorpheNumberFieldTest {

    private val defaultLocale: Locale = Locale.getDefault()

    @AfterTest
    fun restoreLocale() {
        Locale.setDefault(defaultLocale)
    }

    @ParameterizedTest
    @CsvSource(
        "en-US, '1.25'",
        "en-US, '1,25'",
        "tr-TR, '1.25'",
        "tr-TR, '1,25'",
        "de-DE, '1,25'",
    )
    fun `typed decimals are applied with either separator`(languageTag: String, typed: String) {
        Locale.setDefault(Locale.forLanguageTag(languageTag))

        assertEquals(1.25f, valueAfterTyping(initial = 0.75f, typed = typed))
    }

    /** Replaces the text of a two decimal field one key at a time and returns the resulting value. */
    private fun valueAfterTyping(initial: Float, typed: String): Float {
        var value by mutableStateOf(initial)
        return ImageComposeScene(width = 66, height = 26) {
            MorpheNumberField(value = value, range = 0f..3f, decimals = 2) { value = it }
        }.use { scene ->
            var frame = 0L
            fun settle() = repeat(3) { scene.render(frame++ * FRAME_NANOS).close() }
            fun press(key: Key) {
                scene.sendKeyEvent(KeyEvent(key, KeyEventType.KeyDown))
                scene.sendKeyEvent(KeyEvent(key, KeyEventType.KeyUp))
                settle()
            }

            settle()
            val insideText = Offset(20f, 8f)
            scene.sendPointerEvent(PointerEventType.Press, insideText)
            scene.sendPointerEvent(PointerEventType.Release, insideText)
            settle()

            repeat(MAX_TEXT_LENGTH) {
                press(Key.Backspace)
                press(Key.Delete)
            }
            typed.forEach { char ->
                val event = AwtKeyEvent(JPanel(), AwtKeyEvent.KEY_TYPED, 0L, 0, AwtKeyEvent.VK_UNDEFINED, char)
                scene.sendKeyEvent(
                    KeyEvent(Key.Unknown, KeyEventType.Unknown, codePoint = char.code, nativeEvent = event),
                )
                settle()
            }
            value
        }
    }

    private companion object {
        const val FRAME_NANOS = 16_000_000L
        const val MAX_TEXT_LENGTH = 6
    }
}
