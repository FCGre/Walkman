package com.example.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.audio.AudioEngineBus

/**
 * Role mapping so Latin/English text rendered while the app is in Persian (`fa`) locale
 * keeps Walkman's authentic English tactical typography (Oxanium / Michroma / Silkscreen /
 * ShareTechMono / Rajdhani) while Persian runs preserve the user's chosen Persian font family.
 */
enum class BilingualTextRole {
    DISPLAY,
    TITLE,
    BODY,
    BODY_SMALL,
    LABEL,
    MONO
}

object BilingualTypography {

    /**
     * True when [ch] belongs to Arabic/Persian Unicode blocks (including presentation forms).
     */
    fun isPersianOrArabicChar(ch: Char): Boolean {
        val code = ch.code
        return code in 0x0600..0x06FF ||
            code in 0x0750..0x077F ||
            code in 0x08A0..0x08FF ||
            code in 0xFB50..0xFDFF ||
            code in 0xFE70..0xFEFF
    }

    /**
     * True when [ch] is a Latin letter or ASCII digit used in English track metadata / audio specs.
     */
    fun isLatinOrDigitChar(ch: Char): Boolean {
        return ch in 'A'..'Z' || ch in 'a'..'z' || ch in '0'..'9'
    }

    /**
     * True if [text] contains Persian/Arabic script characters.
     */
    fun containsPersianOrArabic(text: String): Boolean {
        for (i in text.indices) {
            if (isPersianOrArabicChar(text[i])) return true
        }
        return false
    }

    /**
     * True when [text] contains Latin letters or digits and NO Persian/Arabic script characters.
     */
    fun isPureLatinOrNumeric(text: String): Boolean {
        var hasLatinOrDigit = false
        for (i in text.indices) {
            val ch = text[i]
            if (isPersianOrArabicChar(ch)) return false
            if (isLatinOrDigitChar(ch)) hasLatinOrDigit = true
        }
        return hasLatinOrDigit
    }

    /**
     * Exact 1:1 match with [KuroDeckTypography] so English text rendered in Persian mode
     * uses the identical English font family and visual identity as English mode.
     */
    fun englishFontForRole(role: BilingualTextRole): FontFamily = when (role) {
        BilingualTextRole.DISPLAY -> OxaniumFontFamily
        BilingualTextRole.TITLE -> MichromaFontFamily
        BilingualTextRole.BODY -> TerminalPixelFontFamily
        BilingualTextRole.BODY_SMALL -> RajdhaniFontFamily
        BilingualTextRole.LABEL -> MinecraftPixelFontFamily
        BilingualTextRole.MONO -> ShareTechMonoFontFamily
    }

    fun englishLetterSpacingForRole(role: BilingualTextRole): TextUnit = when (role) {
        BilingualTextRole.DISPLAY -> 0.8.sp
        BilingualTextRole.TITLE -> 0.25.sp
        BilingualTextRole.BODY -> 0.3.sp
        BilingualTextRole.BODY_SMALL -> 0.3.sp
        BilingualTextRole.LABEL -> 0.2.sp
        BilingualTextRole.MONO -> 0.5.sp
    }

    fun persianFontForRole(role: BilingualTextRole, style: PersianFontStyle): FontFamily = when (role) {
        BilingualTextRole.DISPLAY -> when (style) {
            PersianFontStyle.AUTO -> LalezarFontFamily
            PersianFontStyle.PIXEL -> SorenaPixelFontFamily
            PersianFontStyle.MODERN -> SahelFontFamily
        }
        BilingualTextRole.TITLE -> when (style) {
            PersianFontStyle.AUTO -> SahelFontFamily
            PersianFontStyle.PIXEL -> SorenaPixelFontFamily
            PersianFontStyle.MODERN -> SahelFontFamily
        }
        BilingualTextRole.LABEL -> when (style) {
            PersianFontStyle.AUTO -> UnixelFontFamily
            PersianFontStyle.PIXEL -> UnixelFontFamily
            PersianFontStyle.MODERN -> VazirmatnFontFamily
        }
        BilingualTextRole.BODY, BilingualTextRole.BODY_SMALL -> when (style) {
            PersianFontStyle.AUTO -> VazirmatnFontFamily
            PersianFontStyle.PIXEL -> UnixelFontFamily
            PersianFontStyle.MODERN -> VazirmatnFontFamily
        }
        BilingualTextRole.MONO -> VazirmatnFontFamily
    }

    /**
     * Splits mixed Persian + English text into script runs so English words, codec labels,
     * and ASCII digits use Walkman's exact English typography while Persian words stay unbroken with 0.sp spacing.
     */
    fun buildBilingualText(
        text: String,
        role: BilingualTextRole,
        persianStyle: PersianFontStyle,
        englishLetterSpacing: TextUnit = englishLetterSpacingForRole(role),
        englishWeight: FontWeight? = null
    ): AnnotatedString {
        if (text.isEmpty() || !containsPersianOrArabic(text)) {
            val enFamily = englishFontForRole(role)
            return buildAnnotatedString {
                pushStyle(
                    SpanStyle(
                        fontFamily = enFamily,
                        letterSpacing = englishLetterSpacing,
                        fontWeight = englishWeight
                    )
                )
                append(text)
                pop()
            }
        }

        val enFamily = englishFontForRole(role)
        val faFamily = persianFontForRole(role, persianStyle)

        return buildAnnotatedString {
            var runStart = 0
            var runIsEnglish = isLatinOrDigitChar(text[0])
            for (i in 1 until text.length) {
                val ch = text[i]
                val isEn = isLatinOrDigitChar(ch)
                val isFa = isPersianOrArabicChar(ch)
                // Keep punctuation/spaces inside the active run to avoid jarring spacing jumps
                val charMatchesEnglish = when {
                    isEn -> true
                    isFa -> false
                    else -> runIsEnglish
                }
                if (charMatchesEnglish != runIsEnglish) {
                    pushStyle(
                        if (runIsEnglish) {
                            SpanStyle(
                                fontFamily = enFamily,
                                letterSpacing = englishLetterSpacing,
                                fontWeight = englishWeight
                            )
                        } else {
                            SpanStyle(
                                fontFamily = faFamily,
                                letterSpacing = 0.sp
                            )
                        }
                    )
                    append(text.substring(runStart, i))
                    pop()
                    runStart = i
                    runIsEnglish = charMatchesEnglish
                }
            }
            pushStyle(
                if (runIsEnglish) {
                    SpanStyle(
                        fontFamily = enFamily,
                        letterSpacing = englishLetterSpacing,
                        fontWeight = englishWeight
                    )
                } else {
                    SpanStyle(
                        fontFamily = faFamily,
                        letterSpacing = 0.sp
                    )
                }
            )
            append(text.substring(runStart))
            pop()
        }
    }

    /**
     * Returns an adjusted [TextStyle] matching [KuroDeckTypography] when [text] is pure Latin/ASCII.
     */
    fun styleForText(
        baseStyle: TextStyle,
        text: String,
        role: BilingualTextRole,
        isPersianLocale: Boolean
    ): TextStyle {
        if (!isPersianLocale || !isPureLatinOrNumeric(text)) return baseStyle
        return baseStyle.copy(
            fontFamily = englishFontForRole(role),
            letterSpacing = englishLetterSpacingForRole(role)
        )
    }
}

/**
 * Composable helper that resolves script-aware bilingual [TextStyle] for track titles,
 * artist labels, codec readouts, and badges without hardcoding locale checks in screens.
 */
@Composable
fun rememberBilingualStyle(
    baseStyle: TextStyle,
    text: String,
    role: BilingualTextRole
): TextStyle {
    val isFa = remember {
        java.util.Locale.getDefault().language.equals("fa", ignoreCase = true)
    }
    return remember(baseStyle, text, role, isFa) {
        BilingualTypography.styleForText(baseStyle, text, role, isFa)
    }
}

/**
 * Composable helper producing a script-aware [AnnotatedString] for mixed Persian/English text.
 */
@Composable
fun rememberBilingualText(
    text: String,
    role: BilingualTextRole = BilingualTextRole.TITLE
): AnnotatedString {
    val persianStyle by AudioEngineBus.persianFontStyle.collectAsStateWithLifecycle()
    return remember(text, role, persianStyle) {
        BilingualTypography.buildBilingualText(
            text = text,
            role = role,
            persianStyle = persianStyle
        )
    }
}
