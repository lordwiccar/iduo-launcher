@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.ExperimentalFoundationApi::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package media.whitewhale.iduo

import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.systemGestureExclusion
import android.appwidget.AppWidgetProviderInfo
import android.os.UserManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateIntOffsetAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.LocalIndication
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.TextStyle
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import kotlin.math.roundToInt
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

// Home scrolls by itself while an icon is held at its top or bottom edge: 18 px per 60 Hz frame.
private const val EDGE_SCROLL_PX_PER_MS = 18f / 16f

internal val Ink: Color
    @Composable get() = LocalDuoPalette.current.ink
internal val Glass: Color
    @Composable get() = LocalDuoPalette.current.glass

private fun findFreeWidgetIndex(layout: HomeLayout, page: Int, spanX: Int, spanY: Int): Int? {
    val blocked = layout.unavailableCells()
    for (row in 0..layout.rows - spanY) for (column in 0..layout.columns - spanX) {
        val cells = buildList {
            repeat(spanY) { y -> repeat(spanX) { x -> add(homeCellIndex(page, (row + y) * GRID_COLUMNS + column + x)) } }
        }
        if (cells.none { it in blocked || layout.slotAt(it) != null }) return cells.first()
    }
    return null
}

@Composable
fun DuoTheme(dark: Boolean = false, content: @Composable () -> Unit) {
    val palette = if (dark) DarkDuoPalette else LightDuoPalette
    CompositionLocalProvider(LocalDuoPalette provides palette) {
        MaterialTheme(colorScheme = if (dark) darkColorScheme(primary = Color(0xFF9BC5D7), onPrimary = Color(0xFF12303D),
            surface = Color(0xFF17272E), onSurface = palette.ink, secondary = Color(0xFFD1BE98),
            secondaryContainer = Color(0xFF314852), onSecondaryContainer = palette.ink,
            // Menus and dialogs draw on these; Material's defaults would tint them lilac.
            surfaceContainerLowest = Color(0xFF101C21), surfaceContainerLow = Color(0xFF1A2B32),
            surfaceContainer = Color(0xFF1E3038), surfaceContainerHigh = Color(0xFF23363E),
            surfaceContainerHighest = Color(0xFF283C45))
        else lightColorScheme(primary = Color(0xFF30596D), onPrimary = Color.White,
            surface = Color(0xFFF4F7F8), onSurface = palette.ink, secondary = Color(0xFF84775F),
            secondaryContainer = Color(0xFFDCE8ED), onSecondaryContainer = palette.ink,
            surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF7FAFB),
            surfaceContainer = Color(0xFFF0F4F5), surfaceContainerHigh = Color(0xFFEBF0F2),
            surfaceContainerHighest = Color(0xFFE5ECEE)),
            // Every menu, field and dialog follows the rounded glass of Home.
            shapes = Shapes(extraSmall = RoundedCornerShape(16.dp), small = RoundedCornerShape(16.dp),
                medium = RoundedCornerShape(20.dp), large = RoundedCornerShape(24.dp), extraLarge = RoundedCornerShape(28.dp)),
            content = content)
    }
}


@Composable
fun LauncherScreen(
    state: LauncherState, model: LauncherModel, widgets: WidgetController, homeRequests: Int,
    onLaunch: (AppEntry) -> Unit, onMakeDefault: () -> Unit, onAppInfo: (AppEntry) -> Unit,
    isDefaultHome: Boolean, deviceStatus: DeviceStatus, onStatusMode: (Boolean) -> Unit, onWallpaperSettings: () -> Unit,
    searchRequests: Int = 0,
    updatedTo: String? = null,
    onUpdateSeen: () -> Unit = {},
    onLaunchFrom: (AppEntry, android.graphics.Rect?) -> Unit = { app, _ -> onLaunch(app) },
    onGoogleSearch: (android.graphics.Rect?) -> Boolean = { false },
    onWebSearch: (String) -> Unit = {},
    appearance: AppearanceState = AppearanceState(),
    onAppearanceMode: (AppearanceMode) -> Unit = {},
    onAppearanceManual: (String, Double, Double) -> Unit = { _, _, _ -> },
    onAppearanceDeviceLocation: () -> Unit = {},
    onAppearanceClear: () -> Unit = {},
    showFirstRun: Boolean = false,
    onFinishFirstRun: () -> Unit = {},
    onShadeSetup: () -> Unit = {},
) {
    var sheet by rememberSaveable { mutableStateOf("") }
    var dockSlot by rememberSaveable { mutableIntStateOf(0) }
    var widgetSlot by rememberSaveable { mutableIntStateOf(0) }
    var widgetTargetIndex by rememberSaveable { mutableIntStateOf(Int.MIN_VALUE) }
    var widgetExactTarget by rememberSaveable { mutableStateOf(false) }
    var widgetPackage by rememberSaveable { mutableStateOf<String?>(null) }
    var widgetProfileSerial by rememberSaveable { mutableStateOf<Long?>(null) }
    var widgetSession by remember { mutableStateOf<WidgetPickerSession?>(null) }
    var widgetPlacementMessage by remember { mutableStateOf<String?>(null) }
    var emptyCellIndex by rememberSaveable { mutableStateOf<Int?>(null) }
    var emptyMenuAnchor by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    var addAppsAt by rememberSaveable { mutableStateOf<Int?>(null) }
    var resizeSlot by remember { mutableStateOf<Int?>(null) }
    // A widget just added opens for resizing as soon as it stands on Home.
    var resizeAfterAdd by remember { mutableStateOf<Int?>(null) }
    var resizePitchX by remember { mutableFloatStateOf(1f) }
    var resizeTopPitch by remember { mutableFloatStateOf(1f) }
    var resizeAppPitch by remember { mutableFloatStateOf(1f) }
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    var appMoveMenu by rememberSaveable { mutableStateOf(false) }
    var customizationPage by rememberSaveable { mutableStateOf(SettingsPage.OVERVIEW) }
    LaunchedEffect(selectedId) { if (selectedId == null) appMoveMenu = false }
    LaunchedEffect(sheet) { if (sheet.isEmpty()) customizationPage = SettingsPage.OVERVIEW }
    var openFolderId by rememberSaveable { mutableStateOf<String?>(null) }
    var spotlight by rememberSaveable { mutableStateOf(false) }
    // A sliding dock opens from the right edge and closes when Home is touched or left.
    var dockOpen by rememberSaveable { mutableStateOf(false) }
    val coverScreen = onCoverScreen()
    val startsWide = !coverScreen
    val dockReveal = remember { androidx.compose.animation.core.Animatable(if (startsWide || state.dockMode == DockMode.SHOWN) 1f else 0f) }
    androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_PAUSE) { dockOpen = false }
    var createFolderFirstId by rememberSaveable { mutableStateOf<String?>(null) }
    // A long press on an app opens its menu beside the icon; without bounds (after recreation or
    // from accessibility) the full options sheet opens instead.
    var appMenuAnchor by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    var appMenuDock by remember { mutableStateOf<Int?>(null) }
    var iconChoiceFor by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(selectedId) { if (selectedId == null) { appMenuAnchor = null; appMenuDock = null } }
    var savedPage by rememberSaveable { mutableIntStateOf(0) }
    var lastHomePage by rememberSaveable { mutableIntStateOf(0) }
    var libraryQuery by rememberSaveable { mutableStateOf("") }
    var pinQuery by rememberSaveable { mutableStateOf("") }
    val launcherActivity = androidx.activity.compose.LocalActivity.current as MainActivity
    val launcherRootView = LocalView.current.rootView
    val appsById = remember(state.apps) { state.apps.associateBy { it.id } }
    // Empty dock positions show the most recently opened apps that are not in the dock, in order.
    val dockRecentApps: Map<Int, AppEntry> = remember(state.dockRecents, state.recentApps, state.dock, appsById) {
        if (!state.dockRecents) emptyMap() else {
            val candidates = state.recentApps.filter { it !in state.dock }.mapNotNull(appsById::get).filter { it.available }.iterator()
            buildMap { state.dock.forEachIndexed { index, id -> if (id == null && candidates.hasNext()) put(index, candidates.next()) } }
        }
    }
    val drag = remember { HomeDragState() }
    val haptic = LocalHapticFeedback.current
    val homePages = state.homePages
    val pendingNewPage = widgets.pendingPlacement?.page == homePages
    val visibleHomePages = homePages + if (drag.active || widgetSession != null || pendingNewPage) 1 else 0
    var expandedWorkspace by remember { mutableStateOf(false) }
    // Home's left page (Google News or RSS) is physical page 0, so Home 1 is page 1.
    val firstHome = 1
    // All apps follows the Home pages unless every app lives on Home.
    val hasLibrary = !state.appsOnHome
    val pageCount = visibleHomePages + if (hasLibrary) 1 else 0
    val nativePager = rememberPagerState(initialPage = savedPage.coerceIn(-firstHome, pageCount - 1) + firstHome, pageCount = { pageCount + firstHome })
    val pager = remember(nativePager) { LauncherPager(nativePager, firstHome) }
    fun leaveTemporaryWidgetPage() {
        val persistedPages = model.state.value.homePages
        if (pager.currentPage >= persistedPages)
            pager.requestScrollToPage((persistedPages - 1).coerceAtLeast(0))
    }
    var priorPendingPlacement by remember { mutableStateOf<WidgetPlacement?>(null) }
    LaunchedEffect(widgets.pendingPlacement, state.layout) {
        val pending = widgets.pendingPlacement
        if (pending != null) priorPendingPlacement = pending
        else priorPendingPlacement?.let { prior ->
            if (model.placement(prior.slot) == null && prior.page >= homePages) leaveTemporaryWidgetPage()
            priorPendingPlacement = null
        }
    }
    LaunchedEffect(resizeAfterAdd, widgets.pendingPlacement, state.layout) {
        val slot = resizeAfterAdd ?: return@LaunchedEffect
        if (widgets.pendingPlacement != null) return@LaunchedEffect
        resizeAfterAdd = null
        if (model.placement(slot) != null) { widgetSlot = slot; resizeSlot = slot }
    }
    val pageGestures = remember(nativePager) { PageGestureLimits(nativePager) }
    SideEffect { pageGestures.editing = drag.active || widgetSession != null || resizeSlot != null }
    val pageFling = androidx.compose.foundation.pager.PagerDefaults.flingBehavior(nativePager, pagerSnapDistance = pageGestures)
    // A settle that is cut short, by a window resize restarting the gesture handler or an
    // animation cancelled while Home pauses, must not leave Home resting between two pages.
    // Checked afresh after every attempt: a settle that is itself cut short is retried.
    LaunchedEffect(nativePager) {
        while (true) {
            snapshotFlow { !nativePager.isScrollInProgress && kotlin.math.abs(nativePager.currentPageOffsetFraction) > .0001f }
                .first { it }
            try {
                nativePager.animateScrollToPage(nativePager.currentPage)
                // A settle that ends off by a rounding error snaps, so the check cannot spin.
                if (kotlin.math.abs(nativePager.currentPageOffsetFraction) > .0001f)
                    nativePager.scrollToPage(nativePager.currentPage)
            } catch (interrupted: kotlinx.coroutines.CancellationException) {
                // A new swipe took over; the next check waits for it to finish.
                if (!kotlinx.coroutines.currentCoroutineContext().isActive) throw interrupted
                androidx.compose.runtime.withFrameNanos { }
            }
        }
    }
    val scope = rememberCoroutineScope()
    var previousHomePages by remember { mutableIntStateOf(homePages) }
    var previousEditRevision by remember { mutableIntStateOf(state.editRevision) }
    val focus = androidx.compose.ui.platform.LocalFocusManager.current
    val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    LaunchedEffect(pager, homePages) {
        snapshotFlow { pager.settledPage to drag.active }.distinctUntilChanged().collect { (page, moving) ->
            if (!moving) { savedPage = page; if (page in 0 until homePages) lastHomePage = page }
        }
    }
    LaunchedEffect(homePages, state.editRevision) {
        if (homePages != previousHomePages && !drag.active) {
            // Pin edits in the library keep the library selected; a completed drop stays on home.
            if (state.editRevision == previousEditRevision) {
                if (hasLibrary && pager.currentPage == previousHomePages) pager.scrollToPage(homePages)
                else if (pager.currentPage >= pageCount) pager.scrollToPage(homePages - 1)
            } else if (pager.currentPage >= homePages) pager.scrollToPage(homePages - 1)
        }
        previousHomePages = homePages
        previousEditRevision = state.editRevision
    }
    LaunchedEffect(pager.settledPage) { if (pager.settledPage != homePages) focus.clearFocus() }
    LaunchedEffect(state.verticalStatus) { onStatusMode(state.verticalStatus) }
    LaunchedEffect(homeRequests) { if (homeRequests > 0) {
        // An app can pause Home after the destination is visible but before its settle completes.
        val page = pager.currentPage.takeIf { it in 0 until homePages }
            ?: lastHomePage.coerceIn(0, homePages - 1)
        drag.clear(); widgetSession = null; resizeSlot = null; sheet = ""; widgetPackage = null
        widgetExactTarget = false; widgetPlacementMessage = null; selectedId = null; appMoveMenu = false
        openFolderId = null; createFolderFirstId = null; emptyCellIndex = null; spotlight = false; dockOpen = false
        focus.clearFocus(); keyboard?.hide()
        pager.animateScrollToPage(page)
    } }
    LaunchedEffect(searchRequests) { if (searchRequests > 0) { drag.clear(); widgetSession = null; resizeSlot = null; sheet = ""; widgetPackage = null; widgetExactTarget = false; selectedId = null
        if (!state.googleSearch || !onGoogleSearch(null)) spotlight = true
    } }
    val widgetPickerBack = {
        if (widgetSession != null) {
            leaveTemporaryWidgetPage(); widgetSession = null; widgetPlacementMessage = null
        } else {
            sheet = ""; widgetPackage = null; widgetExactTarget = false; widgetPlacementMessage = null
        }
    }
    BackHandler(enabled = sheet == "widgets") { widgetPickerBack() }
    BackHandler(enabled = sheet.isEmpty()) { if (resizeSlot != null) resizeSlot = null else if (drag.active) {
        val destination = if (drag.source?.target is DropTarget.Library) homePages else drag.originPage.coerceAtMost(homePages - 1)
        drag.clear(); scope.launch { pager.scrollToPage(destination) }
    } else if (selectedId != null) selectedId = null else { focus.clearFocus(); scope.launch { pager.animateScrollToPage(0) } } }
    val openLeftPage = { scope.launch { pager.animateScrollToPage(-1) }; Unit }
    val openLibrary = { scope.launch { pager.animateScrollToPage(homePages) }; Unit }

    // With the extra Home page, the pager's left position is that much more Home.
    val leftHome = state.leftPage == LeftPage.HOME
    val firstHomePosition = if (leftHome) -1 else 0
    val dragWindowPage = if (expandedWorkspace && (drag.active || widgetSession != null)) pager.settledPage else pager.currentPage
    val eligibleDragPages = remember(expandedWorkspace, dragWindowPage, visibleHomePages, leftHome) {
        when {
            expandedWorkspace && dragWindowPage in 0 until visibleHomePages ->
                setOfNotNull((dragWindowPage - 1).takeIf { it >= -1 }, dragWindowPage)
            // The left position shows the extra page, beside the unfolded-only page where there is room.
            leftHome && dragWindowPage == -1 -> if (expandedWorkspace) setOf(LEFT_HOME_PAGE, -1) else setOf(LEFT_HOME_PAGE)
            else -> setOf(dragWindowPage)
        }
    }
    /** The pager position showing the grid page [page]. */
    fun positionOfPage(page: Int) = if (page == LEFT_HOME_PAGE) -1 else page.coerceIn(0, homePages)
    /** The pages a widget can go on, in the order to look for room. */
    fun widgetPages() = (if (expandedWorkspace) listOf(-1) else emptyList()) + (0..homePages) + (if (leftHome) listOf(LEFT_HOME_PAGE) else emptyList())
    fun widgetRequestedPage(index: Int) = homeCellPage(index).let { page -> if (page in widgetPages()) page else page.coerceIn(0, homePages) }
    /** The grid page before or after [page] on this screen; the cover has no unfolded-only page. */
    fun neighbourPage(page: Int, by: Int): Int {
        val pages = widgetPages().sorted()
        return pages.getOrElse(pages.indexOf(page) + by) { page }
    }
    // A large folder keeps the cell it was picked up by under the finger, as a widget does.
    fun largeFolderDrop(raw: DropTarget.Home, source: DragRegion): DropTarget.Home {
        val id = source.appId ?: return raw
        val anchor = state.layout.takeIf { it.folder(id)?.large == true }?.indexOfShortcut(id) ?: return raw
        val grabbed = homeCellLocal((source.target as? DropTarget.Home)?.index ?: anchor)
        val anchorLocal = homeCellLocal(anchor)
        val local = homeCellLocal(raw.index)
        val column = (local % GRID_COLUMNS - (grabbed % GRID_COLUMNS - anchorLocal % GRID_COLUMNS))
            .coerceIn(0, maxOf(0, state.homeColumns - 2))
        val row = (local / GRID_COLUMNS - (grabbed / GRID_COLUMNS - anchorLocal / GRID_COLUMNS))
            .coerceIn(0, maxOf(0, state.homeRows - 2))
        return DropTarget.Home(homeCellIndex(homeCellPage(raw.index), row * GRID_COLUMNS + column))
    }
    // An app picked up in an open folder moves within it until it leaves the folder's panel; then
    // the folder closes and the app goes on to Home, the dock or another folder.
    val folderDrag = drag.active && drag.source?.folderId != null && drag.source?.folderId == openFolderId
    LaunchedEffect(folderDrag) {
        if (folderDrag) {
            snapshotFlow { drag.moved && !drag.folderBounds.isEmpty && !drag.folderBounds.contains(drag.pointer) }.first { it }
            openFolderId = null
        }
    }
    val rawTarget = if (drag.active && !folderDrag) drag.destination(drag.pointer, eligibleDragPages)?.target else null
    val target = if (rawTarget is DropTarget.Home && drag.source?.target is DropTarget.Widget) {
        val slot = (drag.source!!.target as DropTarget.Widget).index
        model.placement(slot)?.let {
            DropTarget.Home(adjustedWidgetDropIndex(rawTarget.index, it, drag.source!!.bounds, drag.origin, state.homeColumns, state.homeRows))
        } ?: rawTarget
    } else if (rawTarget is DropTarget.Home && drag.source != null) largeFolderDrop(rawTarget, drag.source!!)
    else rawTarget
    val blockedDock = drag.moved && target is DropTarget.Dock &&
        if (drag.source?.folderId != null) state.dock.none { it == null }
        else drag.source?.appId?.let { !canPlaceInDock(state.layout, it) } == true
    // Resting on another app's icon groups the two into a folder instead of shifting the grid.
    val mergeRegion = if (drag.active && drag.moved) drag.mergeCandidate(drag.pointer, eligibleDragPages) else null
    val mergeIndex = (mergeRegion?.target as? DropTarget.Home)?.index
    val mergeIntoFolder = mergeRegion?.appId?.let(::isReservedFolderId) == true
    LaunchedEffect(mergeIndex) {
        drag.mergeArmed = false
        drag.mergeIndex = mergeIndex
        if (mergeIndex != null) {
            // An existing folder accepts the app at once; two apps need a deliberate pause.
            if (!mergeIntoFolder) delay(FOLDER_MERGE_DELAY_MS)
            drag.mergeArmed = true
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }
    val insertionTarget = target.takeIf { drag.moved && !blockedDock && mergeIndex == null }
    val widgetRawTarget = widgetSession?.let { session -> drag.regions.values.firstOrNull {
        it.target is DropTarget.Home && it.page in eligibleDragPages && it.bounds.contains(session.pointer)
    }?.target as? DropTarget.Home }
    val widgetDraft = widgetSession?.let { session -> session.candidate ?: widgetRawTarget?.let { cell ->
        widgetCandidate(state.layout, session.slot, session.targetIndex ?: cell.index, session.span.width, session.span.height)
    } ?: session.targetIndex?.let { widgetCandidate(state.layout, session.slot, it, session.span.width, session.span.height) } }
    val dropHomePage = if (pager.currentPage >= visibleHomePages)
        lastHomePage.coerceIn(0, homePages - 1) else pager.currentPage.coerceIn(firstHomePosition, homePages)
    val previewLayout = remember(state.layout, drag.source, insertionTarget, drag.moved) {
        val id = drag.source?.appId
        when {
            id != null && insertionTarget is DropTarget.Home -> dropApp(state.layout, id, insertionTarget)
            id != null && insertionTarget is DropTarget.Dock -> dropApp(state.layout, id, insertionTarget)
            drag.source?.target is DropTarget.Widget && insertionTarget is DropTarget.Home ->
                moveWidget(state.layout, (drag.source!!.target as DropTarget.Widget).index, insertionTarget.index)
            else -> state.layout
        }
    }
    val edgeWidth = with(LocalDensity.current) { 30.dp.toPx() }
    // How far a finger may wander while holding a widget before it counts as moving it.
    val widgetHoldWander = with(LocalDensity.current) { 24.dp.toPx() }
    val edgePointer = widgetSession?.takeIf { it.dragging }?.pointer ?: drag.pointer
    val edgeActive = (drag.active && drag.moved && !folderDrag) || widgetSession?.dragging == true
    val edge = if (!edgeActive) 0 else dragEdgeDirection(edgePointer, drag.rootBounds, edgeWidth)
    LaunchedEffect(edgeActive, edge) {
        if (edge != 0) while (drag.active || widgetSession?.dragging == true) {
            // Opening the empty page after the last one makes a new page, so it asks for a longer hold.
            delay(if (edge > 0 && pager.currentPage + 1 >= homePages) NEW_PAGE_HOLD_MS else PAGE_TURN_HOLD_MS)
            val next = (pager.currentPage + edge).coerceIn(firstHomePosition, homePages)
            if ((!drag.active && widgetSession?.dragging != true) || next == pager.currentPage) break
            // Do not key this effect on currentPage: it changes halfway through the
            // animation and would cancel the turn before the inner grid is visible.
            // Once the hold commits a turn, finish its animation while the finger moves
            // into the incoming page. Leaving the edge cancels only the next hold timer.
            scope.launch { pager.animateScrollToPage(next) }.join()
        }
    }
    fun finishDrag(cancelled: Boolean) {
        val source = drag.source ?: return
        val moved = drag.moved && (source.target !is DropTarget.Widget || (drag.pointer - drag.origin).getDistance() > widgetHoldWander)
        // Let go within its open folder, an app takes the place it was shown in.
        source.folderId?.takeIf { it == openFolderId }?.let { folderId ->
            val index = drag.folderDropId?.let { state.layout.folder(folderId)?.appIds?.indexOf(it) }
            if (moved && !cancelled && source.appId != null && index != null && index >= 0) model.moveFolderApp(folderId, source.appId, index)
            drag.clear()
            return
        }
        val rawDestination = if (moved && !cancelled) drag.destination(drag.pointer, eligibleDragPages)?.target else null
        val destination = if (rawDestination is DropTarget.Home && source.target is DropTarget.Widget) {
            model.placement(source.target.index)?.let {
                DropTarget.Home(adjustedWidgetDropIndex(rawDestination.index, it, source.bounds, drag.origin, state.homeColumns, state.homeRows))
            }
                ?: rawDestination
        } else if (rawDestination is DropTarget.Home) largeFolderDrop(rawDestination, source)
        else rawDestination
        val merge = drag.mergeCandidate(drag.pointer, eligibleDragPages)
            ?.takeIf { moved && !cancelled && drag.mergeArmed && (it.target as? DropTarget.Home)?.index == drag.mergeIndex }
        val changed = when {
            merge != null && source.appId != null && isReservedFolderId(merge.appId!!) ->
                model.addAppToFolder(merge.appId, source.appId)
            merge != null && source.appId != null ->
                model.createFolder(merge.appId!!, source.appId, (merge.target as DropTarget.Home).index) != null
            source.folderId != null && destination is DropTarget.Folder ->
                model.addAppToFolder(destination.id, source.appId ?: "")
            source.folderId != null && destination != null && source.appId != null ->
                model.removeAppFromFolder(source.folderId, source.appId, destination)
            destination == DropTarget.Remove -> model.removePlacement(source.target)
            destination is DropTarget.Home && source.target is DropTarget.Widget -> model.moveWidgetTo(source.target.index, destination.index)
            destination != null && source.appId != null -> model.applyDrop(source.appId, destination)
            else -> false
        }
        val returnToLibrary = source.target is DropTarget.Library && source.folderId == null && !changed
        val destinationHomePage = (destination as? DropTarget.Home)?.index?.let(::homeCellPage)
        val currentWindow = pager.settledPage.coerceIn(firstHomePosition, visibleHomePages - 1)
        val page = when (destination) {
            is DropTarget.Home -> if (expandedWorkspace && homeCellPage(destination.index) in eligibleDragPages) currentWindow
                else positionOfPage(destinationHomePage!!)
            is DropTarget.Dock -> dropHomePage
            is DropTarget.Widget -> 0
            else -> if (source.target is DropTarget.Library) pager.currentPage else drag.originPage
        }
        scope.launch {
            // Let a new home page compose before removing the temporary drop page.
            withFrameNanos { }
            drag.clear()
            withFrameNanos { }
            pager.scrollToPage(if (returnToLibrary) model.state.value.homePages else page.coerceIn(firstHomePosition, model.state.value.homePages - 1))
            if (!moved && !cancelled) {
                if (source.target is DropTarget.Dock) {
                    val docked = model.state.value.dock.getOrNull(source.target.index)
                    val recent = dockRecentApps[source.target.index]?.id
                    if (docked != null && isFolderId(docked)) openFolderId = docked
                    else if (docked != null || recent != null) {
                        selectedId = docked ?: recent; appMenuAnchor = source.bounds; appMenuDock = source.target.index
                    }
                    else { dockSlot = source.target.index; sheet = "dock" }
                }
                else if (source.target is DropTarget.Widget) { widgetSlot = source.target.index; resizeSlot = source.target.index }
                else if (source.appId?.let(::isFolderId) == true) openFolderId = source.appId
                else if (source.folderId == null) { selectedId = source.appId; appMenuAnchor = source.bounds; appMenuDock = null }
            }
        }
    }

    // Soften Home behind an open folder so the folder reads as the one surface in focus. No
    // layer is added while closed.
    val backdropBlurred = openFolderId != null || spotlight
    val folderBlur by animateDpAsState(if (backdropBlurred) FOLDER_BACKDROP_BLUR else 0.dp, label = "folder blur")
    val behindFolder = if (folderBlur > 0.dp) Modifier.blur(folderBlur) else Modifier
    // The wallpaper blurs fully behind an open folder or search, and as All apps or the news
    // page slides in, so their labels stay readable on busy wallpapers. The dock instead frosts
    // only the wallpaper behind itself; see frostedWallpaper.
    val leftPageOnWallpaper = leftHome
    val wallpaperBlurState = remember(nativePager, firstHome, visibleHomePages, hasLibrary, leftPageOnWallpaper) {
        derivedStateOf {
            val position = nativePager.currentPage + nativePager.currentPageOffsetFraction - firstHome
            // The extra Home page is Home like any other, on the wallpaper as it is.
            val panel = maxOf(if (leftPageOnWallpaper) 0f else (-position).coerceIn(0f, 1f),
                if (hasLibrary) (position - (visibleHomePages - 1)).coerceIn(0f, 1f) else 0f)
            maxOf(panel, folderBlur / FOLDER_BACKDROP_BLUR)
        }
    }
    val wallpaperBlurProgress by wallpaperBlurState
    SideEffect { WallpaperBlurState.source = wallpaperBlurState }
    // Android's wallpaper lies behind this window, so the window blurs it where Android allows
    // that. Samsung turns cross-window blur off but offers its own (SamsungBlur); elsewhere
    // without it Home draws a blurred stand-in of the wallpaper instead.
    val windowManager = launcherActivity.windowManager
    var windowBlurs by remember { mutableStateOf(windowManager.isCrossWindowBlurEnabled) }
    DisposableEffect(windowManager) {
        val listener = java.util.function.Consumer<Boolean> { windowBlurs = it }
        windowManager.addCrossWindowBlurEnabledListener(listener)
        onDispose { windowManager.removeCrossWindowBlurEnabledListener(listener) }
    }
    val wallpaperBlurPx = with(LocalDensity.current) { WALLPAPER_BACKDROP_BLUR.toPx() }
    LaunchedEffect(windowBlurs, wallpaperBlurPx) {
        var applied = -1
        // Android's wallpaper is hidden behind one iDuo draws, which blurs itself.
        snapshotFlow { if (windowBlurs && HomeWallpaper.image == null) (wallpaperBlurProgress * wallpaperBlurPx).roundToInt() else 0 }.collect { radius ->
            // Each change relayouts the window, so small steps mid-swipe are skipped.
            if (radius == 0 || radius >= wallpaperBlurPx.roundToInt() || kotlin.math.abs(radius - applied) >= 4) {
                if (radius != applied) launcherActivity.window.setWallpaperBlur(radius)
                applied = radius
            }
        }
    }
    DisposableEffect(Unit) { onDispose { launcherActivity.window.setWallpaperBlur(0) } }
    // Let a wallpaper wider than the screen scroll with the Home pages.
    LaunchedEffect(nativePager, homePages, firstHome) {
        val wallpapers = android.app.WallpaperManager.getInstance(launcherActivity)
        val span = (homePages - 1).coerceAtLeast(1).toFloat()
        wallpapers.setWallpaperOffsetSteps(1f / span, 1f)
        snapshotFlow { nativePager.currentPage + nativePager.currentPageOffsetFraction - firstHome }.collect { position ->
            val token = launcherActivity.window.decorView.windowToken ?: return@collect
            val xOffset = if (homePages > 1) (position / span).coerceIn(0f, 1f) else .5f
            WallpaperFrost.xOffset = xOffset
            wallpapers.setWallpaperOffsets(token, xOffset, .5f)
        }
    }
    FollowHomeWallpaper()
    // Home draws a wallpaper iDuo set itself, with each screen's crop, and blurs it itself too.
    val ownWallpaper = HomeWallpaper.image != null
    Box(Modifier.fillMaxSize().testTag("launcher-root").homeDragInput(drag,
        enabled = sheet.isEmpty() && !showFirstRun && selectedId == null && resizeSlot == null && !spotlight && pager.currentPage >= 0,
        page = pager.currentPage, eligiblePages = eligibleDragPages, onStart = {
            focus.clearFocus(); keyboard?.hide(); haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            if (drag.source?.target is DropTarget.Library) scope.launch {
                withFrameNanos { }
                pager.scrollToPage(lastHomePage.coerceIn(0, homePages - 1))
            }
        },
        onFinish = { cancelled -> finishDrag(cancelled) })) {
        HomeWallpaperLayer(wallpaperBlurProgress)
        val samsungBlurs = !ownWallpaper && !windowBlurs && SamsungBlur.available
        if (samsungBlurs) {
            // Each change of Samsung's blur redraws the window behind, so it moves in steps.
            val step by remember { derivedStateOf { (wallpaperBlurProgress * SAMSUNG_BLUR_STEPS).roundToInt() } }
            if (step > 0) SamsungWallpaperBlur(WALLPAPER_BACKDROP_BLUR * step / SAMSUNG_BLUR_STEPS, 0.dp, Color.Transparent,
                Modifier.fillMaxSize().testTag("wallpaper-blur"))
        } else if (!ownWallpaper && !windowBlurs && wallpaperBlurProgress > 0f) WallpaperStandIn(Modifier.fillMaxSize()
            .graphicsLayer { alpha = wallpaperBlurProgress }
            .blur(WALLPAPER_BACKDROP_BLUR, androidx.compose.ui.draw.BlurredEdgeTreatment.Rectangle)
            .testTag("wallpaper-blur"))
        BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            val wide = !coverScreen && maxWidth.value >= 650f
            val preset = if (wide) state.expanded else state.compact
            // The activity picks the screen's layout before drawing; this follows window resizes.
            LaunchedEffect(wide) { model.showDisplay(!wide) }
            val density = LocalDensity.current
            val inLibrary = hasLibrary && pager.currentPage == visibleHomePages
            // The inner screen always shows its dock; only the cover's may slide in or hide.
            val dockMode = if (wide) DockMode.SHOWN else state.dockMode
            // Status above the dock, always on the inner screen and by choice on the cover, keeps
            // the right column even while the cover's dock slides in or hides.
            val statusRail = state.verticalStatus && (wide || !state.coverStatusAtTop)
            val dockColumn = dockMode == DockMode.SHOWN || statusRail
            // On the cover, status runs across the top: in the camera's band when there is one.
            val coverStatus = !wide && state.verticalStatus && state.coverStatusAtTop
            val topInset = with(density) { WindowInsets.safeDrawing.getTop(this).toDp() }
            val coverStatusHeight = maxOf(topInset, 36.dp)
            val topBar = if (coverStatus) (coverStatusHeight - topInset).value else 0f
            var statusHeight by remember { mutableFloatStateOf(0f) }
            // The normal rail starts with an empty 20dp location slot and a 3dp gap, which nothing has to clear.
            val statusInset = if (maxHeight < 500.dp) 0f else 23f
            val geometry = homeGeometry(maxWidth.value, maxHeight.value, preset, state.labels,
                statusRailHeight = if (statusRail) statusHeight else 0f, statusRailInset = if (statusRail) statusInset else 0f,
                labelHeight = with(density) { 14.sp.toDp().value } + 6f, inLibrary = inLibrary,
                homeBottomSpace = if (isDefaultHome) 44f else 88f, dockSlots = state.dock.size, homeRows = state.homeRows,
                columns = state.homeColumns, dockColumn = dockColumn, topBar = topBar, cover = !wide)
            // The most Home rows this screen can show in full, measured like the page itself.
            val maxRowsFit = (GRID_ROWS downTo DEFAULT_HOME_ROWS + 1).firstOrNull { rows ->
                homeGeometry(maxWidth.value, maxHeight.value, preset, state.labels,
                    labelHeight = with(density) { 14.sp.toDp().value } + 6f,
                    homeBottomSpace = if (isDefaultHome) 44f else 88f, homeRows = rows,
                    columns = state.homeColumns, dockColumn = dockColumn, topBar = topBar, cover = !wide).gridFits
            } ?: DEFAULT_HOME_ROWS
            SideEffect {
                resizePitchX = with(density) { (geometry.gridWidth / state.homeColumns).dp.toPx() }
                resizeTopPitch = with(density) { ((geometry.widgetHeight + 18f) / 2f).dp.toPx() }
                resizeAppPitch = with(density) { geometry.rowHeight.dp.toPx() }
            }
            LaunchedEffect(geometry.gridWidth, geometry.widgetHeight, geometry.rowHeight) { resizeSlot = null }
            SideEffect { expandedWorkspace = geometry.expanded }
            LaunchedEffect(geometry.expanded) {
                if (!geometry.expanded) {
                    val sessionTargetsLeading = widgetSession?.let { session ->
                        session.candidate?.page == -1 || session.targetIndex?.let(::homeCellPage) == -1
                    } == true
                    val savedTargetLeading = widgetTargetIndex != Int.MIN_VALUE && homeCellPage(widgetTargetIndex) == -1
                    if (sessionTargetsLeading || savedTargetLeading) {
                        widgetSession = null
                        widgetTargetIndex = Int.MIN_VALUE
                        widgetExactTarget = false
                        widgetPackage = null
                        widgetProfileSerial = null
                        widgetPlacementMessage = null
                        sheet = ""
                    }
                    val dragTouchesLeading = drag.source?.page == -1 ||
                        ((target as? DropTarget.Home)?.index?.let(::homeCellPage) == -1)
                    if (dragTouchesLeading) {
                        drag.clear()
                    }
                }
            }
            val contentHeight = maxHeight
            val panelWidth = maxWidth - geometry.homeWidth.dp
            val pagerWidth = if (dockColumn) maxWidth - preset.dockWidth.dp - 28.dp else maxWidth
            val leftColumnOrigin = (maxWidth / 2f - geometry.gridWidth.dp) / 2f - 16.dp
            val homeStride = panelWidth - leftColumnOrigin
            val bottomSpace = if (isDefaultHome) 44.dp else 88.dp
            val workspaceMotion = if (geometry.expanded) remember(firstHome, visibleHomePages, pagerWidth, homeStride, density, state.libraryFolders) {
                // The library's folders fill one pane beside the last Home page, like another page;
                // the left page always takes one pane beside the first.
                WorkspacePageMotion(firstHome, visibleHomePages, with(density) { pagerWidth.toPx() }, with(density) { homeStride.toPx() },
                    libraryStride = with(density) { (if (state.libraryFolders) homeStride else pagerWidth).toPx() },
                    leftStride = with(density) { homeStride.toPx() })
            } else null
            val dockScroll = rememberScrollState()
            val dockShown = dockMode == DockMode.SHOWN || (dockMode == DockMode.SLIDE && (dockOpen || drag.active))
            var dockDragging by remember { mutableStateOf(false) }
            LaunchedEffect(dockShown, dockDragging) {
                if (!dockDragging) dockReveal.animateTo(if (dockShown) 1f else 0f,
                    androidx.compose.animation.core.spring(stiffness = androidx.compose.animation.core.Spring.StiffnessMediumLow))
            }
            // The slide covers the dock, its 12dp margin and a little more, so no edge peeks out.
            val dockTravel = with(density) { (preset.dockWidth + 24f).dp.toPx() }
            // Read only by gesture code, so plain holders: layout writes them without recomposing.
            val dockBounds = remember { arrayOf(androidx.compose.ui.geometry.Rect.Zero) }
            val dockHandleBounds = remember { arrayOf(androidx.compose.ui.geometry.Rect.Zero) }
            val dockDrag: (Float) -> Unit = { dx ->
                scope.launch { dockReveal.snapTo((dockReveal.value - dx / dockTravel).coerceIn(0f, 1f)) }
            }
            var dockDragStart by remember { mutableFloatStateOf(0f) }
            val dockDragBegin: (Offset) -> Unit = { dockDragging = true; dockDragStart = dockReveal.value }
            val dockDragEnd: () -> Unit = {
                dockDragging = false
                // A short pull is enough either way: a sixth of the way in opens it, a sixth out closes it.
                dockOpen = if (dockDragStart >= .5f) dockReveal.value > .85f else dockReveal.value > .15f
                scope.launch { dockReveal.animateTo(if (dockOpen || drag.active) 1f else 0f) }
            }
            var gestureOriginInRoot by remember { mutableStateOf(Offset.Zero) }
            var gestureOriginInWindow by remember { mutableStateOf(Offset.Zero) }
            val pagerInputEnabled = pager.currentPage in -firstHome..visibleHomePages && !drag.active &&
                widgetSession == null && resizeSlot == null && sheet.isEmpty() && !showFirstRun && selectedId == null &&
                openFolderId == null && emptyCellIndex == null && createFolderFirstId == null && !spotlight &&
                launcherActivity.backups.preview == null && !launcherActivity.backups.pickerPending &&
                !launcherActivity.backgrounds.pickerPending && widgets.setupStatus == null &&
                widgets.reconfigureWidgetId == null
            // Only bare wallpaper on a Home page locks; icons, widgets and the dock keep their taps.
            val lockAt by rememberUpdatedState { point: Offset ->
                val page = pager.currentPage
                val region = drag.hit(point + gestureOriginInRoot, setOf(page - 1, page))
                if (state.doubleTapLock && pagerInputEnabled && page in firstHomePosition until visibleHomePages &&
                    (region == null || region.target is DropTarget.Home && !region.movable)) launcherActivity.lockScreen()
            }
            SideEffect {
                drag.onEmptyCellDoubleTap = {
                    if (state.doubleTapLock && pagerInputEnabled && pager.currentPage in firstHomePosition until visibleHomePages) launcherActivity.lockScreen()
                }
            }
            // A clock or date has nothing of its own to open, so a press of any length gets the frame
            // a long press gives. The panel asks to be replaced, and a broken widget needs its menu.
            val widgetPressed: (Int) -> Unit = { slot ->
                widgetSlot = slot
                if (model.placement(slot)?.id == CLOCK_WIDGET || model.placement(slot)?.id == DATE_WIDGET) resizeSlot = slot
                else sheet = "widgetActions"
            }
            val emptyCellPressed: (Int) -> Unit = { index ->
                emptyMenuAnchor = drag.regions[DropTarget.Home(index)]?.bounds
                emptyCellIndex = index
            }
            val openHomeOptionsAt by rememberUpdatedState { point: Offset, width: Int ->
                val page = pager.currentPage
                val leftHalf = geometry.expanded && point.x < width / 2f
                val targetPage = when {
                    page == -1 -> if (geometry.expanded && !leftHalf) -1 else LEFT_HOME_PAGE
                    leftHalf -> page - 1
                    else -> page
                }
                val overItem = drag.hit(point + gestureOriginInRoot, setOf(page - 1, page))?.movable == true
                if (pagerInputEnabled && page in firstHomePosition until visibleHomePages && !overItem) {
                    val pressed = point + gestureOriginInRoot
                    emptyMenuAnchor = androidx.compose.ui.geometry.Rect(pressed.x, pressed.y, pressed.x, pressed.y)
                    emptyCellIndex = firstEmptyHomeCell(state, targetPage)
                }
            }
            // Positive IDs are provider-owned Android views. Leave their vertical stream untouched
            // so scrollable widgets retain native gesture handling. A dock that can scroll in the
            // swipe's direction also keeps it.
            fun homeOwnsVerticalSwipe(point: Offset, upward: Boolean): Boolean {
                val page = pager.currentPage
                if (page !in firstHomePosition until visibleHomePages) return false
                val region = drag.hit(point + gestureOriginInRoot, eligibleDragPages)
                val rootOnScreen = IntArray(2).also(launcherRootView::getLocationOnScreen)
                val screenPoint = point + gestureOriginInWindow +
                    Offset(rootOnScreen[0].toFloat(), rootOnScreen[1].toFloat())
                val dockScrolls = if (upward) dockScroll.canScrollForward else dockScroll.value > 0
                return !(region?.target is DropTarget.Dock && dockScrolls) &&
                    !nativeWidgetConsumesVerticalGesture(launcherRootView, screenPoint)
            }
            Box(Modifier.fillMaxSize().then(behindFolder).onGloballyPositioned {
                gestureOriginInRoot = it.boundsInRoot().topLeft
                gestureOriginInWindow = it.boundsInWindow().topLeft
            }.onePageGestures(
                nativePager,
                pageGestures,
                motion = workspaceMotion,
                enabled = pagerInputEnabled,
                // Positive IDs are provider-owned Android views. Leave their vertical
                // stream untouched so scrollable widgets retain native gesture handling.
                // A dock that is already scrolled also gets first use of a downward drag.
                canStartDownwardSwipe = { point -> homeOwnsVerticalSwipe(point, upward = false) },
                onDownwardSwipe = if (state.swipeDownShade) launcherActivity::openSystemShade else null,
                canStartUpwardSwipe = { point -> homeOwnsVerticalSwipe(point, upward = true) },
                onUpwardSwipe = if (state.swipeUpSearch) ({ spotlight = true }) else null,
                childPagesHorizontally = { point, travel ->
                    val rootPoint = point + gestureOriginInRoot
                    // A sliding dock takes a leftward swipe at its edge handle and a rightward one over itself.
                    (dockMode == DockMode.SLIDE && ((travel < 0f && !dockOpen && dockHandleBounds[0].contains(rootPoint)) ||
                        (travel > 0f && dockOpen && dockBounds[0].contains(rootPoint)))) ||
                        drag.childPager?.let { child -> child.bounds().contains(rootPoint) && child.canPage(travel) } == true
                },
            ).pointerInput(Unit) {
                // Bare wallpaper anywhere on Home opens Home options. Icons, cells, the dock and
                // controls consume their own presses first, and a page swipe cancels this one.
                detectTapGestures(onTap = { dockOpen = false },
                    onLongPress = { openHomeOptionsAt(it, size.width) }, onDoubleTap = { lockAt(it) })
            }) {
            val leftPageTitle = stringResource(leftPageTitle(state.leftPage))
            val pagerModifier = Modifier.fillMaxHeight().width(pagerWidth).testTag("app-pager")
                .semantics { stateDescription = if (pager.currentPage == -1) leftPageTitle
                    else if (hasLibrary && pager.currentPage == visibleHomePages) launcherActivity.getString(R.string.all_apps)
                    else launcherActivity.getString(R.string.home_page_of, pager.currentPage + 1, visibleHomePages) }
            if (geometry.expanded) {
                Box(pagerModifier) {
                    // PagerState remains the source of truth for snapping, accessibility state,
                    // and programmatic page requests.
                    HorizontalPager(nativePager, Modifier.fillMaxSize(), userScrollEnabled = false,
                        key = { if (it < firstHome) "left" else if (it - firstHome == visibleHomePages) "library" else "home-${it - firstHome}" }) { }
                    ExpandedWorkspace(
                        nativePager = nativePager, motion = workspaceMotion!!, firstHome = firstHome,
                        visibleHomePages = visibleHomePages, panelWidth = panelWidth,
                        contentHeight = contentHeight, bottomSpace = bottomSpace, geometry = geometry,
                        state = state, previewSlots = previewLayout.slots, previewLeadingSlots = previewLayout.leadingSlots, previewLeftSlots = previewLayout.leftSlots,
                        previewWidgetPlacements = previewLayout.widgetPlacements, appsById = appsById,
                        widgets = widgets, drag = drag, target = target, insertionTarget = insertionTarget,
                        libraryQuery = libraryQuery, onLibraryQuery = { libraryQuery = it },
                        onLaunch = onLaunch, onLaunchFrom = onLaunchFrom, onPinned = model::setPinned,
                        onTurnOnWork = { model.turnOnWork(it) },
                        onActions = { selectedId = it.id }, onWidget = widgetPressed,
                        onFolder = { openFolderId = it },
                        onEmptyWidget = emptyCellPressed,
                        onRefresh = model::refresh,
                    )
                }
            } else {
                HorizontalPager(nativePager, pagerModifier,
                    // Keep adjacent Home panes attached so ordinary back-and-forth paging does
                    // not synchronously inflate provider RemoteViews inside the gesture frame.
                    beyondViewportPageCount = 1,
                    userScrollEnabled = !drag.active && resizeSlot == null, flingBehavior = pageFling,
                    key = { if (it < firstHome) "left" else if (it - firstHome == visibleHomePages) "library" else "home-${it - firstHome}" }) { physicalPage ->
                    val page = physicalPage - firstHome
                    if (page == -1) {
                        if (leftHome) Row(Modifier.fillMaxSize().testTag("home-surface")) {
                            HomePagePane(LEFT_HOME_PAGE, state, previewLayout.slots, previewLayout.leadingSlots, previewLayout.widgetPlacements, appsById, geometry, contentHeight,
                                bottomSpace, widgets, drag, target, insertionTarget, showLargeWidget = false,
                                onLaunch = onLaunchFrom, onActions = { selectedId = it.id },
                                onWidget = widgetPressed,
                                onFolder = { openFolderId = it },
                                onEmptyWidget = emptyCellPressed,
                                onRefresh = model::refresh, previewLeftSlots = previewLayout.leftSlots)
                        }
                        else NewsPage(Modifier.fillMaxSize().padding(start = 16.dp, top = 16.dp, bottom = bottomSpace),
                            active = pager.currentPage == -1, mode = state.leftPage)
                    } else if (page == visibleHomePages) {
                        AppLibrary(state, libraryQuery, { libraryQuery = it }, onLaunch, model::setPinned,
                            onActions = { selectedId = it.id }, modifier = Modifier.fillMaxSize().padding(start = 16.dp, top = 16.dp, bottom = bottomSpace).testTag("library-page"),
                            drag = drag, page = visibleHomePages, onLaunchFrom = onLaunchFrom, onTurnOnWork = { model.turnOnWork(it) })
                    } else {
                        Row(Modifier.fillMaxSize().testTag("home-surface")) {
                            HomePagePane(page, state, previewLayout.slots, previewLayout.leadingSlots, previewLayout.widgetPlacements, appsById, geometry, contentHeight,
                                bottomSpace, widgets, drag, target, insertionTarget, showLargeWidget = false,
                                onLaunch = onLaunchFrom, onActions = { selectedId = it.id },
                                onWidget = widgetPressed,
                                onFolder = { openFolderId = it },
                                onEmptyWidget = emptyCellPressed,
                                onRefresh = model::refresh, previewLeftSlots = previewLayout.leftSlots)
                        }
                    }
                }
            }
            // Sheets bring back Android's own status bar in the same band, so this one steps aside.
            val systemBarShown = (sheet.isNotEmpty() && sheet != "widgetActions") || selectedId != null
            if (coverStatus && !systemBarShown) CoverStatusBar(deviceStatus, Modifier.align(Alignment.TopStart).offset(y = -topInset)
                .fillMaxWidth().height(coverStatusHeight).padding(horizontal = 20.dp))
            if (statusRail) StatusRail(deviceStatus,
                Modifier.align(Alignment.TopEnd).padding(end = 12.dp).offset(y = (geometry.statusTop - statusInset).dp)
                    .width(preset.dockWidth.dp).onSizeChanged {
                        statusHeight = (with(density) { it.height.toDp().value } - statusInset).coerceAtLeast(0f)
                    },
                compact = contentHeight < 500.dp, iconSize = dockIconSize(geometry.iconSize).dp)
            val dockGlass = state.dockBackground
            val dockLiquid = dockGlass && state.glassStyle == GlassStyle.LIQUID
            val glassAccent = LocalGlassAccent.current
            val dockFrost = glassAccent?.copy(alpha = FROSTED_ACCENT_DOCK_TINT) ?: Glass.copy(alpha = .32f)
            if (dockMode != DockMode.HIDDEN) Surface(Modifier.align(Alignment.TopEnd).padding(end = 12.dp).offset(y = geometry.dockTop.dp)
                .width(preset.dockWidth.dp).height(geometry.dockHeight.dp).graphicsLayer {
                    // Composite the stationary dock independently of the shared pager layer.
                    compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen
                    translationX = (1f - dockReveal.value) * dockTravel
                }.onGloballyPositioned { dockBounds[0] = it.boundsInRoot() }
                .then(if (dockLiquid) Modifier.liquidGlass(RoundedCornerShape(30.dp), refract = true)
                    else if (dockGlass) Modifier.frostedWallpaper(RoundedCornerShape(30.dp)) else Modifier)
                .then(if (dockMode == DockMode.SLIDE) Modifier.pointerInput(Unit) {
                    detectHorizontalDragGestures(onDragStart = dockDragBegin, onDragEnd = dockDragEnd,
                        onDragCancel = dockDragEnd) { change, dx -> if (dx > 0f || dockReveal.value < 1f) { change.consume(); dockDrag(dx) } }
                } else Modifier).testTag("dock"),
                // Frosted glass covers what lies behind, so icons under a sliding dock do not show through.
                shape = RoundedCornerShape(30.dp), color = when {
                    dockLiquid -> glassAccent?.copy(alpha = LIQUID_ACCENT_DOCK_TINT) ?: Color.White.copy(alpha = LIQUID_DOCK_TINT)
                    dockGlass -> dockFrost
                    else -> Color.Transparent
                },
                border = if (dockGlass && !dockLiquid) androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = .3f)) else null) {
                if (dockGlass && !dockLiquid && !ownWallpaper && SamsungBlur.available)
                    SamsungWallpaperBlur(DOCK_SAMSUNG_BLUR, 30.dp, dockFrost, Modifier.fillMaxSize())
                Column(Modifier.padding(vertical = 8.dp).verticalScroll(dockScroll)) {
                    DockAppColumn(state.dock, previewLayout.dock, appsById, geometry.dockRowHeight,
                        dockIconSize(geometry.iconSize), drag, insertionTarget,
                        onLaunch = onLaunchFrom, onChoose = { dockSlot = it; sheet = "dock" },
                        folders = state.folders, onFolder = { openFolderId = it },
                        recents = if (drag.active) emptyMap() else dockRecentApps)
                }
            }
            if (dockMode == DockMode.SLIDE && dockReveal.value < 1f) {
                // Android lets an app claim at most 200dp of an edge from the back gesture, so
                // the handle is that tall, centred on the dock.
                val handleHeight = minOf(200f, geometry.dockHeight)
                Box(Modifier.align(Alignment.TopEnd).offset(y = (geometry.dockTop + (geometry.dockHeight - handleHeight) / 2f).dp)
                    .width(28.dp).height(handleHeight.dp).systemGestureExclusion()
                    .onGloballyPositioned { dockHandleBounds[0] = it.boundsInRoot() }
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures(onDragStart = dockDragBegin, onDragEnd = dockDragEnd,
                            onDragCancel = dockDragEnd) { change, dx -> change.consume(); dockDrag(dx) }
                    }
                    .semantics { contentDescription = launcherActivity.getString(R.string.dock_show) }
                    .clickable { dockOpen = true }.testTag("dock-handle"),
                    contentAlignment = Alignment.CenterEnd) {
                    Box(Modifier.padding(end = 4.dp).width(4.dp).height(56.dp)
                        .graphicsLayer { alpha = 1f - dockReveal.value }
                        .background(Color.White.copy(alpha = .7f), RoundedCornerShape(2.dp)))
                }
            }
            Column(Modifier.align(Alignment.BottomStart).width(pagerWidth).padding(start = 16.dp, bottom = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                if (!isDefaultHome) FilledTonalButton(onClick = { sheet = ""; onMakeDefault() }, Modifier.heightIn(min = 48.dp).testTag("home-setup")) {
                    Icon(Icons.Rounded.Home, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text(stringResource(R.string.set_as_home_app))
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                    // The extra Home page is one more dot; news keeps its icon.
                    if (leftHome) Box(Modifier.size(28.dp).clip(CircleShape).clickable { openLeftPage() }
                        .semantics { contentDescription = leftPageTitle }.testTag("left-page-link"), contentAlignment = Alignment.Center) {
                        Box(Modifier.size(if (pager.currentPage == -1) 6.dp else 4.dp)
                            .background(Color.White.copy(alpha = if (pager.currentPage == -1) 1f else .4f), CircleShape))
                    }
                    else if (!drag.active) IconButton(onClick = openLeftPage, Modifier.size(32.dp).testTag("left-page-link")) {
                        Icon(if (state.leftPage == LeftPage.RSS) Icons.Rounded.RssFeed else Icons.Rounded.Newspaper,
                            leftPageTitle,
                            tint = Color.White.copy(alpha = .65f), modifier = Modifier.size(17.dp))
                    }
                    if (visibleHomePages <= 6) repeat(visibleHomePages) { index ->
                        Box(Modifier.size(28.dp).clip(CircleShape).clickable { scope.launch { pager.animateScrollToPage(index) } }
                            .semantics { contentDescription = if (index == homePages) launcherActivity.getString(R.string.new_home_page)
                                else launcherActivity.getString(R.string.home_page, index + 1) }, contentAlignment = Alignment.Center) {
                            if (index == homePages) Icon(Icons.Rounded.Add, null, tint = Color.White, modifier = Modifier.size(14.dp))
                            else Box(Modifier.size(if (index == pager.currentPage) 6.dp else 4.dp).background(Color.White.copy(alpha = if (index == pager.currentPage) 1f else .4f), CircleShape))
                        }
                    } else Text("${minOf(pager.currentPage + 1, homePages)} / $homePages", color = Color.White, fontSize = 12.sp)
                    if (hasLibrary) IconButton(onClick = openLibrary, Modifier.size(32.dp).testTag("library-page-link")) {
                        Icon(Icons.AutoMirrored.Rounded.FormatListBulleted, stringResource(R.string.all_apps_page), tint = Color.White.copy(alpha = if (pager.currentPage == homePages) 1f else .6f), modifier = Modifier.size(17.dp))
                    }
                }
            }
            if (!inLibrary && !drag.active) Column(Modifier.align(Alignment.BottomEnd).padding(end = 12.dp, bottom = 6.dp)
                .width(preset.dockWidth.dp), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val controlSize = dockIconSize(geometry.iconSize).dp
                // A shortcut beside the page dots, so it gives way when a tall dock needs the room.
                val roomForBoth = contentHeight.value - geometry.dockTop - geometry.dockHeight >= 2 * controlSize.value + 22f
                if (pager.currentPage == -1 && !leftHome && roomForBoth) CircleControl(Icons.Rounded.ArrowForward, stringResource(R.string.back_to_home), "left-page-home", controlSize) { scope.launch { pager.animateScrollToPage(0) } }
                val searchBounds = remember { android.graphics.Rect() }
                Box(Modifier.onGloballyPositioned { searchBounds.set(it.boundsInWindow().toAndroidBounds()) }) {
                    CircleControl(Icons.Rounded.Search, stringResource(if (state.googleSearch) R.string.search_google else R.string.search_apps), "search", controlSize) {
                        if (!state.googleSearch || !onGoogleSearch(searchBounds)) spotlight = true
                    }
                }
            }
            if (sheet == "settings" || sheet == "settings:wallpaper") SettingsScreen(state, wide, model, isDefaultHome, maxRowsFit,
                page = if (sheet == "settings:wallpaper") SettingsPage.APPEARANCE else customizationPage,
                onPage = { customizationPage = it; sheet = "settings" },
                onMakeDefault = { sheet = ""; onMakeDefault() },
                onClose = { customizationPage = SettingsPage.OVERVIEW; sheet = "" }, onEditPins = { sheet = "pins" },
                onWidget = { widgetSlot = it; widgetPackage = null; widgetProfileSerial = null; widgetExactTarget = false; sheet = "widgets" },
                onAddWidget = { page -> widgetSlot = model.nextWidgetSlot(); widgetTargetIndex = page * HOME_CELLS; widgetPackage = null; widgetProfileSerial = null; widgetExactTarget = false; sheet = "widgets" },
                onRemoveWidget = widgets::remove,
                onExportLayout = { sheet = ""; launcherActivity.backups.startExport() },
                onImportLayout = { sheet = ""; launcherActivity.backups.startImport() },
                appearance = appearance, onAppearanceMode = onAppearanceMode,
                onAppearanceManual = onAppearanceManual, onAppearanceDeviceLocation = onAppearanceDeviceLocation,
                onAppearanceClear = onAppearanceClear,
                onShadeSetup = { sheet = ""; onShadeSetup() },
                homeGesturesOn = launcherActivity.homeGesturesEnabled,
                backgrounds = launcherActivity.backgrounds,
                onWallpaperSettings = { sheet = ""; onWallpaperSettings() }, homePage = pager.currentPage.coerceIn(0, homePages - 1))
            if (sheet.isNotEmpty() && sheet != "widgets" && sheet != "widgetActions" && !sheet.startsWith("settings")) {
                ModalBottomSheet(onDismissRequest = {
                    sheet = ""; widgetPackage = null; widgetExactTarget = false
                }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                    properties = ModalBottomSheetProperties(shouldDismissOnBackPress = false),
                    containerColor = MaterialTheme.colorScheme.surface) {
                    ModalDialogBackHandler { sheet = ""; widgetPackage = null; widgetExactTarget = false }
                    when (sheet) {
                        "dock" -> AppPicker(state.apps, dockSlot,
                            onSelect = {
                                if (canPlaceInDock(state.layout, it.id)) {
                                    model.applyDrop(it.id, DropTarget.Dock(dockSlot)); sheet = ""
                                }
                            },
                            onClear = { model.removePlacement(DropTarget.Dock(dockSlot)) },
                            onLongClick = { selectedId = it.id; sheet = "" },
                            canSelect = { canPlaceInDock(state.layout, it.id) },
                            blockedHint = if (state.dock.none { it == null }) stringResource(R.string.dock_full) else null)
                        "pins" -> Column(Modifier.fillMaxHeight(.9f).imePadding()) {
                            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalArrangement = Arrangement.End) {
                                TextButton(onClick = { sheet = "" }) { Text(stringResource(R.string.done)) }
                            }
                            AppLibrary(state, pinQuery, { pinQuery = it }, onLaunch, model::setPinned,
                                onActions = { selectedId = it.id; sheet = "" }, editing = true, modifier = Modifier.weight(1f).fillMaxWidth(),
                                onTurnOnWork = { model.turnOnWork(it) })
                        }
                    }
                }
            }
            // After an update, once: a notice at the top of Home that opens the changelog.
            var announced by remember { mutableStateOf("") }
            if (updatedTo != null) announced = updatedTo
            androidx.compose.animation.AnimatedVisibility(
                visible = updatedTo != null && sheet.isEmpty() && !showFirstRun && selectedId == null && resizeSlot == null &&
                    widgetSession == null && !spotlight && openFolderId == null && pager.currentPage >= 0,
                modifier = Modifier.align(Alignment.TopCenter).padding(top = (topBar + 8f).dp, start = 16.dp, end = 16.dp),
                enter = androidx.compose.animation.fadeIn() + androidx.compose.animation.slideInVertically { -it / 2 },
                exit = androidx.compose.animation.fadeOut() + androidx.compose.animation.slideOutVertically { -it / 2 },
            ) {
                UpdateCard(announced, onOpen = {
                    onUpdateSeen(); drag.clear(); dockOpen = false
                    customizationPage = SettingsPage.CHANGELOG; sheet = "settings"
                }, onClose = onUpdateSeen)
            }
            if (showFirstRun) {
                ModalBottomSheet(
                    onDismissRequest = onFinishFirstRun,
                    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                    containerColor = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.testTag("first-run-setup"),
                ) {
                    FirstRunSetupSheet(
                        isDefaultHome = isDefaultHome,
                        onMakeDefault = onMakeDefault,
                        onAddWidget = {
                            onFinishFirstRun()
                            widgetSlot = model.nextWidgetSlot()
                            widgetTargetIndex = pager.currentPage.coerceIn(0, homePages - 1) * HOME_CELLS
                            widgetPackage = null
                            widgetProfileSerial = null
                            widgetExactTarget = false
                            sheet = "widgets"
                        },
                        onExplore = onFinishFirstRun,
                        onSkip = onFinishFirstRun,
                    )
                }
            }
            if (sheet == "widgets") {
                val catalogProfiles = remember(state.profiles) { state.profiles.filter { it.isPersonal || it.isWork } }
                val selectedProfile = catalogProfiles.firstOrNull { it.userSerial == widgetProfileSerial }
                    ?: catalogProfiles.firstOrNull { it.isPersonal } ?: AppProfile(0, "Personal", true, false, false, true, true)
                val userManager = remember(launcherActivity) { launcherActivity.getSystemService(UserManager::class.java) }
                val providers = remember(widgetPackage, selectedProfile, sheet, state.apps) {
                    val user = userManager.getUserForSerialNumber(selectedProfile.userSerial)
                    if (user == null || !selectedProfile.available || !selectedProfile.unlocked || selectedProfile.quiet) emptyList()
                    else runCatching { widgetPackage?.let { widgets.providersForPackage(it, user) }
                        ?: widgets.providers(user) }.getOrDefault(emptyList()).filter { provider ->
                        provider.widgetCategory and AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN != 0 &&
                            provider.widgetFeatures and AppWidgetProviderInfo.WIDGET_FEATURE_HIDE_FROM_PICKER == 0
                    }
                }
                val catalog by produceState<List<WidgetCatalogEntry>?>(null, providers, selectedProfile.userSerial, sheet) {
                    value = withContext(Dispatchers.IO) { widgetCatalog(launcherActivity, providers, selectedProfile) }
                }
                val topPitch = (geometry.widgetHeight + 18f) / 2f
                val pickerSizing = remember(geometry, state.homeRows, state.homeColumns) { WidgetGridSizing(state.homeColumns, state.homeRows,
                    geometry.gridWidth / state.homeColumns, minOf(topPitch, geometry.rowHeight),
                    maxOf(topPitch, geometry.rowHeight), 10f, 18f,
                    topRowHeightDp = topPitch, appRowHeightDp = geometry.rowHeight) }
                val footprint: (AppWidgetProviderInfo) -> WidgetSpan? = { provider ->
                    widgets.sizing(provider, pickerSizing)?.preferred
                }
                VisualWidgetPicker(catalog, catalogProfiles.ifEmpty { listOf(selectedProfile) }, selectedProfile,
                    onSelectProfile = { widgetProfileSerial = it.userSerial; widgetPlacementMessage = null },
                    onTurnOnWork = { model.turnOnWork(it) }, hiddenForDrag = widgetSession != null,
                    footprint = footprint,
                    onBack = widgetPickerBack,
                    onTap = { provider ->
                        footprint(provider)?.let { preferredSpan ->
                            val existing = model.placement(widgetSlot)
                            val constraints = widgets.sizing(provider, pickerSizing)
                            val span = existing?.let { placement ->
                                WidgetSpan(placement.spanX, placement.spanY).takeIf {
                                    constraints != null && it.width in constraints.minimum.width..constraints.maximum.width &&
                                        it.height in constraints.minimum.height..constraints.maximum.height
                                }
                            } ?: preferredSpan
                            val special = existing?.takeIf { it.row + it.spanY > GRID_ROWS }
                            if (special != null) {
                                widgetSession = WidgetPickerSession(provider, widgetSlot,
                                    WidgetSpan(special.spanX, special.spanY), Offset.Zero,
                                    dragging = false, candidate = special)
                                widgetPlacementMessage = null
                                scope.launch { pager.scrollToPage(special.page.coerceAtLeast(0).coerceAtMost(homePages - 1)) }
                                return@let
                            }
                            val requestedIndex = existing?.let { homeCellIndex(it.page, it.row * GRID_COLUMNS + it.column) }
                                ?: widgetTargetIndex.takeUnless { it == Int.MIN_VALUE } ?: 0
                            val requestedPage = widgetRequestedPage(requestedIndex)
                            val availablePages = widgetPages()
                            val autoPages = (listOf(requestedPage) + availablePages.filter { it != requestedPage })
                            // A new widget takes the chosen cell if it fits there, otherwise the first place it does.
                            val autoCells = autoPages.asSequence().flatMap { page ->
                                (0 until HOME_CELLS).asSequence().map { homeCellIndex(page, it) }
                            }
                            val freeIndex = (if (existing != null) sequenceOf(requestedIndex)
                                else if (widgetExactTarget) sequenceOf(requestedIndex) + autoCells else autoCells)
                                .firstOrNull { widgetCandidate(state.layout, widgetSlot, it, span.width, span.height) != null }
                            // With room, the widget goes straight onto Home, ready to resize; dragging
                            // it from the list picks the place instead.
                            if (existing == null) freeIndex?.let { widgetCandidate(state.layout, widgetSlot, it, span.width, span.height) }?.takeIf { it.page < homePages }?.let { draft ->
                                widgets.add(draft, provider, pickerSizing)
                                resizeAfterAdd = widgetSlot; sheet = ""; widgetPackage = null; widgetPlacementMessage = null
                                scope.launch { pager.scrollToPage(positionOfPage(draft.page)) }
                                return@let
                            }
                            val targetIndex = freeIndex ?: requestedIndex
                            widgetSession = WidgetPickerSession(provider, widgetSlot, span, Offset.Zero,
                                dragging = false, targetIndex = targetIndex)
                            widgetPlacementMessage = if (freeIndex == null)
                                launcherActivity.getString(R.string.widget_no_room_size) else null
                            scope.launch { pager.scrollToPage(positionOfPage(homeCellPage(targetIndex))) }
                        }
                    },
                    onBuiltin = builtin@{ builtinId ->
                        val existing = model.placement(widgetSlot)
                        val special = existing?.takeIf { it.row + it.spanY > GRID_ROWS }
                        val span = existing?.let { WidgetSpan(it.spanX, it.spanY) } ?: WidgetSpan(2, 2)
                        if (special != null) {
                            widgetSession = WidgetPickerSession(null, widgetSlot, span, Offset.Zero,
                                dragging = false, candidate = special, builtinId = builtinId)
                            widgetPlacementMessage = null
                            scope.launch { pager.scrollToPage(special.page.coerceAtLeast(0).coerceAtMost(homePages - 1)) }
                            return@builtin
                        }
                        val requested = existing?.let {
                            homeCellIndex(it.page, it.row * GRID_COLUMNS + it.column)
                        } ?: widgetTargetIndex.takeUnless { it == Int.MIN_VALUE } ?: 0
                        val requestedPage = widgetRequestedPage(requested)
                        val availablePages = widgetPages()
                        val autoCells = (listOf(requestedPage) + availablePages.filter { it != requestedPage }).asSequence()
                            .flatMap { page -> (0 until HOME_CELLS).asSequence().map { homeCellIndex(page, it) } }
                        val candidates = if (model.placement(widgetSlot) != null) sequenceOf(requested)
                            else if (widgetExactTarget) sequenceOf(requested) + autoCells else autoCells
                        val free = candidates.firstOrNull {
                            widgetCandidate(state.layout, widgetSlot, it, span.width, span.height) != null
                        }
                        if (existing == null) free?.let { widgetCandidate(state.layout, widgetSlot, it, span.width, span.height) }?.takeIf { it.page < homePages }?.let { draft ->
                            widgets.setBuiltin(draft.copy(id = builtinId))
                            resizeAfterAdd = widgetSlot; sheet = ""; widgetPackage = null; widgetPlacementMessage = null
                            scope.launch { pager.scrollToPage(positionOfPage(draft.page)) }
                            return@builtin
                        }
                        widgetSession = WidgetPickerSession(null, widgetSlot, span, Offset.Zero,
                            dragging = false, targetIndex = free ?: requested, builtinId = builtinId)
                        widgetPlacementMessage = if (free == null)
                            launcherActivity.getString(R.string.widget_no_room_card) else null
                        scope.launch { pager.scrollToPage(positionOfPage(homeCellPage(free ?: requested))) }
                    },
                    onDragStart = { provider, point ->
                        footprint(provider)?.let { span ->
                            widgetSession = WidgetPickerSession(provider, widgetSlot, span, point, dragging = true)
                            widgetPlacementMessage = null
                            scope.launch { pager.scrollToPage(lastHomePage.coerceIn(0, homePages - 1)) }
                        }
                    },
                    onDrag = { point -> widgetSession = widgetSession?.copy(pointer = point) },
                    onDrop = {
                        val session = widgetSession
                        if (session != null && widgetDraft != null) {
                            session.provider?.let { widgets.add(widgetDraft, it, pickerSizing) }
                                ?: session.builtinId?.let { widgets.setBuiltin(widgetDraft.copy(id = it)) }
                            if (model.placement(session.slot) == null) resizeAfterAdd = session.slot
                            widgetSession = null; sheet = ""; widgetPackage = null
                        } else {
                            leaveTemporaryWidgetPage(); widgetSession = null
                            widgetPlacementMessage = launcherActivity.getString(R.string.widget_no_room_there)
                        }
                    },
                    onCancelDrag = {
                        if (widgetSession != null) {
                            leaveTemporaryWidgetPage(); widgetSession = null
                        }
                    })
                widgetSession?.let { session ->
                    val placementDensity = LocalDensity.current
                    val sessionEntry = session.provider?.let { selected -> catalog?.firstOrNull {
                        it.provider.provider == selected.provider && it.provider.profile == selected.profile } }
                    // Legacy overflow replacements are locked to their existing view
                    // bounds and may begin below the canonical six-row grid. They have
                    // no Home-cell address; specialAnchor below is their visual anchor.
                    val candidateIndex = widgetDraft?.takeIf { session.candidate == null }
                        ?.let { homeCellIndex(it.page, it.row * GRID_COLUMNS + it.column) }
                    val visualIndex = candidateIndex ?: widgetRawTarget?.index ?: session.targetIndex
                    val specialAnchor = session.candidate?.let { drag.regions[DropTarget.Widget(session.slot)]?.bounds }
                    val anchor = specialAnchor ?: visualIndex?.let { drag.regions[DropTarget.Home(it)]?.bounds }
                    var placementOrigin by remember { mutableStateOf(Offset.Zero) }
                    Box(Modifier.fillMaxSize().testTag("widget-placement-mode").onGloballyPositioned { placementOrigin = it.positionInRoot() }
                        .then(if (!session.dragging && session.candidate == null) Modifier.pointerInput(session.slot, session.span) {
                            detectTapGestures { local ->
                                val point = local + drag.rootOrigin
                                val cell = drag.regions.values.firstOrNull {
                                    it.target is DropTarget.Home && it.page in eligibleDragPages && it.bounds.contains(point)
                                }?.target as? DropTarget.Home
                                cell?.let { widgetSession = session.copy(pointer = point, targetIndex = it.index) }
                            }
                        } else Modifier)) {
                        Row(Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 8.dp)
                            .background(Glass.copy(alpha = .97f), RoundedCornerShape(22.dp))
                            .testTag("widget-placement-toolbar"), verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = widgetPickerBack) { Text(stringResource(R.string.back_to_widgets)) }
                            if (session.candidate != null) Text(stringResource(R.string.replace_here), color = Ink,
                                modifier = Modifier.testTag("widget-replacement-locked"))
                            val targetPage = homeCellPage(session.targetIndex ?: 0)
                            if (!session.dragging && session.candidate == null) IconButton(
                                enabled = neighbourPage(targetPage, -1) != targetPage, onClick = {
                                val local = homeCellLocal(session.targetIndex ?: 0)
                                val page = neighbourPage(targetPage, -1)
                                widgetSession = session.copy(targetIndex = homeCellIndex(page, local))
                                scope.launch { pager.animateScrollToPage(positionOfPage(page)) }
                            }) { Icon(Icons.Rounded.ChevronLeft, stringResource(R.string.previous_home_page)) }
                            Text("${session.span.width} × ${session.span.height}", color = Ink)
                            if (!session.dragging && session.candidate == null) IconButton(enabled = targetPage < homePages, onClick = {
                                val local = homeCellLocal(session.targetIndex ?: 0)
                                val page = neighbourPage(targetPage, 1)
                                widgetSession = session.copy(targetIndex = homeCellIndex(page, local))
                                scope.launch { pager.animateScrollToPage(positionOfPage(page)) }
                            }) { Icon(Icons.Rounded.ChevronRight, stringResource(R.string.next_home_page)) }
                            if (!session.dragging) TextButton(enabled = widgetDraft != null, onClick = {
                                widgetDraft?.let { draft ->
                                    val contentSize = specialAnchor?.let { bounds -> with(placementDensity) {
                                        WidgetContentSize(bounds.width.toDp().value, bounds.height.toDp().value)
                                    } }
                                    session.provider?.let { widgets.add(draft, it, pickerSizing, contentSize) }
                                        ?: session.builtinId?.let { widgets.setBuiltin(draft.copy(id = it)) }
                                    if (model.placement(session.slot) == null) resizeAfterAdd = session.slot
                                    widgetSession = null; sheet = ""; widgetPackage = null
                                }
                            }, modifier = Modifier.testTag("widget-placement-apply")) { Text(stringResource(R.string.place)) }
                            TextButton(onClick = { leaveTemporaryWidgetPage(); widgetSession = null; sheet = ""; widgetPackage = null },
                                modifier = Modifier.testTag("widget-placement-cancel")) { Text(stringResource(R.string.cancel)) }
                        }
                        if (anchor != null) {
                            val density = LocalDensity.current
                            val cellWidthPx = with(density) { (geometry.gridWidth / state.homeColumns).dp.toPx() }
                            fun pickerRowTop(row: Int): Float = if (row <= 2) row * with(density) { topPitch.dp.toPx() }
                                else with(density) { (geometry.widgetHeight + 18f + (row - 2) * geometry.rowHeight).dp.toPx() }
                            val candidateRow = homeCellLocal(visualIndex ?: 0) / GRID_COLUMNS
                            val previewWidth = specialAnchor?.let { with(density) { it.width.toDp() } }
                                ?: with(density) { (cellWidthPx * session.span.width - 10.dp.toPx()).toDp() }
                            val previewHeight = specialAnchor?.let { with(density) { it.height.toDp() } }
                                ?: with(density) { (pickerRowTop(candidateRow + session.span.height) -
                                    pickerRowTop(candidateRow) - 18.dp.toPx()).coerceAtLeast(48.dp.toPx()).toDp() }
                            val previewX = if (specialAnchor != null) anchor.left
                                else anchor.left + with(density) { 5.dp.toPx() }
                            Surface(Modifier.offset { IntOffset((previewX - placementOrigin.x).roundToInt(), (anchor.top - placementOrigin.y).roundToInt()) }
                                .size(previewWidth, previewHeight).testTag("widget-placement-preview")
                                .semantics { stateDescription = launcherActivity.getString(if (widgetDraft != null) R.string.ready_to_place else R.string.no_room_here) },
                                color = if (widgetDraft != null) Glass.copy(alpha = .82f) else Color(0xFFE7B6B6).copy(alpha = .9f),
                                shape = RoundedCornerShape(24.dp), border = androidx.compose.foundation.BorderStroke(3.dp,
                                    if (widgetDraft != null) Color.White else Color(0xFFFF6B6B))) {
                                Box(Modifier.fillMaxSize()) {
                                    if (sessionEntry != null) WidgetProviderPreview(sessionEntry, session.span,
                                        Modifier.fillMaxSize().padding(5.dp).clip(RoundedCornerShape(18.dp)))
                                    else Column(Modifier.align(Alignment.Center).padding(12.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(session.provider?.loadLabel(launcherActivity.packageManager)?.toString()
                                            ?: stringResource(when (session.builtinId) {
                                                CLOCK_WIDGET -> R.string.widget_clock
                                                DATE_WIDGET -> R.string.widget_date
                                                else -> R.string.widget_panel
                                            }), color = Ink,
                                            textAlign = TextAlign.Center)
                                        Text("${session.span.width} × ${session.span.height}", color = Ink)
                                    }
                                    if (widgetDraft == null) Box(Modifier.matchParentSize()
                                        .background(Color(0xFFB83B3B).copy(alpha = .34f)), contentAlignment = Alignment.Center) {
                                        Text(stringResource(R.string.no_room_here), color = Color.White, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        } else if (session.dragging) {
                            Surface(Modifier.offset { IntOffset((session.pointer.x - placementOrigin.x - 90.dp.toPx()).roundToInt(),
                                (session.pointer.y - placementOrigin.y - 60.dp.toPx()).roundToInt()) }.size(180.dp, 120.dp)
                                .testTag("widget-placement-preview").semantics { stateDescription = launcherActivity.getString(R.string.no_room_here) },
                                color = Color(0xFFE7B6B6).copy(alpha = .9f), shape = RoundedCornerShape(24.dp)) {
                                Box(contentAlignment = Alignment.Center) {
                                    if (sessionEntry != null) WidgetProviderPreview(sessionEntry, session.span,
                                        Modifier.fillMaxSize().padding(5.dp).clip(RoundedCornerShape(18.dp)))
                                    Box(Modifier.matchParentSize().background(Color(0xFFB83B3B).copy(alpha = .34f)),
                                        contentAlignment = Alignment.Center) { Text(stringResource(R.string.no_room_here), color = Color.White) }
                                }
                            }
                        }
                    }
                }
                widgetPlacementMessage?.let { message ->
                    Surface(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(20.dp),
                        color = Glass, shape = RoundedCornerShape(18.dp)) { Text(message, Modifier.padding(16.dp), color = Ink) }
                }
            }
        }
        if (drag.active) {
            if (drag.moved) {
                if (pager.currentPage > 0) Box(Modifier.align(Alignment.CenterStart).width(6.dp).height(112.dp)
                    .background(Color.White.copy(alpha = if (edge < 0) .9f else .3f), RoundedCornerShape(6.dp)).testTag("drag-edge-left"))
                if (pager.currentPage < homePages) Box(Modifier.align(Alignment.CenterEnd).width(6.dp).height(112.dp)
                    .background(Color.White.copy(alpha = if (edge > 0) .9f else .3f), RoundedCornerShape(6.dp)).testTag("drag-edge-right"))
            }
            if (blockedDock) Surface(
                Modifier.align(Alignment.TopCenter).statusBarsPadding()
                    .padding(top = 10.dp, start = 20.dp, end = 100.dp),
                color = Glass.copy(alpha = .96f), shape = RoundedCornerShape(18.dp)
            ) {
                Text(stringResource(R.string.dock_full),
                    Modifier.padding(horizontal = 16.dp, vertical = 12.dp), color = Ink, fontSize = 13.sp)
            }
            if (drag.moved && drag.source?.target !is DropTarget.Library &&
                drag.source?.appId?.let(::isFolderId) != true) Surface(
                // Keep removal in the right-side control area that is vacated during a drag.
                // A centered target overlaps the expanded workspace's right-hand first cell.
                Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(end = 12.dp, bottom = 12.dp)
                    .width((if (expandedWorkspace) state.expanded else state.compact).dockWidth.dp).height(64.dp)
                    .dropRegion(drag, DropTarget.Remove).testTag("remove-drop-target"),
                color = if (target == DropTarget.Remove) Color(0xFFB33B3B) else Glass.copy(alpha = .96f), shape = RoundedCornerShape(24.dp)) {
                Column(Modifier.fillMaxSize().padding(vertical = 6.dp), verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Rounded.DeleteOutline, null)
                    Text(stringResource(R.string.remove), fontSize = 11.sp, maxLines = 1)
                }
            }
        }
        resizeSlot?.let { slot ->
            val placement = model.placement(slot)
            val bounds = drag.regions[DropTarget.Widget(slot)]?.bounds
            if (placement != null && bounds != null) WidgetResizeOverlay(placement, bounds, state.homeColumns, state.homeRows, resizePitchX,
                rowLine = { row -> if (row <= 2) row * resizeTopPitch else 2 * resizeTopPitch + (row - 2) * resizeAppPitch },
                canApply = { setWidgetFootprint(state.layout, slot, it) != state.layout },
                onApply = { model.setWidgetFootprint(slot, it) },
                onOptions = { resizeSlot = null; widgetSlot = slot; sheet = "widgetActions" },
                onDone = { resizeSlot = null })
        }
        if (sheet == "widgetActions") {
            val placement = model.placement(widgetSlot)
            if (placement == null) LaunchedEffect(Unit) { sheet = "" }
            else {
                fun freeCell(page: Int) = (0 until HOME_CELLS).firstOrNull { local ->
                    widgetCandidate(state.layout, placement.slot, page * HOME_CELLS + local, placement.spanX, placement.spanY) != null
                }
                WidgetActions(placement, widgetLabel(placement.id, widgets), drag.regions[DropTarget.Widget(placement.slot)]?.bounds,
                    rows = state.homeRows, columns = state.homeColumns,
                    canConfigure = widgets.canReconfigure(placement.id),
                    onConfigure = { widgets.reconfigure(placement.id); sheet = "" },
                    isValid = { x, y -> setWidgetFootprint(state.layout, widgetSlot, WidgetFootprint(placement.column, placement.row, x, y)) != state.layout },
                    onResize = { x, y -> model.setWidgetFootprint(widgetSlot, WidgetFootprint(placement.column, placement.row, x, y)) },
                    onStartResize = { resizeSlot = widgetSlot; sheet = "" },
                    canMoveToPage = { freeCell(it) != null },
                    onMoveToPage = { page ->
                        freeCell(page)?.let { model.moveWidgetTo(placement.slot, page * HOME_CELLS + it) }
                        sheet = ""
                    }, homePages = homePages,
                    onReplace = {
                        widgetPackage = null
                        widgetProfileSerial = widgets.manager.getAppWidgetInfo(placement.id)?.profile?.let {
                            launcherActivity.getSystemService(UserManager::class.java).getSerialNumberForUser(it)
                        }?.takeIf { it >= 0 }
                        widgetExactTarget = false; sheet = "widgets"
                    },
                    onRemove = { widgets.remove(widgetSlot); sheet = "" },
                    onClose = { sheet = "" })
            }
        }
        val menuAnchor = appMenuAnchor
        val closeAppMenu = { selectedId = null; appMenuAnchor = null; appMenuDock = null }
        if (menuAnchor != null) appsById[selectedId]?.let { app ->
            val details by produceState<AppMenuDetails?>(null, app.id) {
                value = withContext(Dispatchers.IO) { appMenuDetails(launcherActivity, app) }
            }
            val dockIndex = appMenuDock
            val pinned = state.layout.indexOfShortcut(app.id) != null
            val actions = buildList {
                when {
                    // A recent app shown in an empty dock position can be kept there.
                    dockIndex != null && state.dock.getOrNull(dockIndex) == null ->
                        add(AppMenuAction(AppMenuIcons.pin, stringResource(R.string.app_menu_pin), "app-menu-pin") {
                            model.setDock(dockIndex, app.id); closeAppMenu() })
                    dockIndex != null -> {
                        add(AppMenuAction(AppMenuIcons.replace, stringResource(R.string.app_menu_replace), "app-menu-replace") {
                            closeAppMenu(); dockSlot = dockIndex; sheet = "dock" })
                        add(AppMenuAction(AppMenuIcons.remove, stringResource(R.string.app_menu_remove), "app-menu-remove") {
                            model.setDock(dockIndex, null); closeAppMenu() })
                    }
                    pinned -> add(AppMenuAction(AppMenuIcons.remove, stringResource(R.string.app_menu_remove), "app-menu-remove") {
                        model.setPinned(app.id, false); closeAppMenu() })
                    else -> add(AppMenuAction(AppMenuIcons.add, stringResource(R.string.app_menu_add), "app-menu-add") {
                        model.setPinned(app.id, true); closeAppMenu() })
                }
                if (details?.canUninstall == true) add(AppMenuAction(AppMenuIcons.uninstall, stringResource(R.string.app_menu_uninstall), "app-menu-uninstall") {
                    closeAppMenu(); if (!requestUninstall(launcherActivity, app)) onAppInfo(app) })
                add(AppMenuAction(AppMenuIcons.icon, stringResource(R.string.app_menu_icon), "app-menu-icon") {
                    closeAppMenu(); iconChoiceFor = app.id })
                add(AppMenuAction(AppMenuIcons.info, stringResource(R.string.app_menu_info), "app-menu-info") {
                    closeAppMenu(); onAppInfo(app) })
                if (dockIndex == null) add(AppMenuAction(AppMenuIcons.more, stringResource(R.string.app_menu_more), "app-menu-more") {
                    appMenuAnchor = null })
            }
            AppShortcutMenu(app, menuAnchor, details, actions,
                onShortcut = { shortcut ->
                    closeAppMenu()
                    if (!startAppShortcut(launcherActivity, shortcut, null))
                        android.widget.Toast.makeText(launcherActivity, launcherActivity.getString(R.string.app_unavailable, shortcut.label),
                            android.widget.Toast.LENGTH_SHORT).show()
                },
                onDismiss = closeAppMenu)
        }
        iconChoiceFor?.let { id -> appsById[id] }?.let { app ->
            IconChoiceDialog(app, state.iconOverrides[app.id], onChoose = { model.setIconOverride(app, it); iconChoiceFor = null },
                onDismiss = { iconChoiceFor = null })
        }
        if (menuAnchor == null) appsById[selectedId]?.let { app ->
            val pinned = state.layout.indexOfShortcut(app.id) != null
            val packageName = app.packageName
            val hasWidgets = packageName.isNotEmpty() && runCatching {
                widgets.providersForPackage(packageName, app.user)
            }.getOrDefault(emptyList()).isNotEmpty()
            ModalBottomSheet(onDismissRequest = { appMoveMenu = false; selectedId = null },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                properties = ModalBottomSheetProperties(shouldDismissOnBackPress = false)) {
                LauncherAppActionSheet(app, pinned, homePages, appMoveMenu, { appMoveMenu = it },
                    onAddOrRemove = { model.setPinned(app.id, !pinned); selectedId = null },
                    onMoveFirst = { model.move(app.id, -maxOf(HOME_CELLS, state.homeSlots.size)); selectedId = null },
                    onMoveEarlier = { model.move(app.id, -1); selectedId = null },
                    onMoveLater = { model.move(app.id, 1); selectedId = null },
                    onMovePage = { page -> model.applyDrop(app.id, DropTarget.Home(homeCellIndex(page, 0))); selectedId = null },
                    onInfo = { onAppInfo(app); selectedId = null },
                    onWidgets = if (hasWidgets) {{
                        val page = lastHomePage.coerceIn(0, homePages - 1)
                        widgetTargetIndex = homeCellIndex(page, 0); widgetExactTarget = false
                        widgetSlot = model.nextWidgetSlot(); widgetPackage = packageName
                        widgetProfileSerial = app.userSerial; selectedId = null; sheet = "widgets"
                    }} else null,
                    onCreateFolder = { createFolderFirstId = app.id; selectedId = null },
                    onClose = { appMoveMenu = false; selectedId = null })
            }
        }
        emptyCellIndex?.let { index ->
            EmptySpaceMenu(emptyMenuAnchor, onAddApps = { emptyCellIndex = null; addAppsAt = index }, onWidgets = {
                    widgetTargetIndex = index; widgetExactTarget = true; widgetSlot = model.nextWidgetSlot(); widgetPackage = null; widgetProfileSerial = null
                    emptyCellIndex = null; sheet = "widgets"
                }, onWallpaper = { emptyCellIndex = null; sheet = "settings:wallpaper" },
                onCustomize = { emptyCellIndex = null; sheet = "settings" }, onClose = { emptyCellIndex = null })
        }
        addAppsAt?.let { from ->
            HomeAppsDialog(state.layout, state.apps, from, onDismiss = { addAppsAt = null }, onAdd = { ids ->
                addAppsAt = null
                model.addAppsToHome(ids, from)
            })
        }
        createFolderFirstId?.let { firstId ->
            val first = appsById[firstId]
            AlertDialog(onDismissRequest = { createFolderFirstId = null }, title = { Text(first?.let { stringResource(R.string.create_folder_with, it.label) } ?: stringResource(R.string.create_folder)) },
                text = { LazyColumn(Modifier.heightIn(max = 420.dp).testTag("folder-app-picker")) {
                    items(state.apps.filter { it.id != firstId && it.available }, key = { it.id }) { second ->
                        TextButton(onClick = {
                            val preferredPage = state.layout.indexOfShortcut(firstId)?.let(::homeCellPage)
                                ?.takeIf { it >= 0 || it == LEFT_HOME_PAGE || expandedWorkspace } ?: lastHomePage.coerceIn(0, homePages - 1)
                            val blocked = state.layout.unavailableCells()
                            val targetIndex = (0 until HOME_CELLS).map { homeCellIndex(preferredPage, it) }
                                .firstOrNull { it !in blocked && state.layout.slotAt(it) in listOf(null, firstId, second.id) }
                            if (targetIndex != null) model.createFolder(firstId, second.id, targetIndex)
                            createFolderFirstId = null
                        }, modifier = Modifier.fillMaxWidth().testTag("folder-app-${second.id}")) {
                            Text(second.label, Modifier.fillMaxWidth())
                        }
                    }
                } }, confirmButton = { TextButton(onClick = { createFolderFirstId = null }) { Text(stringResource(R.string.cancel)) } })
        }
        if (spotlight) SpotlightPanel(state.apps, onDismiss = { spotlight = false; keyboard?.hide() },
            onLaunch = { app, bounds -> spotlight = false; onLaunchFrom(app, bounds) },
            onWebSearch = { query -> spotlight = false; onWebSearch(query) },
            news = when (state.leftPage) { LeftPage.GOOGLE_NEWS -> NewsFeeds.googleNews; LeftPage.RSS -> NewsFeeds.custom; else -> null },
            newsFromGoogle = state.leftPage == LeftPage.GOOGLE_NEWS)
        openFolderId?.let { id ->
            state.folders.firstOrNull { it.id == id }?.let { folder ->
                val blocked = state.layout.unavailableCells()
                val destinationPages = (if (leftHome) listOf(LEFT_HOME_PAGE) else emptyList()) +
                    (if (expandedWorkspace) listOf(-1) else emptyList()) + (0 until homePages)
                val homeDestinations = destinationPages.mapNotNull { destinationPage ->
                    (0 until HOME_CELLS).map { homeCellIndex(destinationPage, it) }.firstOrNull {
                        if (folder.large) largeFolderFits(state.layout, id, it) else it !in blocked && state.layout.slotAt(it) == null
                    }
                }
                val folderPage = state.layout.indexOfShortcut(id)?.let(::homeCellPage)
                FolderPanel(folder, appsById, drag, pager.currentPage,
                    folderDestinations = homeDestinations.filter { homeCellPage(it) != folderPage },
                    onDismiss = { openFolderId = null }, onRename = { model.renameFolder(id, it) },
                    onLaunch = onLaunchFrom, transparency = state.folderTransparency,
                    allApps = state.apps, folders = state.folders, onSetApps = { model.setFolderApps(id, it) },
                    origin = drag.regions[DropTarget.Folder(id)]?.bounds?.center,
                    onMoveFolder = { destination ->
                        if (model.applyDrop(id, DropTarget.Home(destination))) {
                            openFolderId = null
                            scope.launch { pager.animateScrollToPage(positionOfPage(homeCellPage(destination)).coerceAtMost(homePages - 1)) }
                        }
                    },
                    onDisband = { if (model.disbandFolder(id)) openFolderId = null },
                    onToggleLarge = if (state.layout.indexOfShortcut(id) == null) null else ({
                        if (!model.setFolderLarge(id, !folder.large) && !folder.large)
                            android.widget.Toast.makeText(launcherActivity, R.string.folder_no_room_large, android.widget.Toast.LENGTH_SHORT).show()
                    }))
            } ?: LaunchedEffect(id) { openFolderId = null }
        }
        // Above an open folder, so an app dragged within it stays in sight.
        if (drag.active) DragGhosts(drag, appsById, state.layout, widgets)
        launcherActivity.backups.preview?.let { preview ->
            LayoutRestorePreview(preview, onRestore = {
                launcherActivity.backups.applyImport(); sheet = ""
            }, onCancel = launcherActivity.backups::cancelImport)
        }
        if (launcherActivity.backups.pickerPending) AlertDialog(onDismissRequest = {},
            title = { Text(stringResource(R.string.backup_picker_title)) },
            text = { Text(stringResource(R.string.backup_picker_detail)) },
            confirmButton = { TextButton(onClick = { launcherActivity.backups.resumePendingPicker() },
                modifier = Modifier.testTag("backup-picker-resume")) { Text(stringResource(R.string.resume)) } },
            dismissButton = { TextButton(onClick = launcherActivity.backups::cancelImport,
                modifier = Modifier.testTag("backup-picker-cancel")) { Text(stringResource(R.string.cancel)) } })
        if (launcherActivity.backgrounds.pickerPending && !launcherActivity.backgrounds.loading) AlertDialog(
            onDismissRequest = {}, title = { Text(stringResource(R.string.photo_picker_title)) },
            text = { Text(stringResource(R.string.photo_picker_detail)) },
            confirmButton = { TextButton(onClick = launcherActivity.backgrounds::choosePhoto,
                modifier = Modifier.testTag("background-picker-resume")) { Text(stringResource(R.string.resume)) } },
            dismissButton = { TextButton(onClick = launcherActivity.backgrounds::cancelPendingSelection,
                modifier = Modifier.testTag("background-picker-cancel")) { Text(stringResource(R.string.cancel)) } })
        (launcherActivity.backups.errorMessage ?: launcherActivity.backups.successMessage)?.let { message ->
            AlertDialog(onDismissRequest = launcherActivity.backups::clearMessage,
                title = { Text(stringResource(if (launcherActivity.backups.errorMessage != null) R.string.backup_problem else R.string.backup_title)) },
                text = { Text(message) }, confirmButton = { TextButton(onClick = launcherActivity.backups::clearMessage) { Text(stringResource(android.R.string.ok)) } })
        }
        widgets.failureMessage?.let { message ->
            AlertDialog(onDismissRequest = widgets::clearFailure, title = { Text(stringResource(R.string.widget_not_added)) },
                text = { Text(message, Modifier.testTag("widget-bind-error")) },
                confirmButton = { TextButton(onClick = widgets::clearFailure) { Text(stringResource(android.R.string.ok)) } })
        }
        if (widgets.pendingPlacement != null && widgets.setupStatus != null) {
            val continueSetup = stringResource(R.string.widget_setup_continue)
            val cancelSetup = stringResource(R.string.widget_setup_cancel)
            AlertDialog(onDismissRequest = {}, title = { Text(stringResource(R.string.widget_setup_title)) },
                text = { Text(stringResource(R.string.widget_setup_detail)) },
                confirmButton = { Button(onClick = widgets::finishPendingSetup,
                    modifier = Modifier.semantics { contentDescription = continueSetup }) { Text(stringResource(R.string.widget_setup_finish)) } },
                dismissButton = { TextButton(onClick = { leaveTemporaryWidgetPage(); widgets.cancelPendingSetup() },
                    modifier = Modifier.semantics { contentDescription = cancelSetup }) { Text(stringResource(R.string.cancel)) } })
        }
        widgets.reconfigureWidgetId?.let {
            AlertDialog(onDismissRequest = {}, title = { Text(stringResource(R.string.widget_settings)) },
                text = { Text(stringResource(R.string.widget_settings_interrupted)) },
                confirmButton = { Button(onClick = widgets::finishPendingReconfigure,
                    modifier = Modifier.testTag("widget-reconfigure-resume")) { Text(stringResource(R.string.resume)) } },
                dismissButton = { TextButton(onClick = widgets::cancelPendingReconfigure,
                    modifier = Modifier.testTag("widget-reconfigure-cancel")) { Text(stringResource(R.string.cancel)) } })
        }
        }
    }
}

@Composable
private fun ExpandedWorkspace(
    nativePager: androidx.compose.foundation.pager.PagerState,
    motion: WorkspacePageMotion,
    firstHome: Int,
    visibleHomePages: Int,
    panelWidth: Dp,
    contentHeight: Dp,
    bottomSpace: Dp,
    geometry: HomeGeometry,
    state: LauncherState,
    previewSlots: List<String?>,
    previewLeadingSlots: List<String?>,
    previewWidgetPlacements: List<WidgetPlacement>,
    appsById: Map<String, AppEntry>,
    widgets: WidgetController,
    drag: HomeDragState,
    target: DropTarget?,
    insertionTarget: DropTarget?,
    libraryQuery: String,
    onLibraryQuery: (String) -> Unit,
    onLaunch: (AppEntry) -> Unit,
    onLaunchFrom: (AppEntry, android.graphics.Rect?) -> Unit,
    onPinned: (String, Boolean) -> Unit,
    onTurnOnWork: (Long) -> Unit,
    onActions: (AppEntry) -> Unit,
    onWidget: (Int) -> Unit,
    onFolder: (String) -> Unit,
    onEmptyWidget: (Int) -> Unit,
    onRefresh: () -> Unit,
    previewLeftSlots: List<String?>,
) {
    val density = LocalDensity.current
    val viewportWidth = motion.pageWidth
    val stride = motion.homeStride
    val initialHomeOrigin = with(density) { panelWidth.toPx() }
    val homePaneWidth = with(density) { (geometry.gridWidth + 16f).dp.toPx() }
    val stateHolder = androidx.compose.runtime.saveable.rememberSaveableStateHolder()
    val visibleHomes by remember(nativePager, motion, firstHome, visibleHomePages, initialHomeOrigin, homePaneWidth) {
        derivedStateOf(structuralEqualityPolicy()) {
            val physicalPosition = nativePager.currentPage + nativePager.currentPageOffsetFraction
            val scroll = motion.offset(physicalPosition)
            val intersectingHomes = (0 until visibleHomePages).filter { page ->
                val start = initialHomeOrigin + page * stride
                start + homePaneWidth > scroll && start < scroll + viewportWidth
            }
            val nearestLogicalPage = nativePager.currentPage - firstHome
            // While the left page is current, keep the initial Home pair cached, so returning
            // does not inflate provider RemoteViews for Home 2 inside the gesture frame.
            val retentionAnchor = nearestLogicalPage.coerceAtLeast(0)
            (intersectingHomes + (retentionAnchor - 1..retentionAnchor + 1))
                .filter { it in 0 until visibleHomePages }.distinct().sorted()
        }
    }
    val place: Modifier.(Float) -> Modifier = { x ->
        offset {
            val physicalPosition = nativePager.currentPage + nativePager.currentPageOffsetFraction
            IntOffset((x - motion.offset(physicalPosition)).roundToInt(), 0)
        }
    }
    // A pane leaving on the left fades out over the last half of its way, so it never cuts off
    // while part of it still shows, and one parked just past the edge stays invisible.
    val fadeFloor = initialHomeOrigin - 2f * stride
    val placeFading: Modifier.(Float) -> Modifier = { x ->
        place(x).graphicsLayer {
            val physicalPosition = nativePager.currentPage + nativePager.currentPageOffsetFraction
            alpha = ((x - motion.offset(physicalPosition) - fadeFloor) / (stride * .5f)).coerceIn(0f, 1f)
        }
    }
    val showLeftPage by remember(nativePager, firstHome) {
        derivedStateOf(structuralEqualityPolicy()) {
            firstHome > 0 && nativePager.currentPage + nativePager.currentPageOffsetFraction <= firstHome + .25f
        }
    }
    val leadingX = initialHomeOrigin - stride
    val showLeading by remember(nativePager, motion, firstHome, panelWidth, leadingX, homePaneWidth) {
        derivedStateOf(structuralEqualityPolicy()) {
            val physicalPosition = nativePager.currentPage + nativePager.currentPageOffsetFraction
            val scroll = motion.offset(physicalPosition)
            panelWidth.value > 0f && physicalPosition - firstHome < 1f &&
                leadingX - scroll + homePaneWidth > 0f
        }
    }
    val libraryPhysicalPage = firstHome + visibleHomePages
    val showLibrary by remember(nativePager, libraryPhysicalPage, state.appsOnHome) {
        derivedStateOf(structuralEqualityPolicy()) {
            !state.appsOnHome && nativePager.currentPage + nativePager.currentPageOffsetFraction >= libraryPhysicalPage - 1.25f
        }
    }

    Box(Modifier.fillMaxSize().clipToBounds().testTag("expanded-workspace")) {
        if (showLeftPage) {
            key("left-page-pane") {
                // One pane wide, so the leading Home page stays in view beside it.
                if (state.leftPage == LeftPage.HOME) Box(Modifier.placeFading(initialHomeOrigin - 2f * stride)
                    .width((geometry.gridWidth + 16f).dp).fillMaxHeight().testTag("expanded-left-home")) {
                    HomePagePane(
                        LEFT_HOME_PAGE, state, previewSlots, previewLeadingSlots, previewWidgetPlacements, appsById, geometry, contentHeight, bottomSpace,
                        widgets, drag, target, insertionTarget, showLargeWidget = true,
                        onLaunch = onLaunchFrom, onActions = onActions, onWidget = onWidget,
                        onFolder = onFolder, onEmptyWidget = onEmptyWidget, onRefresh = onRefresh,
                        previewLeftSlots = previewLeftSlots,
                    )
                }
                else Box(Modifier.placeFading(-stride).width(with(density) { stride.toDp() }).fillMaxHeight()) {
                    NewsPage(Modifier.fillMaxSize().padding(start = 16.dp, top = 16.dp, bottom = bottomSpace),
                        active = nativePager.currentPage < firstHome, mode = state.leftPage)
                }
            }
        }

        if (showLeading) {
            key("expanded-leading-home") {
                Box(Modifier.placeFading(leadingX).width((geometry.gridWidth + 16f).dp).fillMaxHeight()
                    .testTag("expanded-leading-home")) {
                    HomePagePane(
                        -1, state, previewSlots, previewLeadingSlots, previewWidgetPlacements, appsById, geometry, contentHeight, bottomSpace,
                        widgets, drag, target, insertionTarget, showLargeWidget = true,
                        onLaunch = onLaunchFrom, onActions = onActions, onWidget = onWidget,
                        onFolder = onFolder, onEmptyWidget = onEmptyWidget, onRefresh = onRefresh,
                        modifier = Modifier, previewLeftSlots = previewLeftSlots,
                    )
                }
            }
        }

        visibleHomes.forEach { page ->
            key("expanded-home-$page") {
                stateHolder.SaveableStateProvider("expanded-home-$page") {
                    Box(Modifier.placeFading(initialHomeOrigin + page * stride)
                        .width((geometry.gridWidth + 16f).dp).fillMaxHeight()) {
                        HomePagePane(
                            page, state, previewSlots, previewLeadingSlots, previewWidgetPlacements, appsById, geometry, contentHeight, bottomSpace,
                            widgets, drag, target, insertionTarget, showLargeWidget = page > 0,
                            onLaunch = onLaunchFrom, onActions = onActions, onWidget = onWidget,
                            onFolder = onFolder,
                            onEmptyWidget = onEmptyWidget,
                            onRefresh = onRefresh,
                            previewLeftSlots = previewLeftSlots,
                        )
                    }
                }
            }
        }

        if (showLibrary) {
            key("library-pane") {
                val halfPane = state.libraryFolders
                Box(Modifier.place(if (halfPane) initialHomeOrigin + visibleHomePages * stride else (visibleHomePages - 1) * stride + viewportWidth)
                    .then(if (halfPane) Modifier.width((geometry.gridWidth + 16f).dp).fillMaxHeight() else Modifier.fillMaxSize())) {
                    AppLibrary(state, libraryQuery, onLibraryQuery, onLaunch, onPinned,
                        onActions = onActions,
                        modifier = Modifier.fillMaxSize().padding(start = 16.dp, top = 16.dp, bottom = bottomSpace)
                            .testTag("library-page"),
                        drag = drag, page = visibleHomePages, onLaunchFrom = onLaunchFrom, onTurnOnWork = onTurnOnWork)
                }
            }
        }
    }
}

/** The cell Home options add to when opened from wallpaper rather than a specific empty cell. */
private fun firstEmptyHomeCell(state: LauncherState, page: Int): Int {
    val pageStart = homeCellIndex(page, 0)
    return (pageStart until pageStart + HOME_CELLS).firstOrNull { index ->
        state.layout.slotAt(index) == null && state.layout.cellVisible(index) && state.widgetPlacements.none { index in it.coveredIndices() }
    } ?: pageStart
}

/** How long a dragged item rests at a screen edge before the page turns. */
private const val PAGE_TURN_HOLD_MS = 650L
/** The longer rest before the turn onto the empty page after the last, which adds a page. */
private const val NEW_PAGE_HOLD_MS = 1_200L

@Composable
private fun HomePagePane(
    page: Int,
    state: LauncherState,
    previewSlots: List<String?>,
    previewLeadingSlots: List<String?>,
    previewWidgetPlacements: List<WidgetPlacement>,
    appsById: Map<String, AppEntry>,
    geometry: HomeGeometry,
    contentHeight: Dp,
    bottomSpace: Dp,
    widgets: WidgetController,
    drag: HomeDragState,
    target: DropTarget?,
    insertionTarget: DropTarget?,
    showLargeWidget: Boolean,
    onLaunch: (AppEntry, android.graphics.Rect?) -> Unit,
    onActions: (AppEntry) -> Unit,
    onWidget: (Int) -> Unit,
    onFolder: (String) -> Unit,
    onEmptyWidget: (Int) -> Unit = {},
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    previewLeftSlots: List<String?>,
) {
    val homeScroll = rememberScrollState()
    var paneBounds by remember { mutableStateOf(androidx.compose.ui.geometry.Rect.Zero) }
    val backgroundTarget = firstEmptyHomeCell(state, page)
    val verticalEdge = with(LocalDensity.current) { 42.dp.toPx() }
    LaunchedEffect(drag.active, page, paneBounds) {
        // One step per displayed frame, sized by the time since the last one, so the speed is the same at 60 and 120 Hz.
        var lastFrame = 0L
        while (drag.active) {
            val frame = withFrameNanos { it }
            val step = if (lastFrame == 0L) 0f else ((frame - lastFrame) / 1_000_000f).coerceAtMost(50f) * EDGE_SCROLL_PX_PER_MS
            lastFrame = frame
            val pointer = drag.pointer
            val amount = when {
                !paneBounds.contains(pointer) -> 0f
                pointer.y < paneBounds.top + verticalEdge && homeScroll.canScrollBackward -> -step
                pointer.y > paneBounds.bottom - verticalEdge && homeScroll.canScrollForward -> step
                else -> 0f
            }
            if (amount != 0f) homeScroll.scrollBy(amount)
        }
    }
    val homeOptions = stringResource(R.string.home_options)
    Box(modifier.testTag("home-page-$page")
        .semantics {
            onLongClick(homeOptions) {
                if (!drag.active) onEmptyWidget(backgroundTarget)
                !drag.active
            }
        }
        .onGloballyPositioned { paneBounds = it.boundsInRoot() }
        .width((geometry.gridWidth + 16f).dp)
        .height((contentHeight - bottomSpace).coerceAtLeast(0.dp))) {
        Box(Modifier.width(16.dp).fillMaxHeight().testTag("home-options-margin-$page")
            .pointerInput(backgroundTarget, drag.active) {
                detectTapGestures(onLongPress = {
                    if (!drag.active) onEmptyWidget(backgroundTarget)
                })
            })
        Column(Modifier.offset(x = 16.dp).width(geometry.gridWidth.dp).fillMaxHeight()
            .verticalScroll(homeScroll).padding(top = geometry.contentTop.dp, bottom = 8.dp)) {
            SharedHomeGrid(page, state.homeRows, state.homeColumns, state.homeSlots, state.leadingSlots, state.leftSlots, previewSlots, previewLeadingSlots, previewLeftSlots, previewWidgetPlacements,
                appsById, geometry, state.labels, widgets, drag, target,
                folders = state.folders, onLaunch = onLaunch, onActions = onActions, onWidget = onWidget,
                onFolder = onFolder, onEmptyWidget = onEmptyWidget)
            if (state.loading) LinearProgressIndicator(Modifier.fillMaxWidth().padding(16.dp))
            if (state.error != null) Text(state.error, color = Color.White,
                modifier = Modifier.clickable(onClick = onRefresh).padding(12.dp))
        }
    }
}

@Composable
private fun CircleControl(icon: ImageVector, label: String, tag: String, visualSize: Dp, action: () -> Unit) {
    IconButton(onClick = action, modifier = Modifier.size(visualSize.coerceAtLeast(48.dp)).testTag(tag)) {
        Box(Modifier.size(visualSize).testTag("$tag-visual").background(Glass.copy(alpha = .22f), CircleShape)
            .border(1.dp, Color.White.copy(alpha = .25f), CircleShape), contentAlignment = Alignment.Center) {
            Icon(icon, label, tint = Color.White, modifier = Modifier.size(22.dp))
        }
    }
}

@Composable
private fun SharedHomeGrid(
    page: Int,
    rows: Int,
    columns: Int,
    savedSlots: List<String?>,
    savedLeadingSlots: List<String?>,
    savedLeftSlots: List<String?>,
    previewSlots: List<String?>,
    previewLeadingSlots: List<String?>,
    previewLeftSlots: List<String?>,
    widgetPlacements: List<WidgetPlacement>,
    appsById: Map<String, AppEntry>,
    geometry: HomeGeometry,
    labels: Boolean,
    widgets: WidgetController,
    drag: HomeDragState,
    target: DropTarget?,
    folders: List<FolderEntry>,
    onLaunch: (AppEntry, android.graphics.Rect?) -> Unit,
    onActions: (AppEntry) -> Unit,
    onWidget: (Int) -> Unit,
    onFolder: (String) -> Unit,
    onEmptyWidget: (Int) -> Unit,
) {
    val rowHeight = geometry.rowHeight
    val iconSize = geometry.iconSize
    val pageStart = homeCellIndex(page, 0)
    val pageRange = pageStart until pageStart + HOME_CELLS
    // The two pages left of the first Home page keep their own cells.
    val savedSide = when (page) { -1 -> savedLeadingSlots; LEFT_HOME_PAGE -> savedLeftSlots; else -> null }
    val previewSide = when (page) { -1 -> previewLeadingSlots; LEFT_HOME_PAGE -> previewLeftSlots; else -> null }
    fun savedAt(index: Int) = if (savedSide != null) savedSide.getOrNull(homeCellLocal(index)) else savedSlots.getOrNull(index)
    fun previewAt(index: Int) = if (previewSide != null) previewSide.getOrNull(homeCellLocal(index)) else previewSlots.getOrNull(index)
    fun savedIndexOf(id: String) = if (savedSide != null) savedSide.indexOf(id).takeIf { it >= 0 }?.let { homeCellIndex(page, it) }
        else savedSlots.indexOf(id).takeIf { it >= 0 }
    fun previewIndexOf(id: String) = if (previewSide != null) previewSide.indexOf(id).takeIf { it >= 0 }?.let { homeCellIndex(page, it) }
        else previewSlots.indexOf(id).takeIf { it >= 0 }
    val draggedId = drag.source?.appId
    val homeTarget = (target as? DropTarget.Home)?.index
    val source = drag.source?.target as? DropTarget.Home
    // Cell indices are negative on the unfolded-only page, so absence is null, never -1.
    val draggedPreviewIndex = draggedId?.let(::previewIndexOf)
    val hiddenIndex = when {
        !drag.active || !drag.moved -> null
        homeTarget != null -> draggedPreviewIndex
        source != null && target !is DropTarget.Dock -> draggedPreviewIndex
        else -> null
    }
    val dimDragged = drag.active && !drag.moved && source != null
    val draggedWidgetSlot = (drag.source?.target as? DropTarget.Widget)?.index
    val resources = LocalContext.current.resources
    val chooseDockApp = stringResource(R.string.dock_choose_app)
    val pending = widgets.pendingPlacement?.takeIf { it.page == page }
    val pendingIsReplacement = pending != null && widgetPlacements.any { it.slot == pending.slot }
    val pageWidgets = widgetPlacements.filter { it.page == page } + listOfNotNull(pending?.takeUnless { pendingIsReplacement })
    val renderedRows = maxOf(rows, pageWidgets.maxOfOrNull { it.row + it.spanY } ?: rows)
    val topPitch = (geometry.widgetHeight + 18f) / 2f
    fun rowTop(row: Int) = if (row <= 2) row * topPitch else geometry.widgetHeight + 18f + (row - 2) * rowHeight
    // Every cell a large folder fills answers for it: a press picks it up, a tap opens it.
    val largeFolderAt = buildMap {
        folders.filter { it.large }.forEach { folder ->
            savedIndexOf(folder.id)?.takeIf { it in pageRange }?.let { anchor -> largeFolderCells(anchor).forEach { put(it, folder.id) } }
        }
    }
    val folderShape = LocalFolderShape.current
    BoxWithConstraints(Modifier.fillMaxWidth().height(rowTop(renderedRows).dp)) {
        val density = LocalDensity.current
        val cellWidth = maxWidth / columns
        val cellWidthPx = with(density) { cellWidth.toPx() }
        val rowHeightPx = with(density) { rowHeight.dp.toPx() }

        repeat(rows * GRID_COLUMNS) { localIndex ->
            // Stored columns beyond the visible ones stay empty and are not drawn.
            if (localIndex % GRID_COLUMNS >= columns) return@repeat
            val globalIndex = pageStart + localIndex
            val cell = DropTarget.Home(globalIndex)
            val savedId = savedAt(globalIndex) ?: largeFolderAt[globalIndex]
            val savedApp = appsById[savedId]
            val savedFolder = folders.firstOrNull { it.id == savedId }
            val previewId = previewAt(globalIndex)
            val merging = drag.active && drag.mergeArmed && drag.mergeIndex == globalIndex
            val highlighted = drag.active && target == cell && !merging && draggedWidgetSlot == null
            val gap = hiddenIndex == globalIndex
            val row = localIndex / GRID_COLUMNS
            val cellHeight = rowTop(row + 1) - rowTop(row)
            Box(Modifier.offset(x = cellWidth * (localIndex % GRID_COLUMNS), y = rowTop(row).dp)
                .width(cellWidth).height(cellHeight.dp).testTag("home-cell-$globalIndex")
                .dropRegion(drag, cell, savedApp?.id ?: savedFolder?.id, page)
                .combinedClickable(onClick = { savedFolder?.let { onFolder(it.id) } },
                    onLongClick = { if (savedId == null && !drag.active) onEmptyWidget(globalIndex) },
                    // Only an empty cell listens for a double tap, so a folder still opens at once.
                    onDoubleClick = if (savedId == null) ({ if (!drag.active) drag.onEmptyCellDoubleTap() }) else null)
                .background(if (highlighted) Glass.copy(alpha = .25f) else Color.Transparent, RoundedCornerShape(16.dp))
                .border(if (highlighted) 2.dp else 0.dp,
                    if (highlighted) Color.White.copy(alpha = .8f) else Color.Transparent, RoundedCornerShape(16.dp)),
                contentAlignment = Alignment.TopCenter) {
                // A folder-shaped backdrop grows behind the resting target to show that dropping groups them.
                if (merging) Box(Modifier.offset(y = (-iconSize * .1f).dp).size((iconSize * 1.2f).dp).testTag("folder-merge-$globalIndex")
                    .background(Glass.copy(alpha = .72f), folderShape.outline((iconSize * 1.2f).dp))
                    .border(2.dp, Color.White.copy(alpha = .85f), folderShape.outline((iconSize * 1.2f).dp)))
                if (drag.active && drag.source?.appId != null && (gap || previewId == null)) Box(
                    Modifier.size(iconSize.dp).testTag(if (gap) "drag-gap-home-$globalIndex" else "empty-home-slot-$globalIndex")
                        .background(Glass.copy(alpha = if (gap) .16f else .08f), RoundedCornerShape(18.dp))
                        .border(if (gap) 2.dp else 1.dp, Color.White.copy(alpha = if (gap) .55f else .3f), RoundedCornerShape(18.dp)))
            }
        }

        val ids = (if (savedSide != null && previewSide != null) savedSide + previewSide
            else savedSlots.slicePage(pageRange) + previewSlots.slicePage(pageRange)).filterNotNull().distinct()
        ids.forEach { id ->
            val previewIndex = previewIndexOf(id)
            val renderIndex = previewIndex?.takeIf { it in pageRange } ?: savedIndexOf(id)?.takeIf { it in pageRange } ?: return@forEach
            val app = appsById[id] ?: return@forEach
            key(id) {
                val localIndex = renderIndex - pageStart
                val row = localIndex / GRID_COLUMNS
                val animatedOffset by animateIntOffsetAsState(
                    IntOffset(((localIndex % GRID_COLUMNS) * cellWidthPx).roundToInt(), with(density) { rowTop(row).dp.toPx() }.roundToInt()),
                    label = "home insertion $id",
                )
                val visible = previewIndex != null && previewIndex in pageRange && renderIndex != hiddenIndex
                val opacity by animateFloatAsState(
                    if (dimDragged && id == draggedId) .28f else 1f,
                    label = "home insertion visibility $id",
                )
                Box(Modifier.offset { animatedOffset }.width(cellWidth).height(rowHeight.dp)
                    .alpha(opacity).testTag("home-app-$id"), contentAlignment = Alignment.TopCenter) {
                    if (visible) AppTile(app, iconSize, labels,
                        onClick = { onLaunch(app, it) }, onLongClick = { onActions(app) })
                }
            }
        }
        folders.forEach { folder ->
            val renderIndex = previewIndexOf(folder.id)?.takeIf { it in pageRange }
                ?: savedIndexOf(folder.id)?.takeIf { it in pageRange } ?: return@forEach
            val localIndex = renderIndex - pageStart
            val row = localIndex / GRID_COLUMNS
            val x = cellWidth * (localIndex % GRID_COLUMNS)
            val y = rowTop(row).dp
            if (folder.large) {
                // Square, at most from the left icon's edge to the right one's and from the top row's
                // icon top to the bottom row's icon bottom. It sits on the bottom row, so its name
                // lines up with that row's app names.
                val iconsBottom = rowTop(row + 1) + iconSize
                val side = minOf(cellWidth.value + iconSize, iconsBottom - rowTop(row))
                LargeFolderTile(folder, appsById, side, labels, drag, page,
                    Modifier.offset(x = x + (cellWidth * 2 - side.dp) / 2, y = (iconsBottom - side).dp).width(side.dp)
                        .testTag("home-folder-${folder.id}"), onOpen = { onFolder(folder.id) }, onLaunch = onLaunch)
            } else FolderTile(folder, appsById, iconSize, labels, drag, page,
                Modifier.offset(x = x, y = y).width(cellWidth).height(rowHeight.dp)
                    .testTag("home-folder-${folder.id}"), onClick = { onFolder(folder.id) })
        }
        pageWidgets.forEach { placement ->
            key("widget-${placement.slot}") {
                val x = cellWidth * placement.column + 5.dp
                val width = (cellWidth * placement.spanX - 10.dp).coerceAtLeast(1.dp)
                val y = rowTop(placement.row)
                val height = (rowTop(placement.row + placement.spanY) - y - 18f).coerceAtLeast(48f)
                val pendingDescription = stringResource(R.string.widget_pending, widgets.pendingProvider?.shortClassName ?: stringResource(R.string.widget))
                if (placement == pending) Surface(Modifier.offset(x = x, y = y.dp).width(width).height(height.dp)
                    .testTag("widget-pending-${placement.slot}").semantics(mergeDescendants = true) {
                        contentDescription = pendingDescription
                    }, color = Glass.copy(alpha = .72f),
                    shape = RoundedCornerShape(24.dp), border = androidx.compose.foundation.BorderStroke(2.dp, Color.White)) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 3.dp)
                        Spacer(Modifier.height(8.dp)); Text(stringResource(R.string.widget_setup_title), color = Ink)
                    }
                } else MovableWidget(placement.id, placement.slot, widgets, drag, target,
                    Modifier.offset(x = x, y = y.dp).width(width).height(height.dp), page = page) { onWidget(placement.slot) }
            }
        }
        // Where a dragged widget would land, at its full size: white where it fits, red where it does not.
        val widgetTarget = homeTarget?.takeIf { drag.active && drag.moved && it in pageRange }
        val movingWidget = draggedWidgetSlot?.let { slot -> widgetPlacements.firstOrNull { it.slot == slot } }
        if (widgetTarget != null && movingWidget != null) {
            val local = homeCellLocal(widgetTarget)
            val column = local % GRID_COLUMNS
            val row = local / GRID_COLUMNS
            val spanX = movingWidget.spanX.coerceAtMost(columns - column).coerceAtLeast(1)
            val spanY = movingWidget.spanY.coerceAtMost(rows - row).coerceAtLeast(1)
            val fits = movingWidget.page == page && movingWidget.column == column && movingWidget.row == row
            val y = rowTop(row)
            val outline = if (fits) Color.White.copy(alpha = .85f) else Color(0xFFFF8A80)
            Box(Modifier.offset(x = cellWidth * column + 5.dp, y = y.dp)
                .width((cellWidth * spanX - 10.dp).coerceAtLeast(1.dp))
                .height((rowTop(row + spanY) - y - 18f).coerceAtLeast(48f).dp)
                .background((if (fits) Glass else Color(0xFFB33B3B)).copy(alpha = .22f), RoundedCornerShape(24.dp))
                .border(2.dp, outline, RoundedCornerShape(24.dp))
                .testTag(if (fits) "widget-drop-footprint" else "widget-drop-blocked"))
        }
    }
}

@Composable
private fun DockAppColumn(
    savedDock: List<String?>,
    previewDock: List<String?>,
    appsById: Map<String, AppEntry>,
    rowHeight: Float,
    iconSize: Float,
    drag: HomeDragState,
    target: DropTarget?,
    onLaunch: (AppEntry, android.graphics.Rect?) -> Unit,
    onChoose: (Int) -> Unit,
    folders: List<FolderEntry> = emptyList(),
    onFolder: (String) -> Unit = {},
    recents: Map<Int, AppEntry> = emptyMap(),
) {
    val foldersById = remember(folders) { folders.associateBy(FolderEntry::id) }
    val draggedId = drag.source?.appId
    val dockTarget = (target as? DropTarget.Dock)?.index
    val source = drag.source?.target as? DropTarget.Dock
    val draggedPreviewIndex = previewDock.indexOf(draggedId)
    val hiddenIndex = when {
        !drag.active || !drag.moved -> null
        dockTarget != null -> draggedPreviewIndex.takeIf { it >= 0 }
        source != null && target !is DropTarget.Home -> draggedPreviewIndex.takeIf { it >= 0 }
        else -> null
    }
    val dimDragged = drag.active && !drag.moved && source != null
    val resources = LocalContext.current.resources
    val chooseDockApp = stringResource(R.string.dock_choose_app)
    val launchBounds = remember(savedDock.size) { List(savedDock.size) { android.graphics.Rect() } }
    val interactions = remember(savedDock.size) { List(savedDock.size) { MutableInteractionSource() } }
    val slotScales = savedDock.indices.map { index ->
        val pressed by interactions[index].collectIsPressedAsState()
        val scale by animateFloatAsState(if (pressed) .92f else 1f, label = "dock press $index")
        scale
    }
    val density = LocalDensity.current
    val rowHeightPx = with(density) { rowHeight.dp.toPx() }
    Box(Modifier.fillMaxWidth().height((rowHeight * savedDock.size).dp)) {
        savedDock.indices.forEach { index ->
            val cell = DropTarget.Dock(index)
            val savedApp = appsById[savedDock[index]]
            val savedFolder = foldersById[savedDock[index]]
            val recentApp = recents[index]
            val previewId = previewDock.getOrNull(index)
            val highlighted = drag.active && target == cell
            val gap = hiddenIndex == index
            Box(Modifier.fillMaxWidth().height(rowHeight.dp).offset(y = (rowHeight * index).dp)
                .background(if (highlighted) Color.White.copy(alpha = .3f) else Color.Transparent, RoundedCornerShape(16.dp)),
                contentAlignment = Alignment.Center) {
                when {
                    gap -> Box(Modifier.size(iconSize.dp).testTag("drag-gap-dock-$index")
                        .background(Glass.copy(alpha = .16f), RoundedCornerShape(14.dp))
                        .border(2.dp, Color.White.copy(alpha = .55f), RoundedCornerShape(14.dp)))
                    previewId == null && recentApp != null -> Image(recentApp.icon.asImageBitmap(), null,
                        Modifier.size((iconSize * .9f).dp).alpha(.85f).clip(RoundedCornerShape(10.dp)).testTag("dock-recent-${recentApp.id}"))
                    previewId == null -> Icon(Icons.Rounded.Add, null, tint = Color.White, modifier = Modifier.size(24.dp))
                }
            }
            Box(Modifier.fillMaxWidth().height(rowHeight.dp).offset(y = (rowHeight * index).dp)
                .testTag("dock-slot-$index").dropRegion(drag, cell, savedApp?.id ?: savedFolder?.id ?: recentApp?.id)
                .semantics(mergeDescendants = true) {
                    contentDescription = savedApp?.label ?: savedFolder?.title
                        ?: recentApp?.let { resources.getString(R.string.dock_recent_app, it.label) }
                        ?: resources.getString(R.string.dock_choose_slot, index + 1)
                }
                .combinedClickable(interactionSource = interactions[index], indication = LocalIndication.current, role = Role.Button, onClick = {
                    when {
                        savedApp != null -> onLaunch(savedApp, launchBounds[index])
                        savedFolder != null -> onFolder(savedFolder.id)
                        recentApp != null -> onLaunch(recentApp, launchBounds[index])
                        else -> onChoose(index)
                    }
                }, onLongClick = null)
                .semantics { onLongClick(chooseDockApp) { onChoose(index); true } })
        }
        // A short line parts the apps kept in the dock from the recent ones filling its empty places.
        fun recentAt(index: Int) = previewDock.getOrNull(index) == null && recents[index] != null
        fun keptAt(index: Int) = previewDock.getOrNull(index) != null
        (1 until savedDock.size).filter { index ->
            (keptAt(index - 1) && recentAt(index)) || (recentAt(index - 1) && keptAt(index))
        }.forEach { index ->
            Box(Modifier.fillMaxWidth().offset(y = (rowHeight * index).dp - .75.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.fillMaxWidth(.42f).height(1.5.dp).background(Color.White.copy(alpha = .5f), RoundedCornerShape(1.dp))
                    .testTag("dock-recents-divider-$index"))
            }
        }

        val ids = (savedDock + previewDock).filterNotNull().distinct()
        ids.forEach { id ->
            val savedIndex = savedDock.indexOf(id)
            val previewIndex = previewDock.indexOf(id)
            val renderIndex = previewIndex.takeIf { it >= 0 } ?: savedIndex.takeIf { it >= 0 } ?: return@forEach
            val app = appsById[id]
            val folder = foldersById[id]
            if (app == null && folder == null) return@forEach
            key(id) {
                val animatedOffset by animateIntOffsetAsState(
                    IntOffset(0, (renderIndex * rowHeightPx).roundToInt()), label = "dock insertion $id")
                val visible = previewIndex >= 0 && renderIndex != hiddenIndex
                val opacity by animateFloatAsState(
                    if (!visible) 0f else if (dimDragged && id == draggedId) .28f else 1f,
                    label = "dock insertion visibility $id",
                )
                Box(Modifier.offset { animatedOffset }.fillMaxWidth().height(rowHeight.dp).alpha(opacity)
                    .testTag("dock-app-$id"), contentAlignment = Alignment.Center) {
                    if (app != null) Box(Modifier.size(iconSize.dp).graphicsLayer { scaleX = slotScales[renderIndex]; scaleY = slotScales[renderIndex] }) {
                        Image(app.icon.asImageBitmap(), null, Modifier.fillMaxSize().testTag("dock-icon-$id")
                            .onGloballyPositioned { if (savedIndex >= 0) launchBounds[savedIndex].set(it.boundsInWindow().toAndroidBounds()) }
                            .clip(RoundedCornerShape(11.dp)))
                        NotificationBadge(badgeCount(app), iconSize.dp, Modifier.align(Alignment.TopEnd).offset(x = iconSize.dp * .12f, y = -iconSize.dp * .12f))
                    }
                    else if (folder != null) Box(Modifier.graphicsLayer { scaleX = slotScales[renderIndex]; scaleY = slotScales[renderIndex] }) {
                        DockFolderIcon(folder, appsById, iconSize, drag)
                        NotificationBadge(badgeCount(folder.appIds, appsById), iconSize.dp,
                            Modifier.align(Alignment.TopEnd).offset(x = iconSize.dp * .12f, y = -iconSize.dp * .12f))
                    }
                }
            }
        }
    }
}

private fun <T> List<T>.slicePage(range: IntRange): List<T> =
    if (isEmpty() || range.first >= size) emptyList() else subList(range.first, minOf(range.last + 1, size))

/** A folder in the dock: its first four apps in a glass square, which apps can be dropped onto. */
@Composable
private fun DockFolderIcon(folder: FolderEntry, apps: Map<String, AppEntry>, size: Float, drag: HomeDragState, modifier: Modifier = Modifier) {
    val outline = LocalFolderShape.current.outline(size.dp)
    Box(modifier.size(size.dp).clip(outline)
        .folderGlass(outline)
        .dropRegion(drag, DropTarget.Folder(folder.id), folderId = folder.id).testTag("dock-folder-${folder.id}")) {
        FolderPreviewIcons(folder, apps, size)
    }
}

/** A folder's first four apps, two by two, kept inside the folder's outline. */
@Composable
private fun FolderPreviewIcons(folder: FolderEntry, apps: Map<String, AppEntry>, size: Float) {
    val inset = size * LocalFolderShape.current.contentInset
    val gap = size * .06f
    val mini = (size - 2 * inset - gap) / 2
    folder.appIds.take(4).forEachIndexed { index, id ->
        apps[id]?.let { app ->
            Box(Modifier.offset(x = (inset + (mini + gap) * (index % 2)).dp, y = (inset + (mini + gap) * (index / 2)).dp).size(mini.dp)) {
                Image(app.icon.asImageBitmap(), null, Modifier.fillMaxSize().clip(RoundedCornerShape((mini * .24f).dp)))
                NotificationDot(badgeCount(app), mini.dp, Modifier.align(Alignment.TopEnd))
            }
        }
    }
}

/**
 * A large folder on Home: its first three apps as big icons that open with a tap, and the next ones
 * small in the last corner, which opens the whole folder. With four apps or fewer all are big.
 */
@Composable
private fun LargeFolderTile(folder: FolderEntry, apps: Map<String, AppEntry>, side: Float, labels: Boolean,
    drag: HomeDragState, page: Int, modifier: Modifier, onOpen: () -> Unit, onLaunch: (AppEntry, android.graphics.Rect?) -> Unit) {
    val shape = LocalFolderShape.current
    val outline = shape.outline(side.dp)
    val members = folder.appIds.mapNotNull(apps::get)
    val allBig = members.size <= 4
    val inset = side * shape.contentInset
    val gap = side * .06f
    val cell = (side - 2 * inset - gap) / 2
    fun place(position: Int) = Modifier.offset(x = (inset + (cell + gap) * (position % 2)).dp, y = (inset + (cell + gap) * (position / 2)).dp)
    val openLabel = stringResource(R.string.folder_open, folder.title)
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(side.dp).clip(outline)
            .folderGlass(outline)
            .clickable(onClickLabel = openLabel, onClick = onOpen)
            .dropRegion(drag, DropTarget.Folder(folder.id), page = page, folderId = folder.id)
            .testTag("folder-drop-${folder.id}")) {
            members.take(if (allBig) 4 else 3).forEachIndexed { position, app ->
                val bounds = remember { android.graphics.Rect() }
                Box(place(position).size(cell.dp)) {
                    Image(app.icon.asImageBitmap(), app.label, Modifier.fillMaxSize()
                        .onGloballyPositioned { bounds.set(it.boundsInWindow().toAndroidBounds()) }
                        .clip(RoundedCornerShape((cell * .24f).dp)).clickable { onLaunch(app, bounds) }
                        .testTag("large-folder-app-${app.id}"))
                    NotificationBadge(badgeCount(app), cell.dp, Modifier.align(Alignment.TopEnd))
                }
            }
            if (!allBig) Box(place(3).size(cell.dp).clip(RoundedCornerShape((cell * .24f).dp))
                .clickable(onClickLabel = openLabel, onClick = onOpen).testTag("large-folder-more-${folder.id}")) {
                val mini = (cell - gap / 2) / 2
                members.drop(3).take(4).forEachIndexed { position, app ->
                    Box(Modifier.offset(x = ((mini + gap / 2) * (position % 2)).dp, y = ((mini + gap / 2) * (position / 2)).dp).size(mini.dp)) {
                        Image(app.icon.asImageBitmap(), null, Modifier.fillMaxSize().clip(RoundedCornerShape((mini * .24f).dp)))
                        NotificationDot(badgeCount(app), mini.dp, Modifier.align(Alignment.TopEnd))
                    }
                }
            }
        }
        // Set like the app names beside it, so they share a line.
        if (labels) Text(folder.title, color = Color.White, fontSize = 11.sp, lineHeight = 14.sp, maxLines = 1,
            overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
            style = TextStyle(shadow = Shadow(Color.Black.copy(alpha = .55f), Offset(0f, 1f), 3f)), modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
private fun FolderTile(folder: FolderEntry, apps: Map<String, AppEntry>, size: Float, labels: Boolean,
    drag: HomeDragState, page: Int, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val description = androidx.compose.ui.res.pluralStringResource(R.plurals.folder_description, folder.appIds.size, folder.title, folder.appIds.size)
    Column(modifier.clickable(onClick = onClick).semantics(mergeDescendants = true) {
        contentDescription = description
    }, horizontalAlignment = Alignment.CenterHorizontally) {
        Box {
        val outline = LocalFolderShape.current.outline(size.dp)
        Box(Modifier.size(size.dp).clip(outline)
            .folderGlass(outline)
            .dropRegion(drag, DropTarget.Folder(folder.id), page = page, folderId = folder.id)
            .testTag("folder-drop-${folder.id}")) {
            FolderPreviewIcons(folder, apps, size)
        }
        NotificationBadge(badgeCount(folder.appIds, apps), size.dp,
            Modifier.align(Alignment.TopEnd).offset(x = size.dp * .12f, y = -size.dp * .12f))
        }
        if (labels) Text(folder.title, color = Color.White, fontSize = 11.sp, maxLines = 1,
            overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
private fun AppTile(app: AppEntry, size: Float, labels: Boolean, modifier: Modifier = Modifier, onClick: (android.graphics.Rect) -> Unit, onLongClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) .92f else 1f, label = "app press")
    val iconSize by animateDpAsState(size.dp, label = "icon size")
    val bounds = remember { android.graphics.Rect() }
    val appOptions = stringResource(R.string.app_options)
    Column(modifier.fillMaxWidth().heightIn(min = 48.dp).semantics(mergeDescendants = true) { contentDescription = app.label }
        .clickable(interactionSource = interaction, indication = LocalIndication.current,
            role = Role.Button, onClick = { onClick(bounds) })
        .semantics { onLongClick(appOptions) { onLongClick(); true } }.padding(horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(iconSize)) {
            Image(app.icon.asImageBitmap(), null, Modifier.fillMaxSize().onGloballyPositioned { bounds.set(it.boundsInWindow().toAndroidBounds()) }
                .graphicsLayer { scaleX = scale; scaleY = scale }.clip(RoundedCornerShape((size * .24f).dp)))
            NotificationBadge(badgeCount(app), iconSize, Modifier.align(Alignment.TopEnd).offset(x = iconSize * .12f, y = -iconSize * .12f))
        }
        if (labels) Text(app.label, color = Color.White, fontSize = 11.sp, lineHeight = 14.sp, maxLines = 1,
            overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
            style = TextStyle(shadow = Shadow(Color.Black.copy(alpha = .55f), Offset(0f, 1f), 3f)), modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
private fun UpdateCard(version: String, onOpen: () -> Unit, onClose: () -> Unit) {
    val shape = RoundedCornerShape(22.dp)
    val liquid = LocalGlassStyle.current == GlassStyle.LIQUID
    Surface(Modifier.widthIn(max = 440.dp).clip(shape).clickable(onClick = onOpen)
        .then(if (liquid) Modifier.liquidGlass(shape) else Modifier).testTag("update-card"),
        color = (LocalGlassAccent.current ?: Glass).copy(alpha = if (liquid) .7f else .94f), contentColor = Ink, shape = shape,
        border = if (liquid) null else androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = .6f))) {
        Row(Modifier.padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.NewReleases, null, Modifier.size(22.dp))
            Column(Modifier.weight(1f, fill = false).padding(start = 12.dp, end = 4.dp)) {
                Text(stringResource(R.string.update_card_title, version), fontWeight = FontWeight.SemiBold,
                    style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(stringResource(R.string.update_card_text), style = MaterialTheme.typography.bodySmall,
                    color = Ink.copy(alpha = .7f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            IconButton(onClick = onClose, Modifier.testTag("update-card-close")) {
                Icon(Icons.Rounded.Close, stringResource(R.string.update_card_close), Modifier.size(20.dp))
            }
        }
    }
}

@Composable
private fun GlassCard(modifier: Modifier = Modifier, onClick: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Surface(modifier.fillMaxSize().clip(RoundedCornerShape(24.dp)).clickable(onClick = onClick),
        color = Glass.copy(alpha = .24f), shape = RoundedCornerShape(24.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = .18f))) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.SpaceBetween, content = content)
    }
}

@Composable
private fun currentTime(): LocalDateTime {
    val time by produceState(LocalDateTime.now()) { while (true) { value = LocalDateTime.now(); delay(1000) } }
    return time
}

@Composable
private fun ClockCard(onClick: () -> Unit) {
    val time = currentTime()
    val format = if (android.text.format.DateFormat.is24HourFormat(LocalContext.current)) "HH:mm" else "h:mm"
    GlassCard(onClick = onClick) {
        Icon(Icons.Rounded.Schedule, stringResource(R.string.clock_widget_description), tint = Color.White, modifier = Modifier.size(20.dp))
        Text(time.format(DateTimeFormatter.ofPattern(format)), color = Color.White, fontWeight = FontWeight.Light, fontSize = 30.sp, maxLines = 1)
        Text(stringResource(R.string.local_time), color = Color.White.copy(alpha = .8f), fontSize = 11.sp)
    }
}

@Composable
private fun DateCard(onClick: () -> Unit) {
    val date = currentTime()
    val locale = LocalConfiguration.current.locales[0]
    GlassCard(onClick = onClick) {
        Text(date.format(localizedDateFormatter(locale, "EEEE")), color = Color.White, fontSize = 12.sp, maxLines = 1)
        Text(date.dayOfMonth.toString(), color = Color.White, fontWeight = FontWeight.Light, fontSize = 40.sp, lineHeight = 42.sp)
        Text(date.format(localizedDateFormatter(locale, "LLLL")), color = Color.White.copy(alpha = .8f), fontSize = 12.sp)
    }
}

@Composable
private fun ExpandedCard(onClick: () -> Unit) {
    val date = currentTime()
    val locale = LocalConfiguration.current.locales[0]
    GlassCard(onClick = onClick) {
        Column {
            Text(date.format(localizedDateFormatter(locale, "EEEE")), color = Color.White, fontSize = 22.sp)
            Text(date.format(localizedDateFormatter(locale, "MMMMd")), color = Color.White.copy(alpha = .8f), fontSize = 16.sp)
        }
        Column {
            Icon(Icons.Rounded.Widgets, null, tint = Color.White, modifier = Modifier.size(32.dp))
            Spacer(Modifier.height(16.dp))
            Text(stringResource(R.string.info_card_title), color = Color.White, fontSize = 28.sp, lineHeight = 32.sp, fontWeight = FontWeight.Light)
            Spacer(Modifier.height(12.dp))
            Text(stringResource(R.string.info_card_detail), color = Color.White.copy(alpha = .85f), fontSize = 14.sp)
            Spacer(Modifier.height(20.dp))
            FilledTonalButton(onClick = onClick) { Icon(Icons.Rounded.Add, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(stringResource(R.string.add_widget)) }
        }
    }
}

@Composable
private fun WidgetSlot(id: Int, slot: Int, controller: WidgetController, modifier: Modifier, onAdd: () -> Unit, fallback: @Composable () -> Unit) {
    var restoreMessage by remember(slot) { mutableStateOf<String?>(null) }
    val restoreUnavailable = stringResource(R.string.widget_restore_unavailable)
    BoxWithConstraints(modifier.clip(RoundedCornerShape(24.dp)).testTag("widget-slot-$slot")) {
        val displayedContentSize = WidgetContentSize(maxWidth.value, maxHeight.value)
        if (id == NEEDS_BINDING_WIDGET) {
            val restore = controller.restoreDescriptor(slot)
            Surface(Modifier.fillMaxSize().testTag("widget-restore-$slot"), color = Glass.copy(alpha = .88f),
                shape = RoundedCornerShape(24.dp), border = androidx.compose.foundation.BorderStroke(2.dp, Color.White.copy(alpha = .7f))) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(restore?.title ?: stringResource(R.string.saved_widget), color = Ink, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
                    Text(restore?.profileLabel?.let { profileName(it) } ?: stringResource(R.string.unavailable_profile), color = Ink.copy(alpha = .72f),
                        style = MaterialTheme.typography.bodySmall)
                    restoreMessage?.let { Text(it, color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center) }
                    // Side by side where they fit, one above the other on a narrow widget.
                    FlowRow(horizontalArrangement = Arrangement.Center) {
                        TextButton(onClick = {
                            if (!controller.rebindRestoredWidget(slot, contentSize = displayedContentSize))
                                restoreMessage = restoreUnavailable
                        },
                            modifier = Modifier.testTag("widget-restore-reconnect-$slot")) { Text(stringResource(R.string.reconnect)) }
                        TextButton(onClick = onAdd, modifier = Modifier.testTag("widget-restore-replace-$slot")) { Text(stringResource(R.string.replace)) }
                    }
                }
            }
            return@BoxWithConstraints
        }
        val version = controller.providersVersion
        val info = remember(id, version) { if (id >= 0) controller.info(id) else null }
        if (info == null) {
            // A provider being updated returns shortly; one Android has let go is connected again.
            if (id >= 0) LaunchedEffect(id, version) {
                controller.recover(slot, id)
                repeat(40) {
                    delay(3_000)
                    if (controller.info(id) != null) { controller.refreshProviders(); return@LaunchedEffect }
                }
            }
            fallback()
        }
        else {
            key(id) {
                AndroidView(factory = { context -> controller.host.createView(context, id, info) },
                    modifier = Modifier.fillMaxSize())
            }
        }
    }
}

/** What follows the finger during a drag: an app's icon, a folder, or the widget at its full size. */
@Composable
private fun BoxScope.DragGhosts(drag: HomeDragState, appsById: Map<String, AppEntry>, layout: HomeLayout, widgets: WidgetController) {
    var origin by remember { mutableStateOf(Offset.Zero) }
    Box(Modifier.matchParentSize().onGloballyPositioned { origin = it.boundsInRoot().topLeft }) {
        appsById[drag.source?.appId]?.let { app ->
            val size = 66.dp
            val px = with(LocalDensity.current) { size.toPx() }
            Image(app.icon.asImageBitmap(), stringResource(R.string.moving_app, app.label), Modifier
                .offset { IntOffset((drag.pointer.x - origin.x - px / 2).roundToInt(), (drag.pointer.y - origin.y - px * .65f).roundToInt()) }
                .size(size).shadow(16.dp, RoundedCornerShape(16.dp)).clip(RoundedCornerShape(16.dp)).testTag("drag-ghost"))
        }
        drag.source?.appId?.let { layout.folder(it) }?.let { folder ->
            Surface(Modifier.offset { IntOffset((drag.pointer.x - origin.x - 42.dp.toPx()).roundToInt(),
                (drag.pointer.y - origin.y - 52.dp.toPx()).roundToInt()) }.size(84.dp)
                .shadow(16.dp, RoundedCornerShape(20.dp)).testTag("folder-drag-ghost"),
                color = Glass.copy(alpha = .96f), shape = RoundedCornerShape(20.dp)) {
                Box(contentAlignment = Alignment.Center) { Text(folder.title, color = Ink, textAlign = TextAlign.Center) }
            }
        }
        val source = drag.source
        source?.widgetId?.let { id ->
            // The widget keeps its size and the point it was picked up by stays under the finger.
            val bounds = source.bounds
            val density = LocalDensity.current
            val width = with(density) { bounds.width.coerceAtLeast(1f).toDp() }
            val height = with(density) { bounds.height.coerceAtLeast(1f).toDp() }
            val snapshot = drag.widgetSnapshot
            Box(Modifier.offset { IntOffset((drag.pointer.x - drag.origin.x + bounds.left - origin.x).roundToInt(),
                    (drag.pointer.y - drag.origin.y + bounds.top - origin.y).roundToInt()) }
                .size(width, height).graphicsLayer { alpha = .88f }
                .shadow(16.dp, RoundedCornerShape(24.dp)).clip(RoundedCornerShape(24.dp)).testTag("drag-ghost")) {
                if (snapshot != null) Image(snapshot, widgetLabel(id, widgets), Modifier.fillMaxSize())
                else Surface(Modifier.fillMaxSize(), color = Glass.copy(alpha = .95f), shape = RoundedCornerShape(24.dp)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Rounded.Widgets, null, tint = Ink)
                        Spacer(Modifier.height(8.dp))
                        Text(widgetLabel(id, widgets), color = Ink, maxLines = 2, textAlign = TextAlign.Center)
                    }
                }
            }
        }
    }
}

@Composable
private fun widgetLabel(id: Int, controller: WidgetController) = when (id) {
    CLOCK_WIDGET -> stringResource(R.string.widget_clock)
    DATE_WIDGET -> stringResource(R.string.widget_date)
    INFO_WIDGET -> stringResource(R.string.widget_panel)
    EMPTY_WIDGET -> stringResource(R.string.add_widget)
    else -> remember(id, controller) { controller.label(id) }
}

@Composable
private fun MovableWidget(id: Int, slot: Int, controller: WidgetController, drag: HomeDragState,
    target: DropTarget?, modifier: Modifier, page: Int, onAdd: () -> Unit) {
    val cell = DropTarget.Widget(slot)
    val moveOrReplace = stringResource(R.string.move_or_replace_widget)
    // The widget draws through this layer, so a picture of it can follow the finger as it moves.
    val picture = rememberGraphicsLayer()
    val pickedUp = drag.source?.target == cell
    LaunchedEffect(pickedUp) {
        if (pickedUp) drag.widgetSnapshot = runCatching { picture.toImageBitmap() }.getOrNull()
    }
    WidgetSlot(id, slot, controller, modifier.dropRegion(drag, cell, page = page, widgetId = id)
        .alpha(if (pickedUp) .3f else 1f)
        .border(if (drag.active && target == cell) 2.dp else 0.dp,
            if (drag.active && target == cell) Color.White else Color.Transparent, RoundedCornerShape(24.dp))
        .drawWithContent { picture.record { this@drawWithContent.drawContent() }; drawLayer(picture) }
        .semantics { onLongClick(moveOrReplace) { onAdd(); true } }, onAdd) {
        when (id) {
            CLOCK_WIDGET -> ClockCard(onAdd)
            DATE_WIDGET -> DateCard(onAdd)
            INFO_WIDGET -> if (slot % 3 == 2) ExpandedCard(onAdd) else GlassCard(onClick = onAdd) {
                Icon(Icons.Rounded.Widgets, null, tint = Color.White, modifier = Modifier.size(28.dp))
                Text(stringResource(R.string.your_widgets), color = Color.White, fontSize = 15.sp, maxLines = 1)
                Text(stringResource(R.string.tap_to_choose), color = Color.White.copy(alpha = .8f), fontSize = 12.sp)
            }
            else -> Surface(Modifier.fillMaxSize().clickable(onClick = onAdd), color = Glass.copy(alpha = .18f),
                shape = RoundedCornerShape(24.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = .25f))) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Rounded.Add, null, tint = Color.White)
                    Text(stringResource(if (id >= 0) R.string.widget_unavailable else R.string.add_widget), color = Color.White, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun AppPicker(apps: List<AppEntry>, dockSlot: Int?, onSelect: (AppEntry) -> Unit, onClear: () -> Unit,
    onLongClick: (AppEntry) -> Unit, canSelect: (AppEntry) -> Boolean = { true }, blockedHint: String? = null) {
    var query by rememberSaveable { mutableStateOf("") }
    val filtered = remember(apps, query) { apps.filter { it.label.contains(query.trim(), ignoreCase = true) } }
    Column(Modifier.fillMaxWidth().fillMaxHeight(.88f).padding(horizontal = 20.dp).imePadding()) {
        Text(if (dockSlot == null) stringResource(R.string.your_apps) else stringResource(R.string.dock_position_label, dockSlot + 1), style = MaterialTheme.typography.headlineSmall)
        OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth().padding(vertical = 16.dp).testTag("search-field"),
            placeholder = { Text(stringResource(R.string.search_apps)) }, leadingIcon = { Icon(Icons.Rounded.Search, null) }, singleLine = true,
            trailingIcon = { if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Rounded.Close, stringResource(R.string.clear_search)) } }, shape = RoundedCornerShape(20.dp))
        if (dockSlot != null) TextButton(onClick = onClear) { Text(stringResource(R.string.dock_leave_empty)) }
        if (blockedHint != null) Text(blockedHint, color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(bottom = 8.dp).testTag("dock-full-guidance"))
        LazyColumn(Modifier.weight(1f)) {
            if (filtered.isEmpty()) item { Text(stringResource(R.string.no_apps_found), Modifier.padding(vertical = 24.dp)) }
            items(filtered, key = { it.id }) { app ->
                val enabled = canSelect(app)
                Row(Modifier.fillMaxWidth().testTag("picker-app-${app.id}")
                    .combinedClickable(enabled = enabled, onClick = { onSelect(app) }, onLongClick = { onLongClick(app) })
                    .alpha(if (enabled) 1f else .45f)
                    .padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Image(app.icon.asImageBitmap(), null, Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)))
                    Text(app.label, Modifier.padding(start = 16.dp).weight(1f), maxLines = 2)
                    if (dockSlot != null && enabled) Icon(Icons.Rounded.Add, stringResource(R.string.choose_app, app.label))
                }
            }
        }
    }
}

/**
 * What a widget offers beyond its frame, in a small menu beside it. The exact size stays folded
 * away: dragging the frame is the usual way to change it.
 */
@Composable
private fun WidgetActions(
    placement: WidgetPlacement,
    title: String,
    anchor: androidx.compose.ui.geometry.Rect?,
    canConfigure: Boolean,
    onConfigure: () -> Unit,
    isValid: (Int, Int) -> Boolean,
    onResize: (Int, Int) -> Unit,
    onStartResize: () -> Unit,
    canMoveToPage: (Int) -> Boolean,
    onMoveToPage: (Int) -> Unit,
    homePages: Int,
    onReplace: () -> Unit,
    onRemove: () -> Unit,
    onClose: () -> Unit,
    rows: Int = DEFAULT_HOME_ROWS,
    columns: Int = DEFAULT_HOME_COLUMNS,
) {
    val width = placement.spanX
    val height = placement.spanY
    val feasible = placement.page >= LEFT_HOME_PAGE && placement.row in 0 until rows && columns - placement.column >= 1
    var exactSize by rememberSaveable(placement.slot) { mutableStateOf(false) }
    FloatingMenu(anchor, title, "widget-menu-${placement.slot}", onClose) {
        if (canConfigure) MenuRow(Icons.Rounded.Settings, stringResource(R.string.widget_settings), onConfigure,
            Modifier.testTag("widget-settings-${placement.slot}"))
        if (feasible) MenuRow(Icons.Rounded.OpenInFull, stringResource(R.string.resize), onStartResize, Modifier.testTag("widget-resize-${placement.slot}"))
        MenuRow(Icons.Rounded.SwapHoriz, stringResource(R.string.replace), onReplace, Modifier.testTag("widget-replace-${placement.slot}"))
        if (homePages > 1) {
            Row(Modifier.fillMaxWidth().padding(start = 16.dp, top = 12.dp, end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.ViewCarousel, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(14.dp))
                Text(stringResource(R.string.widget_move_page), style = MaterialTheme.typography.bodyMedium)
            }
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(start = 42.dp, end = 8.dp, top = 2.dp, bottom = 4.dp)) {
                repeat(homePages) { page ->
                    val here = page == placement.page
                    val description = stringResource(R.string.move_to_page, page + 1)
                    Box(Modifier.size(40.dp).clip(CircleShape)
                        .background(if (here) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
                        .clickable(enabled = !here && canMoveToPage(page)) { onMoveToPage(page) }
                        .semantics { contentDescription = description }
                        .testTag("widget-move-${placement.slot}-page-$page"), contentAlignment = Alignment.Center) {
                        Text("${page + 1}", style = MaterialTheme.typography.bodyMedium,
                            color = if (here || canMoveToPage(page)) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = .38f))
                    }
                }
            }
        }
        if (feasible) {
            MenuRow(Icons.Rounded.Straighten, stringResource(R.string.widget_exact_size), { exactSize = !exactSize },
                Modifier.testTag("widget-exact-size-${placement.slot}")) {
                Text("$width × $height", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Icon(if (exactSize) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null, Modifier.padding(start = 4.dp).size(18.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (exactSize) {
                WidgetSizeStepper(stringResource(R.string.width), androidx.compose.ui.res.pluralStringResource(R.plurals.columns, width, width),
                    stringResource(R.string.decrease_width), stringResource(R.string.increase_width),
                    canDecrease = width > 1 && isValid(width - 1, height), canIncrease = placement.column + width < columns && isValid(width + 1, height),
                    onDecrease = { onResize(width - 1, height) }, onIncrease = { onResize(width + 1, height) })
                WidgetSizeStepper(stringResource(R.string.height), androidx.compose.ui.res.pluralStringResource(R.plurals.rows, height, height),
                    stringResource(R.string.decrease_height), stringResource(R.string.increase_height),
                    canDecrease = height > 1 && isValid(width, height - 1), canIncrease = placement.row + height < rows && isValid(width, height + 1),
                    onDecrease = { onResize(width, height - 1) }, onIncrease = { onResize(width, height + 1) })
            }
        }
        HorizontalDivider(Modifier.padding(vertical = 4.dp))
        MenuRow(Icons.Rounded.DeleteOutline, stringResource(R.string.remove), onRemove, Modifier.testTag("widget-remove-${placement.slot}"),
            tint = MaterialTheme.colorScheme.error)
    }
}

@Composable
private fun WidgetSizeStepper(label: String, value: String, decrease: String, increase: String,
    canDecrease: Boolean, canIncrease: Boolean, onDecrease: () -> Unit, onIncrease: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 50.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        IconButton(onClick = onDecrease, enabled = canDecrease, modifier = Modifier.size(36.dp)) { Icon(Icons.Rounded.Remove, decrease, Modifier.size(18.dp)) }
        Text(value, Modifier.width(62.dp), style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
        IconButton(onClick = onIncrease, enabled = canIncrease, modifier = Modifier.size(36.dp)) { Icon(Icons.Rounded.Add, increase, Modifier.size(18.dp)) }
    }
}

/** The name of Home's left page, for its page control and accessibility state. */
private fun leftPageTitle(page: LeftPage) = when (page) {
    LeftPage.GOOGLE_NEWS -> R.string.left_page_google_news
    LeftPage.RSS -> R.string.rss_title
    LeftPage.HOME -> R.string.left_page
}
