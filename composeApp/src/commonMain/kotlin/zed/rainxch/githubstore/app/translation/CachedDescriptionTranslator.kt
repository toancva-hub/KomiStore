package zed.rainxch.githubstore.app.translation

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import zed.rainxch.core.domain.repository.TweaksRepository
import zed.rainxch.core.presentation.locals.DescriptionTranslator
import zed.rainxch.details.domain.repository.TranslationRepository

/** Shared, in-memory cached translator used by every repository card in the app. */
class CachedDescriptionTranslator(
    private val tweaksRepository: TweaksRepository,
    private val translationRepository: TranslationRepository,
) : DescriptionTranslator {
    private val cache = LinkedHashMap<String, String>()
    private val lock = Mutex()
    private val permits = Semaphore(3)

    override suspend fun translate(text: String): String? {
        val source = text.trim()
        if (source.isEmpty()) return null
        return try {
            if (!tweaksRepository.getAutoTranslateEnabled().first()) return null
            val target =
                sequenceOf(
                    tweaksRepository.getAutoTranslateTargetLang().first(),
                    tweaksRepository.getAppLanguage().first(),
                    translationRepository.getDeviceLanguageCode(),
                ).mapNotNull { it?.trim() }.firstOrNull { it.isNotEmpty() } ?: return null
            val key = "$target\u0000$source"
            lock.withLock { cache[key] }?.let { return it }
            val translated =
                permits.withPermit {
                    translationRepository.translate(source, target).translatedText.trim()
                }
            if (translated.isEmpty() || translated.equals(source, ignoreCase = true)) return null
            lock.withLock {
                cache[key] = translated
                if (cache.size > 500) cache.remove(cache.keys.first())
            }
            translated
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            null
        }
    }
}
