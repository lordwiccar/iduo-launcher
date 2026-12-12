package media.whitewhale.iduo

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.pow

/** How many phrases Home search remembers; the least used and oldest drop out first. */
internal const val SEARCH_HISTORY_SIZE = 100
/** After this many days without use, a search counts half as much as it did. */
private const val SEARCH_HALF_LIFE_DAYS = 14.0
private const val DAY_MS = 24 * 60 * 60 * 1000.0
/** The most topics from the news offered at once, after the user's own searches. */
private const val NEWS_SUGGESTIONS = 3

/** A phrase searched [count] times, last at [lastUsed] (epoch milliseconds). */
internal data class PastSearch(val phrase: String, val count: Int, val lastUsed: Long)

/** How much a search weighs now: how often it was made, fading by half every two weeks unused. */
internal fun PastSearch.weight(now: Long): Double =
    count * 0.5.pow(((now - lastUsed).coerceAtLeast(0) / DAY_MS) / SEARCH_HALF_LIFE_DAYS)

/** [history] with [query] searched once more at [now], kept to the [SEARCH_HISTORY_SIZE] that weigh most. */
internal fun rememberedSearches(history: List<PastSearch>, query: String, now: Long): List<PastSearch> {
    val phrase = query.trim()
    if (phrase.isEmpty()) return history
    val key = searchKey(phrase)
    val earlier = history.firstOrNull { searchKey(it.phrase) == key }
    val searched = PastSearch(phrase, (earlier?.count ?: 0) + 1, now)
    val rest = history.filterNot { searchKey(it.phrase) == key }
        .sortedByDescending { it.weight(now) }.take(SEARCH_HISTORY_SIZE - 1)
    return (listOf(searched) + rest).sortedByDescending { it.lastUsed }
}

internal enum class SuggestionSource { HISTORY, PREDICTED, NEWS }

/** A phrase offered while typing, and where it comes from. */
internal data class SearchSuggestion(val text: String, val source: SuggestionSource)

private val WHITESPACE = Regex("\\s+")

/**
 * What to offer for [typed], best first, all of it worked out on the device:
 * - earlier searches that start with the typed letters, the ones searched often and lately first;
 * - the typed words with a last word predicted from the user's searches: a word that has followed
 *   the previous word before, else any searched word that starts with the letters of the last one;
 * - the same with names from the news headlines in [newsTerms], by how often the headlines use them.
 * Case and diacritics are ignored; the phrase typed exactly is never offered.
 */
internal fun searchSuggestions(history: List<PastSearch>, typed: String, now: Long, limit: Int,
    newsTerms: Map<String, Int> = emptyMap()): List<SearchSuggestion> {
    val text = typed.trimStart()
    val key = searchKey(text)
    if (key.isBlank() || limit <= 0) return emptyList()
    val weighted = history.map { it to it.weight(now) }
    val phrases = weighted.filter { (past, _) -> searchKey(past.phrase).let { it.startsWith(key) && it != key.trimEnd() } }
        .sortedByDescending { it.second }.map { SearchSuggestion(it.first.phrase, SuggestionSource.HISTORY) }

    // The words already written, and the letters of the one being written (none after a space).
    val endsWord = text.last().isWhitespace()
    val words = text.trim().split(WHITESPACE)
    val partial = if (endsWord) "" else words.last()
    val previous = (if (endsWord) words else words.dropLast(1)).lastOrNull()
    val start = text.substring(0, text.length - partial.length)
    val partialKey = searchKey(partial)
    val predicted = mutableMapOf<String, Pair<String, Double>>()
    fun offer(word: String, score: Double) {
        val wordKey = searchKey(word)
        if (!wordKey.startsWith(partialKey) || wordKey == partialKey || wordKey == previous?.let(::searchKey)) return
        val (form, total) = predicted[wordKey] ?: (word to 0.0)
        predicted[wordKey] = form to total + score
    }
    weighted.forEach { (past, weight) ->
        val pastWords = past.phrase.split(WHITESPACE)
        pastWords.forEachIndexed { index, word ->
            when {
                previous != null && index > 0 && searchKey(pastWords[index - 1]) == searchKey(previous) -> offer(word, weight)
                // A word met elsewhere counts for less, and only once a few letters narrow it down.
                partialKey.length >= 2 -> offer(word, weight / 4)
            }
        }
    }
    val predictions = predicted.values.sortedByDescending { it.second }
        .map { SearchSuggestion(start + it.first, SuggestionSource.PREDICTED) }
    val news = if (partialKey.length < 2) emptyList() else newsTerms.entries
        .filter { searchKey(it.key).let { term -> term.startsWith(partialKey) && term != partialKey } }
        .sortedByDescending { it.value }.take(NEWS_SUGGESTIONS)
        .map { SearchSuggestion(start + it.key, SuggestionSource.NEWS) }
    // A predicted word that only begins an offered earlier search would add nothing.
    val offered = phrases.map { searchKey(it.text) }
    return (phrases + predictions.filterNot { candidate ->
        val candidateKey = searchKey(candidate.text).trimEnd()
        offered.any { it.startsWith("$candidateKey ") }
    } + news).filter { searchKey(it.text).trimEnd() != key.trimEnd() }
        .distinctBy { searchKey(it.text).trimEnd() }.take(limit)
}

/**
 * What [typed] would become with the best suggestion, for showing in grey after the cursor: the
 * suggestion when it starts with exactly the typed letters, ignoring case and diacritics.
 */
internal fun inlineCompletion(typed: String, suggestions: List<SearchSuggestion>): String? {
    if (typed.isBlank() || typed.first().isWhitespace()) return null
    val best = suggestions.firstOrNull()?.text ?: return null
    if (best.length <= typed.length || searchKey(best.take(typed.length)) != searchKey(typed)) return null
    return best
}

private val NEWS_WORD = Regex("[\\p{L}\\p{N}][\\p{L}\\p{N}'’-]*")
/** An English possessive or a trailing apostrophe, left out of a name: "Lutnick’s" is "Lutnick". */
private val NEWS_POSSESSIVE = Regex("['’]s?$|-$")

/**
 * Names in news headlines, with how many headlines use them: words written with a capital letter
 * inside a headline, where only names are, and two such words in a row ("Petr Pavel"). A word that
 * starts a headline counts only as the first of a pair. With [dropSource], a trailing " - Source"
 * is left out, as Google News adds the publisher's name to every headline. A headline written in
 * title case, with no longer word in lower case, is skipped.
 */
internal fun newsTerms(titles: List<String>, dropSource: Boolean): Map<String, Int> {
    val counts = mutableMapOf<String, Int>()
    titles.forEach { raw ->
        val title = if (dropSource) raw.substringBeforeLast(" - ") else raw
        val words = NEWS_WORD.findAll(title).map { it.value.replace(NEWS_POSSESSIVE, "") }.toList()
        val terms = mutableSetOf<String>()
        // In a headline in title case ("What to Know About the...") capitals do not mark names: only
        // short words like "to" or "the" are left in lower case there.
        if (words.size >= 4 && words.none { it.length > 3 && it.first().isLowerCase() }) return@forEach
        words.forEachIndexed { index, word ->
            val name = word.length >= 2 && word.first().isUpperCase()
            if (name && index > 0) terms += word
            val next = words.getOrNull(index + 1)
            if (name && next != null && next.length >= 2 && next.first().isUpperCase()) terms += "$word $next"
        }
        terms.forEach { counts[it] = (counts[it] ?: 0) + 1 }
    }
    return counts
}

/**
 * Phrases searched on Google from Home search, kept only on this device. The app's data is not
 * backed up, so they also never leave it with a backup.
 */
internal object SearchHistory {
    private const val PREFS = "search_history"
    private const val KEY = "queries"
    private const val NEWS = "news_suggestions"
    private var loaded = false
    var entries by mutableStateOf(emptyList<PastSearch>())
        private set
    /** Whether names from the news headlines on the device are offered too. */
    var newsSuggestions by mutableStateOf(true)
        private set

    fun load(context: Context) {
        if (loaded) return
        loaded = true
        val prefs = prefs(context)
        newsSuggestions = prefs.getBoolean(NEWS, true)
        val stored = prefs.getString(KEY, null) ?: return
        val now = System.currentTimeMillis()
        entries = runCatching {
            val array = JSONArray(stored)
            List(array.length()) { index ->
                when (val item = array.get(index)) {
                    is JSONObject -> PastSearch(item.getString("q"), item.optInt("n", 1).coerceAtLeast(1), item.optLong("t", now))
                    // Version 1 kept only the phrases, the most recent first.
                    else -> PastSearch(item.toString(), 1, now - index * 60_000L)
                }
            }.filter { it.phrase.isNotBlank() }.take(SEARCH_HISTORY_SIZE)
        }.getOrDefault(emptyList())
    }

    fun record(context: Context, query: String) {
        load(context)
        save(context, rememberedSearches(entries, query, System.currentTimeMillis()))
    }

    fun remove(context: Context, phrase: String) {
        load(context)
        save(context, entries.filterNot { it.phrase == phrase })
    }

    fun clear(context: Context) {
        load(context)
        save(context, emptyList())
    }

    fun setNewsSuggestions(context: Context, on: Boolean) {
        load(context)
        newsSuggestions = on
        prefs(context).edit().putBoolean(NEWS, on).apply()
    }

    private fun save(context: Context, next: List<PastSearch>) {
        entries = next
        val array = JSONArray().apply {
            next.forEach { put(JSONObject().put("q", it.phrase).put("n", it.count).put("t", it.lastUsed)) }
        }
        prefs(context).edit().apply { if (next.isEmpty()) remove(KEY) else putString(KEY, array.toString()) }.apply()
    }

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
