package media.whitewhale.iduo

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.automirrored.rounded.KeyboardTab
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.Normalizer

private val MARKS = Regex("\\p{Mn}+")

/** Lower case without diacritics, so "kalkulacka" finds "Kalkulačka". */
internal fun searchKey(text: String): String =
    MARKS.replace(Normalizer.normalize(text, Normalizer.Form.NFD), "").lowercase()

/**
 * Items whose [label] contains [query], ignoring case and diacritics, best first: labels that start
 * with it, then labels with a word that starts with it, then the rest; alphabetical within each.
 */
internal fun <T> rankedMatches(items: List<T>, query: String, limit: Int, label: (T) -> String): List<T> {
    val key = searchKey(query.trim())
    if (key.isEmpty() || limit <= 0) return emptyList()
    return items.mapNotNull { item ->
        val text = searchKey(label(item))
        val at = text.indexOf(key)
        when {
            at < 0 -> null
            at == 0 -> Triple(0, text, item)
            !text[at - 1].isLetterOrDigit() -> Triple(1, text, item)
            else -> Triple(2, text, item)
        }
    }.sortedWith(compareBy({ it.first }, { it.second })).take(limit).map { it.third }
}

/** Width of one result column, including its label. */
private val SPOTLIGHT_CELL = 84.dp
internal const val SPOTLIGHT_ROWS = 2
/** The most earlier searches offered at once, in a row that scrolls sideways. */
private const val SPOTLIGHT_SUGGESTIONS = 8

/**
 * Home's search panel: a field at the top, a row of suggestions worked out on the device (earlier
 * searches, predicted words, names from the news), and up to [SPOTLIGHT_ROWS] rows of matching apps. The keyboard's search key or the field's magnifier
 * searches Google for the typed phrase.
 */
@Composable
internal fun SpotlightPanel(
    apps: List<AppEntry>, onDismiss: () -> Unit,
    onLaunch: (AppEntry, android.graphics.Rect?) -> Unit, onWebSearch: (String) -> Unit,
    /** The news page's articles, whose headlines lend names to the suggestions; null without one. */
    news: FeedReader? = null, newsFromGoogle: Boolean = false,
) {
    var field by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue()) }
    val query = field.text
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    BackHandler(onBack = onDismiss)
    val context = LocalContext.current
    LaunchedEffect(Unit) { SearchHistory.load(context) }
    LaunchedEffect(news) { news?.load(context) }
    // Every phrase sent to Google is remembered on the device and suggested again as it is typed.
    val webSearch = { phrase: String -> SearchHistory.record(context, phrase); onWebSearch(phrase) }
    val search = { if (query.isNotBlank()) webSearch(query.trim()) }
    val liquid = LocalGlassStyle.current == GlassStyle.LIQUID
    val terms = remember(news?.items, newsFromGoogle, SearchHistory.newsSuggestions) {
        val since = System.currentTimeMillis() - NEWS_TERMS_MAX_AGE_MS
        if (news == null || !SearchHistory.newsSuggestions) emptyMap()
        else newsTerms(news.items.filter { it.published == 0L || it.published >= since }.map { it.title }, newsFromGoogle)
    }
    val suggestions = remember(SearchHistory.entries, query, terms) {
        searchSuggestions(SearchHistory.entries, query, System.currentTimeMillis(), SPOTLIGHT_SUGGESTIONS, terms)
    }
    // The best suggestion shows in grey after the cursor; the arrow, Tab or the right arrow key takes it.
    val completion = inlineCompletion(query, suggestions)?.takeIf { field.selection.collapsed && field.selection.end == query.length }
    val complete = { completion?.let { field = TextFieldValue("$it ", TextRange(it.length + 1)) }; Unit }
    // Home behind is blurred like behind a folder; a tap outside the panel closes it.
    Box(Modifier.fillMaxSize()
        .clickable(remember { MutableInteractionSource() }, indication = null, onClick = onDismiss)
        .testTag("spotlight")) {
        BoxWithConstraints(Modifier.align(Alignment.TopCenter).widthIn(max = 640.dp).fillMaxWidth()
            .padding(horizontal = 16.dp).padding(top = 24.dp)) {
            val columns = ((maxWidth - 16.dp) / SPOTLIGHT_CELL).toInt().coerceIn(4, 7)
            val matches = remember(apps, query, columns) {
                rankedMatches(apps.filter { it.available }, query, columns * SPOTLIGHT_ROWS) { it.label }
            }
            Column(Modifier.clickable(remember { MutableInteractionSource() }, indication = null) { },
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(field, { field = it }, Modifier.fillMaxWidth().focusRequester(focus).testTag("spotlight-field")
                    .onPreviewKeyEvent { event ->
                        val takes = event.type == KeyEventType.KeyDown && (event.key == Key.Tab || event.key == Key.DirectionRight)
                        if (takes && completion != null) { complete(); true } else false
                    }
                    .then(if (liquid) Modifier.liquidGlass(RoundedCornerShape(18.dp)) else Modifier),
                    placeholder = { Text(stringResource(R.string.spotlight_hint)) }, singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    visualTransformation = CompletionTransformation(completion?.substring(query.length).orEmpty(), Ink.copy(alpha = .45f)),
                    leadingIcon = {
                        IconButton(onClick = search, Modifier.testTag("spotlight-google")) {
                            Icon(Icons.Rounded.Search, stringResource(R.string.search_google))
                        }
                    },
                    trailingIcon = { if (query.isNotEmpty()) Row {
                        if (completion != null) IconButton(onClick = complete, Modifier.testTag("spotlight-complete")) {
                            Icon(Icons.AutoMirrored.Rounded.KeyboardTab, stringResource(R.string.search_complete)) }
                        IconButton(onClick = { field = TextFieldValue() }) {
                            Icon(Icons.Rounded.Close, stringResource(R.string.clear_search)) }
                    } },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { search() }),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Ink, unfocusedTextColor = Ink, cursorColor = Ink,
                        focusedContainerColor = Glass.copy(alpha = if (liquid) LIQUID_SEARCH_TINT else .72f), unfocusedContainerColor = Glass.copy(alpha = if (liquid) LIQUID_SEARCH_TINT else .72f),
                        focusedBorderColor = if (liquid) Color.Transparent else Color.White.copy(alpha = .8f), unfocusedBorderColor = if (liquid) Color.Transparent else Color.White.copy(alpha = .45f),
                        focusedPlaceholderColor = Ink.copy(alpha = .7f), unfocusedPlaceholderColor = Ink.copy(alpha = .7f),
                        focusedLeadingIconColor = Ink, unfocusedLeadingIconColor = Ink,
                        focusedTrailingIconColor = Ink, unfocusedTrailingIconColor = Ink))
                if (query.isNotBlank()) Surface(Modifier.fillMaxWidth().then(if (liquid) Modifier.liquidGlass(RoundedCornerShape(24.dp)) else Modifier),
                    shape = RoundedCornerShape(24.dp), color = Glass.copy(alpha = if (liquid) LIQUID_SEARCH_TINT else .6f), contentColor = Ink,
                    border = if (liquid) null else BorderStroke(1.dp, Color.White.copy(alpha = .38f))) {
                    Column(Modifier.padding(8.dp)) {
                        if (suggestions.isNotEmpty()) SearchSuggestionRow(suggestions, onSearch = webSearch,
                            onRemove = { SearchHistory.remove(context, it) })
                        if (matches.isEmpty()) Text(stringResource(R.string.no_apps_found), Modifier.padding(12.dp).testTag("spotlight-empty"))
                        else matches.chunked(columns).forEach { row ->
                            Row(Modifier.fillMaxWidth()) {
                                row.forEach { app -> SpotlightApp(app, Modifier.weight(1f), onLaunch) }
                                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Headlines older than this lend no names to the suggestions. */
private const val NEWS_TERMS_MAX_AGE_MS = 3 * 24 * 60 * 60 * 1000L

/** Shows [rest] in [color] after the typed text, without making it part of the text. */
private class CompletionTransformation(private val rest: String, private val color: Color) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        if (rest.isEmpty()) return TransformedText(text, OffsetMapping.Identity)
        val length = text.length
        return TransformedText(buildAnnotatedString { append(text); withStyle(SpanStyle(color = color)) { append(rest) } },
            object : OffsetMapping {
                override fun originalToTransformed(offset: Int) = offset
                override fun transformedToOriginal(offset: Int) = offset.coerceAtMost(length)
            })
    }

    override fun equals(other: Any?) = other is CompletionTransformation && other.rest == rest && other.color == color
    override fun hashCode() = rest.hashCode() * 31 + color.hashCode()
}

/**
 * What is offered for the typed letters: earlier searches, predicted words and names from the news,
 * each with its own mark. A tap searches; a long press forgets an earlier search.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SearchSuggestionRow(suggestions: List<SearchSuggestion>, onSearch: (String) -> Unit, onRemove: (String) -> Unit) {
    val removeLabel = stringResource(R.string.search_history_remove)
    val recent = stringResource(R.string.search_history_recent)
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(4.dp)
        .semantics { contentDescription = recent }.testTag("spotlight-suggestions"),
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        suggestions.forEach { suggestion ->
            val phrase = suggestion.text
            val remembered = suggestion.source == SuggestionSource.HISTORY
            Row(Modifier.clip(RoundedCornerShape(50)).background(Ink.copy(alpha = .1f))
                .combinedClickable(onLongClickLabel = if (remembered) removeLabel else null,
                    onLongClick = if (remembered) ({ onRemove(phrase) }) else null) { onSearch(phrase) }
                .heightIn(min = 40.dp).padding(horizontal = 14.dp).testTag("spotlight-suggestion-$phrase"),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(when (suggestion.source) {
                    SuggestionSource.HISTORY -> Icons.Rounded.History
                    SuggestionSource.PREDICTED -> Icons.Rounded.AutoAwesome
                    SuggestionSource.NEWS -> Icons.Rounded.Newspaper
                }, null, Modifier.size(18.dp), tint = Ink.copy(alpha = .75f))
                Text(phrase, Modifier.widthIn(max = 240.dp), maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 15.sp)
            }
        }
    }
}

@Composable
private fun SpotlightApp(app: AppEntry, modifier: Modifier, onLaunch: (AppEntry, android.graphics.Rect?) -> Unit) {
    val bounds = remember { android.graphics.Rect() }
    Column(modifier.clip(RoundedCornerShape(16.dp)).clickable { onLaunch(app, bounds) }
        .padding(horizontal = 4.dp, vertical = 8.dp).testTag("spotlight-app-${app.id}"),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Image(app.icon.asImageBitmap(), null, Modifier.size(52.dp)
            .onGloballyPositioned { bounds.set(it.boundsInWindow().toAndroidBounds()) }.clip(RoundedCornerShape(13.dp)))
        Text(app.label, Modifier.padding(top = 6.dp), maxLines = 2, overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center, fontSize = 12.sp, lineHeight = 14.sp)
    }
}
