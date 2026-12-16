package zed.rainxch.core.presentation.locals

import androidx.compose.runtime.staticCompositionLocalOf

/** Translates a repository description into the user's language; null keeps the original. */
fun interface DescriptionTranslator {
    suspend fun translate(text: String): String?
}

val LocalDescriptionTranslator = staticCompositionLocalOf<DescriptionTranslator?> { null }
