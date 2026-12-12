package media.whitewhale.iduo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchHistoryTest {
    private val day = 24 * 60 * 60 * 1000L
    private val now = 1_000 * day

    private fun texts(list: List<SearchSuggestion>) = list.map { it.text }

    @Test fun earlierSearchesThatStartWithTheLettersComeFirstOftenAndLatelyBeforeRarely() {
        val history = listOf(
            PastSearch("pizza", 1, now - day),
            PastSearch("počasí Brno", 6, now - 2 * day),
            PastSearch("Pocket Casts", 1, now - day),
        )
        val shown = searchSuggestions(history, "po", now, 8)
        assertEquals(listOf("počasí Brno", "Pocket Casts"), texts(shown).take(2))
        assertTrue(shown.take(2).all { it.source == SuggestionSource.HISTORY })
        assertEquals(listOf("počasí Brno"), texts(searchSuggestions(history, "POCASI", now, 8)).take(1))
        // The single words that only begin those phrases are not offered beside them.
        assertEquals(listOf("počasí Brno", "Pocket Casts"), texts(shown))
    }

    @Test fun anOldFrequentSearchFadesBelowARecentOne() {
        val history = listOf(PastSearch("pocasi brno", 4, now - 60 * day), PastSearch("pocasi praha", 1, now - day))
        assertEquals("pocasi praha", searchSuggestions(history, "pocasi", now, 8).first().text)
    }

    @Test fun predictsTheNextWordFromWordsSearchedTogether() {
        val history = listOf(
            PastSearch("jízdní řád brno", 3, now - day),
            PastSearch("počasí praha", 2, now - day),
            PastSearch("počasí brno", 1, now - day),
        )
        val next = searchSuggestions(history, "počasí ", now, 8)
        assertEquals(listOf("počasí praha", "počasí brno"), texts(next).take(2))
        // A phrase never searched whole: the word after "řád" before, then any searched word with these letters.
        val mixed = searchSuggestions(history, "jízdní řád pr", now, 8)
        assertEquals(SearchSuggestion("jízdní řád praha", SuggestionSource.PREDICTED), mixed.first())
    }

    @Test fun neverOffersWhatIsTypedOrNothingForBlankText() {
        val history = listOf(PastSearch("pizza", 1, now))
        assertEquals(emptyList<SearchSuggestion>(), searchSuggestions(history, "pizza", now, 8))
        assertEquals(emptyList<SearchSuggestion>(), searchSuggestions(history, "   ", now, 8))
    }

    @Test fun offersNamesFromTheNewsAfterTheUsersOwnSearches() {
        val history = listOf(PastSearch("Petr Pavel projev", 1, now))
        val terms = mapOf("Petr Pavel" to 3, "Petrohrad" to 1)
        val shown = searchSuggestions(history, "pet", now, 8, terms)
        assertEquals("Petr Pavel projev", shown.first().text)
        assertEquals(listOf(SearchSuggestion("Petr Pavel", SuggestionSource.NEWS), SearchSuggestion("Petrohrad", SuggestionSource.NEWS)),
            shown.filter { it.source == SuggestionSource.NEWS })
    }

    @Test fun completesInlineOnlyWhatStartsWithTheTypedLetters() {
        val list = listOf(SearchSuggestion("Počasí Brno", SuggestionSource.HISTORY))
        assertEquals("Počasí Brno", inlineCompletion("pocasi b", list))
        assertNull(inlineCompletion("brno", list))
        assertNull(inlineCompletion(" po", list))
        assertNull(inlineCompletion("počasí brno", list))
    }

    @Test fun findsNamesInHeadlinesAndDropsTheGoogleNewsSource() {
        val terms = newsTerms(listOf(
            "Petr Pavel jmenoval novou vládu - Seznam Zprávy",
            "Prezident Petr Pavel navštívil Ostravu - iROZHLAS",
            "Voters in Louisiana’s runoffs pick a new House member - AP News",
            "What to Know About the Final Midterms - The New York Times",
        ), dropSource = true)
        assertEquals(1, terms["Louisiana"])
        assertNull(terms["Louisiana’s"])
        // Capitals in a title-case headline are not names.
        assertNull(terms["Know About"])
        assertNull(terms["Final Midterms"])
        assertEquals(2, terms["Petr Pavel"])
        assertEquals(1, terms["Ostravu"])
        assertNull(terms["Seznam Zprávy"])
        assertNull(terms["jmenoval"])
        // A word that only starts a headline is not taken for a name on its own.
        assertNull(terms["Prezident"])
    }

    @Test fun aNewSearchCountsOnceMoreAndTheHistoryStaysSmall() {
        val history = listOf(PastSearch("pizza", 2, now - day), PastSearch("brno", 1, now - 2 * day))
        val next = rememberedSearches(history, " Pizza ", now)
        assertEquals(PastSearch("Pizza", 3, now), next.first())
        assertEquals(2, next.size)
        assertEquals(history, rememberedSearches(history, "  ", now))
        val full = List(SEARCH_HISTORY_SIZE) { PastSearch("query $it", 1, now - it * day) }
        val kept = rememberedSearches(full, "new", now)
        assertEquals(SEARCH_HISTORY_SIZE, kept.size)
        assertEquals("new", kept.first().phrase)
        assertTrue(kept.none { it.phrase == "query ${SEARCH_HISTORY_SIZE - 1}" })
    }
}
