package media.whitewhale.iduo

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.content.pm.LauncherApps
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Path
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.text.Collator

/** Home's left page: Google News headlines, or the user's own RSS sources. */
enum class LeftPage { GOOGLE_NEWS, RSS, HOME }

/** Recently opened apps remembered for the dock and the library. */
const val MAX_RECENT_APPS = 12

/** How the dock appears: always, slid in from the right edge on demand, or never. */
enum class DockMode { SHOWN, SLIDE, HIDDEN }

/** One drawing from an icon pack, chosen for a single app. */
data class IconChoice(val pack: String, val drawable: String)

data class AppEntry(
    val id: String,
    val label: String,
    val icon: Bitmap,
    val component: ComponentName = ComponentName.unflattenFromString(parseProfileAppId(id)?.component ?: id)
        ?: ComponentName("", ""),
    val user: UserHandle = Process.myUserHandle(),
    val userSerial: Long = 0,
    val profileLabel: String = "Personal",
    val isWork: Boolean = false,
    val available: Boolean = true,
    /** The library folder the app belongs in. */
    val category: AppCategory = AppCategory.OTHER,
    /** A second copy of a personal app (Dual Messenger): listed with personal apps, kept to its profile. */
    val isClone: Boolean = false,
) {
    val packageName: String get() = component.packageName
    /** In a profile other than the personal one, so its ID and backups are tied to that profile. */
    val inOtherProfile: Boolean get() = isWork || isClone
}

data class LauncherState(
    val apps: List<AppEntry> = emptyList(),
    val profiles: List<AppProfile> = emptyList(),
    val folders: List<FolderEntry> = emptyList(),
    val homeSlots: List<String?> = emptyList(),
    val leadingSlots: List<String?> = List(HOME_CELLS) { null },
    /** The extra Home page on the left, in use when [leftPage] is [LeftPage.HOME]. */
    val leftSlots: List<String?> = List(HOME_CELLS) { null },
    val editRevision: Int = 0,
    val canUndoEdit: Boolean = false,
    val dock: List<String?> = List(4) { null },
    val widgetPlacements: List<WidgetPlacement> = DEFAULT_WIDGET_PLACEMENTS,
    val widgetRestores: List<WidgetRestore> = emptyList(),
    val googleSearch: Boolean = true,
    val compact: LayoutPreset = LayoutPreset(),
    val expanded: LayoutPreset = LayoutPreset(),
    val labels: Boolean = true,
    val verticalStatus: Boolean = true,
    /** On the cover screen, status runs across the top rather than above the dock. */
    val coverStatusAtTop: Boolean = true,
    val homeRows: Int = DEFAULT_HOME_ROWS,
    val homeColumns: Int = DEFAULT_HOME_COLUMNS,
    /** How see-through an open folder's background is, from opaque (0) to [MAX_FOLDER_TRANSPARENCY]. */
    val folderTransparency: Float = DEFAULT_FOLDER_TRANSPARENCY,
    /** The outline of folders on Home and in the dock. */
    val folderShape: HomeShape = HomeShape.SQUARE,
    /** The outline app icons are cut to; icons that are not adaptive, or come from an icon pack, keep their own. */
    val iconShape: HomeShape = HomeShape.SQUARE,
    val iconStyle: IconStyle = IconStyle.ORIGINAL,
    /** Whether [iconStyle] applies only while iDuo is dark. */
    val iconStyleWhenDark: Boolean = true,
    /** All apps as horizontal pages of a grid instead of a vertical list. */
    val libraryGrid: Boolean = false,
    /** All apps as folders by purpose, like iOS's App Library; wins over [libraryGrid]. */
    val libraryFolders: Boolean = false,
    /** What Home's left page shows. */
    val leftPage: LeftPage = LeftPage.GOOGLE_NEWS,
    /** A double tap on empty Home space locks the screen. */
    val doubleTapLock: Boolean = true,
    /** A downward swipe on Home opens notifications or Quick Settings. */
    val swipeDownShade: Boolean = true,
    /** An upward swipe on Home opens search. */
    val swipeUpSearch: Boolean = true,
    /** Whether the cover screen follows the device's rotation; it stays upright by default. */
    val coverRotation: Boolean = false,
    /** Home blurs and tilts while the phone folds or unfolds, and comes into focus on the other screen. */
    val foldAnimation: Boolean = true,
    /** A red badge on Home's icons counts each app's waiting notifications, given notification access. */
    val notificationBadges: Boolean = false,
    /** Package of the chosen third-party icon pack, or null for the apps' own icons. */
    val iconPack: String? = null,
    /** Icons chosen by hand for single apps: app id to an icon pack's package and drawing. */
    val iconOverrides: Map<String, IconChoice> = emptyMap(),
    /** Every app lives on Home pages, and All apps is not shown. */
    val appsOnHome: Boolean = false,
    /** Apps that On Home put on Home, taken off again when it is turned off. */
    val homeAddedApps: Set<String> = emptySet(),
    /** Apps opened from Home, most recent first; empty dock positions show them. */
    val recentApps: List<String> = emptyList(),
    /** Whether empty dock positions show recently opened apps. */
    val dockRecents: Boolean = true,
    /** The glass behind the dock; without it the icons float on the wallpaper. */
    val dockBackground: Boolean = true,
    /** What the dock, folders, news and All apps are made of. */
    val glassStyle: GlassStyle = GlassStyle.FROSTED,
    /** In dark mode, the dock's and folders' glass is darker, with a hint of the wallpaper's palette. */
    val glassAccent: Boolean = false,
    /** How the dock appears on the cover screen; the inner screen always shows it. */
    val dockMode: DockMode = DockMode.SHOWN,
    /** The cover screen has its own Home layout instead of mirroring the inner screen's. */
    val separateCover: Boolean = false,
    /** Whether the Home fields above hold the cover's own layout rather than the inner screen's. */
    val showingCover: Boolean = false,
    /**
     * The layout not shown: the inner screen's while [showingCover], else the cover's own one,
     * kept even while mirroring so switching back restores it. Its dock is not used.
     */
    val otherLayout: HomeLayout? = null,
    val loading: Boolean = true,
    val error: String? = null,
) {
    val order: List<String> get() = homeSlots.filterNotNull()
    val widgets: List<Int> get() = layout.widgets
    /** The layout on screen now. */
    val layout: HomeLayout get() = HomeLayout(homeSlots, dock, widgetPlacements, folders, widgetRestores, leadingSlots, homeRows, homeColumns, leftSlots)
    val homePages get() = layout.pageCount
    /** Folders in the dock, shared by both screens like the dock itself. */
    val dockFolderIds: Set<String> get() = dock.filterNotNull().filterTo(mutableSetOf(), ::isReservedFolderId)
    val innerLayout: HomeLayout get() = if (!showingCover) layout else otherLayout!!.let { inner ->
        inner.copy(dock = dock, folders = inner.folders.filterNot { it.id in dockFolderIds } + folders.filter { it.id in dockFolderIds })
    }
    /** The cover's own layout, when it has one, without the dock's folders (they belong to the dock). */
    val coverLayout: HomeLayout? get() = (if (showingCover) layout else otherLayout?.copy(dock = dock))
        ?.let { cover -> cover.copy(folders = cover.folders.filterNot { it.id in dockFolderIds }) }
    /** The layout [cover] or the inner screen shows. */
    fun layoutFor(cover: Boolean): HomeLayout = if (cover && separateCover) coverLayout ?: layout else innerLayout
    /** These fields showing [next], keeping the shared dock. */
    fun showing(next: HomeLayout) = copy(homeSlots = next.slots, leadingSlots = next.leadingSlots, leftSlots = next.leftSlots,
        widgetPlacements = next.widgetPlacements, folders = next.folders, widgetRestores = next.widgetRestores,
        homeRows = next.rows, homeColumns = next.columns)
}

class LauncherModel(application: Application) : AndroidViewModel(application) {
    private data class RefreshedApps(val entries: List<AppEntry>, val profiles: List<AppProfile>,
        val authoritativeProfiles: Set<Long>, val removedProfiles: Set<Long>, val knownBefore: Set<String>)
    private data class UndoImportSettings(val compact: LayoutPreset, val expanded: LayoutPreset, val labels: Boolean,
        val googleSearch: Boolean, val verticalStatus: Boolean)
    private val prefs = application.getSharedPreferences("launcher", 0)
    private val launcherApps = application.getSystemService(LauncherApps::class.java)
    private val userManager = application.getSystemService(UserManager::class.java)
    private val appCatalogPrefs = application.getSharedPreferences("app_catalog", 0)
    private val legacyRaw = prefs.getString("state", null)
    private val sourceSchema = runCatching { JSONObject(legacyRaw ?: "{}").optInt("schema", 1) }.getOrDefault(1)
    private var needsMigration = sourceSchema < 2
    private var statePayloadInvalid = false
    private val mutable = MutableStateFlow(load())
    val state = mutable.asStateFlow()
    private var undoLayout: Pair<HomeLayout, HomeLayout>? = null
    private var undoImportSettings: UndoImportSettings? = null
    private var refreshing = false
    private var refreshPending = false
    private val invalidatedPackages = mutableSetOf<Pair<Long, String>>()
    private val removedPackages = mutableSetOf<Pair<Long, String>>()
    private val unavailablePackages = mutableSetOf<Pair<Long, String>>()
    // Accessed only in the serialized IO refresh. Returning Home reuses existing bitmaps.
    private val iconCache = mutableMapOf<String, AppEntry>()
    private var darkAppearance = false
    private var iconConfiguration = ""
    internal var completedRefreshes = 0
        private set
    private val callback = object : LauncherApps.Callback() {
        override fun onPackageAdded(packageName: String, user: UserHandle) = refresh(packageName, user)
        override fun onPackageRemoved(packageName: String, user: UserHandle) {
            removedPackages += userManager.getSerialNumberForUser(user) to packageName
            refresh(packageName, user)
        }
        override fun onPackageChanged(packageName: String, user: UserHandle) = refresh(packageName, user)
        override fun onPackagesAvailable(packages: Array<out String>, user: android.os.UserHandle, replacing: Boolean) {
            packages.forEach {
                val key = userManager.getSerialNumberForUser(user) to it
                invalidatedPackages += key; unavailablePackages -= key
            }; refresh()
        }
        override fun onPackagesUnavailable(packages: Array<out String>, user: android.os.UserHandle, replacing: Boolean) {
            // A package update temporarily hides activities; don't erase its pins or dock slot.
            packages.forEach {
                val key = userManager.getSerialNumberForUser(user) to it
                invalidatedPackages += key; unavailablePackages += key
            }; refresh()
        }
    }

    init { launcherApps.registerCallback(callback); refresh() }

    fun refresh(invalidatedPackage: String? = null, user: UserHandle = Process.myUserHandle()) {
        invalidatedPackage?.let { invalidatedPackages += userManager.getSerialNumberForUser(user) to it }
        if (refreshing) { refreshPending = true; return }
        refreshing = true
        val invalidated = invalidatedPackages.toSet()
        val removed = removedPackages.toSet()
        val temporarilyUnavailable = unavailablePackages.toSet()
        invalidatedPackages.clear()
        removedPackages.clear()
        val resources = getApplication<Application>().resources
        val iconPackName = mutable.value.iconPack
        val iconOverrides = mutable.value.iconOverrides
        val iconLook = mutable.value.let { state ->
            val style = if (state.iconStyleWhenDark && !darkAppearance) IconStyle.ORIGINAL else state.iconStyle
            // The tint is part of the configuration below, so a new wallpaper palette redraws the icons.
            IconLook(state.iconShape, style, if (style == IconStyle.TINTED) IconTint.system(resources, darkAppearance) else IconTint.FIXED)
        }
        val configuration = resources.configuration.let { "${it.densityDpi}|${it.locales.toLanguageTags()}|${it.uiMode}" } + "|" + iconLook
        viewModelScope.launch {
            try {
                val apps = withContext(Dispatchers.IO) {
                    // A chosen pack that was updated or removed redraws every icon, like a changed configuration.
                    val iconPack = iconPackName?.let { IconPacks.load(getApplication(), it) }
                    val iconKey = configuration + "|" + (iconPack?.stamp ?: "")
                    if (iconKey != iconConfiguration) { iconCache.clear(); iconConfiguration = iconKey }
                    iconCache.keys.removeAll { key -> parseProfileAppId(key)?.let { identity ->
                        val serial = identity.userSerial ?: userManager.getSerialNumberForUser(Process.myUserHandle())
                        serial to (ComponentName.unflattenFromString(identity.component)?.packageName ?: "") in invalidated
                    } == true }
                    val collator = Collator.getInstance()
                    val application = getApplication<Application>()
                    val personal = Process.myUserHandle()
                    val personalSerial = userManager.getSerialNumberForUser(personal)
                    val associatedSerials = userManager.userProfiles.mapTo(mutableSetOf(), userManager::getSerialNumberForUser)
                    val handles = launcherApps.profiles
                        .filter { profile ->
                            val serial = userManager.getSerialNumberForUser(profile)
                            serial in associatedSerials && (serial == personalSerial ||
                                isSupportedWorkProfile(launcherApps, profile) || isCloneProfile(launcherApps, profile))
                        }
                        .distinctBy(userManager::getSerialNumberForUser)
                    val profiles = handles.map { profile ->
                        val serial = userManager.getSerialNumberForUser(profile)
                        val isPersonal = serial == personalSerial
                        val clone = !isPersonal && isCloneProfile(launcherApps, profile)
                        val quiet = !isPersonal && runCatching { userManager.isQuietModeEnabled(profile) }.getOrDefault(false)
                        val unlocked = runCatching { userManager.isUserUnlocked(profile) }.getOrDefault(isPersonal)
                        AppProfile(serial, when { isPersonal -> "Personal"; clone -> "Clone"; else -> "Work" }, isPersonal,
                            !isPersonal && !clone, quiet, unlocked, !quiet && unlocked, isClone = clone)
                    }
                    val cachedBeforeProfiles = loadCachedApps().filterNot { entry -> entry.userSerial to entry.packageName in removed }
                    val removedProfileSerials = removedAssociatedProfileSerials(
                        cachedBeforeProfiles.filter(AppEntry::inOtherProfile).mapTo(mutableSetOf(), AppEntry::userSerial), associatedSerials)
                    val cached = cachedBeforeProfiles.filterNot { it.inOtherProfile && it.userSerial in removedProfileSerials }
                    val authoritativeProfiles = mutableSetOf<Long>()
                    authoritativeProfiles += removedProfileSerials
                    val live = handles.flatMap { profile ->
                        val serial = userManager.getSerialNumberForUser(profile)
                        val descriptor = profiles.first { it.userSerial == serial }
                        val activityList = if (descriptor.available) runCatching { launcherApps.getActivityList(null, profile) }.getOrNull() else null
                        if (activityList == null) emptyList() else activityList.also { authoritativeProfiles += serial }.mapNotNull { info ->
                            if (info.componentName.packageName == application.packageName) return@mapNotNull null
                            val component = info.componentName
                            val id = profileAppId(component.flattenToString(), serial, personalSerial)
                            val label = info.label.toString()
                            iconCache[id]?.takeIf { it.label == label && it.available } ?: run {
                                val icon = iconOverrides[id]?.let { choice -> runCatching { chosenIcon(application, choice, profile) }.getOrNull() }
                                    ?: iconPack?.let { pack -> runCatching { packIcon(application, pack, info, profile) }.getOrNull() }
                                    ?: appIcon(application, info, profile, iconLook)
                                val appInfo = info.applicationInfo
                                val category = appCategory(component.packageName, label, appInfo.category,
                                    appInfo.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM != 0)
                                AppEntry(id, label, icon, component, profile, serial, descriptor.label,
                                    descriptor.isWork, available = true, category = category, isClone = descriptor.isClone).also { iconCache[id] = it }
                            }
                        }
                    }
                    val liveIds = live.mapTo(mutableSetOf(), AppEntry::id)
                    val profileBySerial = profiles.associateBy(AppProfile::userSerial)
                    val unavailable = cached.filter { it.id !in liveIds }.mapNotNull { cachedEntry ->
                        val profile = profileBySerial[cachedEntry.userSerial]
                        val key = cachedEntry.userSerial to cachedEntry.packageName
                        // A successful profile query is authoritative except while Android explicitly
                        // reports a package unavailable (for example during an update).
                        if (cachedEntry.userSerial in authoritativeProfiles && key !in temporarilyUnavailable) null
                        else cachedEntry.copy(user = profile?.let { p -> handles.firstOrNull { userManager.getSerialNumberForUser(it) == p.userSerial } } ?: personal,
                            profileLabel = profile?.label ?: cachedEntry.profileLabel, available = false)
                    }
                    val entries = (live + unavailable).distinctBy(AppEntry::id)
                        .sortedWith { a, b -> collator.compare(a.label, b.label) }
                    saveCachedApps(entries)
                    iconCache.keys.retainAll(entries.map { it.id }.toSet())
                    RefreshedApps(entries, (profiles + unavailable.map { AppProfile(it.userSerial, it.profileLabel, false, !it.isClone,
                        quiet = true, unlocked = false, available = false, isClone = it.isClone) }).distinctBy(AppProfile::userSerial),
                        authoritativeProfiles.toSet(), removedProfileSerials, cachedBeforeProfiles.mapTo(mutableSetOf(), AppEntry::id))
                }
                mutable.update { old ->
                    val entries = apps.entries
                    val profiles = apps.profiles
                    val dock = if (!prefs.getBoolean("initialized", false)) initialDock(entries) else old.dock
                    val installed = entries.map { it.id }
                    val legacyPins = if (needsMigration) migrateHomePins(old.order, installed, suggestedPins(entries, dock))
                        else old.homeSlots
                    val pins = if (sourceSchema < 6 && needsMigration) migrateSchema5Apps(legacyPins) else legacyPins
                    val availableIds = entries.mapTo(mutableSetOf(), AppEntry::id)
                    val authoritative = apps.authoritativeProfiles
                    val personalSerial = userManager.getSerialNumberForUser(Process.myUserHandle())
                    // An app that swapped its launch activity (e.g. to change its icon) keeps its places.
                    val renamed = renamedActivityIds(pins.filterNotNull() + old.leadingSlots.filterNotNull() + old.leftSlots.filterNotNull() +
                        dock.filterNotNull() + old.folders.flatMap { it.appIds }, entries.map(AppEntry::id), personalSerial)
                    fun follow(id: String?) = id?.let { renamed[it] ?: it }
                    val followedPins = pins.map(::follow)
                    val followedLeading = old.leadingSlots.map(::follow)
                    val followedLeft = old.leftSlots.map(::follow)
                    val followedDock = dock.map(::follow)
                    val followedFolders = old.folders.map { folder -> folder.copy(appIds = folder.appIds.map { renamed[it] ?: it }) }
                    val removedIds = removedAppIds(followedPins.filterNotNull() + followedLeading.filterNotNull() + followedLeft.filterNotNull() +
                        followedDock.filterNotNull() + followedFolders.flatMap { it.appIds }, availableIds,
                        authoritative, temporarilyUnavailable, removed, personalSerial,
                        apps.removedProfiles)
                    val validPins = followedPins.map { it?.takeUnless(removedIds::contains) }
                    val validDock = followedDock.map { it?.takeUnless(removedIds::contains) }
                    val reconciledHome = reconcileFolders(HomeLayout(validPins, validDock, old.widgetPlacements, followedFolders,
                        old.widgetRestores, followedLeading, old.homeRows, old.homeColumns, followedLeft), removedIds)
                    // With apps on Home, a newly installed app joins the end of the last page. Apps
                    // already known stay where the user left them, including off Home.
                    val known = apps.knownBefore + old.apps.map(AppEntry::id) + renamed.values
                    val installedNow = if (!old.appsOnHome || known.isEmpty()) emptyList()
                        else entries.filter { it.available && it.id !in known }.map(AppEntry::id)
                    val reconciled = if (installedNow.isEmpty()) reconciledHome
                        else appendHomeApps(reconciledHome, installedNow, onNewPage = false)
                    // The layout not on screen loses removed apps too, and gains new ones when it is in use.
                    val other = old.otherLayout?.let { stored ->
                        val followed = stored.copy(slots = stored.slots.map(::follow), leftSlots = stored.leftSlots.map(::follow),
                            folders = stored.folders.map { folder -> folder.copy(appIds = folder.appIds.map { renamed[it] ?: it }) })
                        val cleaned = reconcileFolders(followed.copy(slots = followed.slots.map { it?.takeUnless(removedIds::contains) }),
                            removedIds).copy(dock = reconciled.dock)
                        if (installedNow.isEmpty() || !old.separateCover) cleaned
                            else appendHomeApps(cleaned, installedNow, onNewPage = false)
                    }
                    old.copy(apps = entries, profiles = profiles, homeSlots = reconciled.slots, leadingSlots = reconciled.leadingSlots, leftSlots = reconciled.leftSlots,
                        dock = reconciled.dock, folders = reconciled.folders, otherLayout = other,
                        homeAddedApps = (old.homeAddedApps.map { renamed[it] ?: it } + installedNow).toSet() - removedIds,
                        canUndoEdit = old.canUndoEdit && old.layout == reconciled, loading = false,
                        error = if (statePayloadInvalid) old.error else null)
                }
                if (needsMigration && legacyRaw != null && !prefs.contains("state_v1_backup"))
                    prefs.edit().putString("state_v1_backup", legacyRaw).apply()
                needsMigration = false
                persist()
                completedRefreshes++
            } catch (_: Exception) {
                mutable.update { it.copy(loading = false, error = getApplication<Application>().getString(R.string.apps_load_failed)) }
            } finally {
                refreshing = false
                if (refreshPending) { refreshPending = false; refresh() }
            }
        }
    }

    private fun loadCachedApps(): List<AppEntry> = runCatching {
        val application = getApplication<Application>()
        val personal = Process.myUserHandle()
        val array = JSONArray(appCatalogPrefs.getString("apps", "[]"))
        List(array.length()) { index ->
            val item = array.getJSONObject(index)
            val id = item.getString("id")
            val identity = parseProfileAppId(id) ?: error("Invalid cached app identity")
            val component = ComponentName.unflattenFromString(identity.component) ?: error("Invalid cached component")
            val serial = item.getLong("serial").takeIf { it >= 0 } ?: error("Invalid cached profile")
            val user = userManager.getUserForSerialNumber(serial) ?: personal
            val isClone = item.optBoolean("clone", false)
            val isWork = !isClone && item.optBoolean("work", identity.userSerial != null)
            val baseIcon = application.packageManager.defaultActivityIcon
            val icon = runCatching { application.packageManager.getUserBadgedIcon(baseIcon, user) }.getOrDefault(baseIcon)
            AppEntry(id, item.getString("label"), launcherIcon(icon), component, user, serial,
                item.optString("profile", if (isWork) "Work" else "Personal"), isWork, available = false, isClone = isClone)
        }
    }.getOrDefault(emptyList())

    private fun saveCachedApps(apps: List<AppEntry>) {
        val array = JSONArray().also { result -> apps.forEach { app -> result.put(JSONObject()
            .put("id", app.id).put("label", app.label).put("serial", app.userSerial)
            .put("profile", app.profileLabel).put("work", app.isWork).put("clone", app.isClone)) } }
        appCatalogPrefs.edit().putString("apps", array.toString()).apply()
    }

    private fun initialDock(apps: List<AppEntry>): List<String?> {
        val packages = listOf(
            listOf("com.samsung.android.dialer", "com.google.android.dialer"),
            listOf("com.android.chrome", "com.sec.android.app.sbrowser"),
            listOf("com.google.android.apps.messaging", "com.samsung.android.messaging"),
            listOf("com.spotify.music", "com.google.android.apps.youtube.music"),
        )
        return packages.map { choices -> choices.firstNotNullOfOrNull { pkg -> apps.firstOrNull { !it.inOtherProfile && it.packageName == pkg }?.id } }
    }

    private fun suggestedPins(apps: List<AppEntry>, dock: List<String?>): List<String> {
        val groups = listOf(
            listOf("com.samsung.android.calendar", "com.google.android.calendar"),
            listOf("com.sec.android.app.camera", "com.android.camera2", "com.google.android.GoogleCamera"),
            listOf("com.sec.android.gallery3d", "com.google.android.apps.photos"),
            listOf("com.sec.android.app.clockpackage", "com.google.android.deskclock"),
            listOf("com.google.android.gm", "com.samsung.android.email.provider"),
            listOf("com.google.android.apps.maps"),
            listOf("com.samsung.android.app.notes", "com.google.android.keep"),
            listOf("com.sec.android.app.myfiles", "com.google.android.documentsui"),
            listOf("com.android.settings"),
            listOf("com.sec.android.app.popupcalculator", "com.google.android.calculator"),
            listOf("com.android.vending"), listOf("com.google.android.youtube"),
            listOf("com.samsung.android.app.contacts", "com.google.android.contacts"),
            listOf("com.google.android.apps.docs"), listOf("com.google.android.apps.walletnfcrel"),
            listOf("com.sec.android.app.shealth"),
        )
        return groups.mapNotNull { choices -> choices.firstNotNullOfOrNull { pkg ->
            apps.firstOrNull { !it.inOtherProfile && it.packageName == pkg && it.id !in dock }?.id
        } }.distinct()
    }

    fun setPinned(id: String, pinned: Boolean) {
        if (statePayloadInvalid) return
        if (mutable.value.folders.any { id in it.appIds }) return
        mutable.update { old ->
            val enable = pinned && old.apps.any { it.id == id }
            old.copy(homeSlots = if (enable && (id in old.leadingSlots || id in old.leftSlots)) old.homeSlots else pinHomeApp(old.homeSlots, id,
                enable, old.layout.unavailableCells().filterTo(mutableSetOf()) { it >= 0 }),
                leadingSlots = if (enable) old.leadingSlots else old.leadingSlots.map { it?.takeUnless(id::equals) },
                leftSlots = if (enable) old.leftSlots else old.leftSlots.map { it?.takeUnless(id::equals) },
                canUndoEdit = false)
        }
        persist()
    }

    fun turnOnWork(userSerial: Long): Boolean = runCatching {
        val user = userManager.getUserForSerialNumber(userSerial) ?: return false
        if (userManager.getSerialNumberForUser(Process.myUserHandle()) == userSerial || user !in launcherApps.profiles) return false
        userManager.requestQuietModeEnabled(false, user).also { refresh() }
    }.getOrDefault(false)

    fun setDock(slot: Int, id: String?) {
        if (statePayloadInvalid) return
        if (slot !in mutable.value.dock.indices) return
        if (id != null && (isReservedFolderId(id) || mutable.value.folders.any { id in it.appIds })) return
        if (mutable.value.dock[slot]?.let(::isReservedFolderId) == true) return
        mutable.update { old -> old.copy(canUndoEdit = false,
            homeSlots = if (id == null) old.homeSlots else old.homeSlots.map { it?.takeUnless(id::equals) }.dropLastWhile { it == null },
            leadingSlots = if (id == null) old.leadingSlots else old.leadingSlots.map { it?.takeUnless(id::equals) },
            leftSlots = if (id == null) old.leftSlots else old.leftSlots.map { it?.takeUnless(id::equals) },
            dock = old.dock.mapIndexed { index, value ->
                when { index == slot -> id; value == id && id != null -> null; else -> value }
            }) }
        persist()
    }

    fun setDockSlots(count: Int) = commitLayout(resizeDock(mutable.value.layout, count))
    fun setHomeRows(rows: Int) = commitLayout(resizeHomeRows(mutable.value.layout, rows))

    fun move(id: String, offset: Int) {
        val old = mutable.value
        val from = old.layout.indexOfShortcut(id) ?: return
        val page = homeCellPage(from)
        val target = if (page == -1) homeCellIndex(-1,
            (homeCellLocal(from) + offset).coerceIn(0, HOME_CELLS - 1))
        else (from + offset).coerceIn(0, old.homeSlots.lastIndex)
        applyDrop(id, DropTarget.Home(target))
    }

    fun applyDrop(id: String, target: DropTarget): Boolean {
        val old = mutable.value
        val folder = old.layout.folder(id)
        if (old.apps.none { it.id == id } && folder == null) return false
        if (target is DropTarget.Folder) return folder == null && addAppToFolder(target.id, id)
        if (folder != null && target !is DropTarget.Home && target !is DropTarget.Dock) return false
        return commitLayout(dropApp(old.layout, id, target))
    }

    fun createFolder(firstAppId: String, secondAppId: String, targetIndex: Int, title: String = getApplication<Application>().getString(R.string.folder_default)): String? {
        val installed = mutable.value.apps.mapTo(mutableSetOf(), AppEntry::id)
        if (firstAppId !in installed || secondAppId !in installed) return null
        val id = newFolderId()
        return id.takeIf { commitLayout(media.whitewhale.iduo.createFolder(mutable.value.layout, FolderEntry(id, title, emptyList()),
            firstAppId, secondAppId, targetIndex)) }
    }
    /** False when the folder has no room on its page to grow. */
    fun setFolderLarge(folderId: String, large: Boolean) = commitLayout(media.whitewhale.iduo.setFolderLarge(mutable.value.layout, folderId, large))
    fun renameFolder(folderId: String, title: String) = commitLayout(media.whitewhale.iduo.renameFolder(mutable.value.layout, folderId, title))
    fun addAppToFolder(folderId: String, appId: String, index: Int? = null): Boolean {
        if (mutable.value.apps.none { it.id == appId }) return false
        return commitLayout(media.whitewhale.iduo.addAppToFolder(mutable.value.layout, folderId, appId, index))
    }
    fun removeAppFromFolder(folderId: String, appId: String, target: DropTarget) =
        commitLayout(media.whitewhale.iduo.removeAppFromFolder(mutable.value.layout, folderId, appId, target))
    fun setFolderApps(folderId: String, appIds: List<String>): Boolean {
        val known = mutable.value.apps.mapTo(HashSet()) { it.id }
        return commitLayout(media.whitewhale.iduo.setFolderApps(mutable.value.layout, folderId, appIds.filter(known::contains)))
    }
    /** Puts the chosen apps on Home from the empty cell [from], adding pages when they outgrow its page. */
    fun addAppsToHome(ids: List<String>, from: Int): Boolean {
        val known = mutable.value.apps.mapTo(HashSet()) { it.id }
        return commitLayout(addHomeAppsAt(mutable.value.layout, ids.filter(known::contains), from))
    }
    fun disbandFolder(folderId: String) = commitLayout(media.whitewhale.iduo.disbandFolder(mutable.value.layout, folderId))
    fun moveFolderApp(folderId: String, appId: String, index: Int) =
        commitLayout(media.whitewhale.iduo.moveFolderApp(mutable.value.layout, folderId, appId, index))
    fun folder(id: String) = mutable.value.layout.folder(id)

    fun applyImportedLayout(preview: LayoutImportPreview): Boolean {
        val changed = onInnerLayout { applyImportedInnerLayout(preview) }
        // A backup with the cover's own layout brings it back too; an older one leaves the cover as it is.
        val cover = preview.cover ?: return changed
        if (mutable.value.showingCover) swapLayouts()
        mutable.update { it.copy(otherLayout = cover.copy(dock = it.dock), separateCover = preview.separateCover) }
        showDisplay(onCover)
        persist()
        return true
    }

    /** Runs [block] with the inner screen's layout in the Home fields, then shows the cover's again if it was. */
    private fun <T> onInnerLayout(block: () -> T): T {
        val wasCover = mutable.value.showingCover
        if (wasCover) swapLayouts()
        try { return block() } finally { if (wasCover && mutable.value.separateCover && !mutable.value.showingCover) swapLayouts() }
    }

    private fun applyImportedInnerLayout(preview: LayoutImportPreview): Boolean {
        if (statePayloadInvalid) return false
        val old = mutable.value
        if (old.layout == preview.layout && old.compact == preview.compact && old.expanded == preview.expanded &&
            old.labels == preview.labels && old.googleSearch == preview.googleSearch && old.verticalStatus == preview.verticalStatus) return false
        undoLayout = old.layout to preview.layout
        undoImportSettings = UndoImportSettings(old.compact, old.expanded, old.labels, old.googleSearch, old.verticalStatus)
        mutable.value = old.copy(homeSlots = preview.layout.slots, leadingSlots = preview.layout.leadingSlots, leftSlots = preview.layout.leftSlots, dock = preview.layout.dock, homeRows = preview.layout.rows, homeColumns = preview.layout.columns,
            widgetPlacements = preview.layout.widgetPlacements, folders = preview.layout.folders,
            widgetRestores = preview.layout.widgetRestores, compact = preview.compact, expanded = preview.expanded,
            labels = preview.labels, googleSearch = preview.googleSearch, verticalStatus = preview.verticalStatus,
            editRevision = old.editRevision + 1, canUndoEdit = true)
        persist()
        return true
    }

    fun moveWidget(from: Int, to: Int): Boolean {
        val target = mutable.value.layout.placement(to) ?: return false
        return moveWidgetTo(from, target.page * HOME_CELLS + target.row * GRID_COLUMNS + target.column)
    }
    fun moveWidgetTo(slot: Int, index: Int) = commitLayout(moveWidget(mutable.value.layout, slot, index))
    fun setWidgetFootprint(slot: Int, footprint: WidgetFootprint) = commitLayout(setWidgetFootprint(mutable.value.layout, slot, footprint))
    fun placeWidget(placement: WidgetPlacement) = commitLayout(placeWidget(mutable.value.layout, placement))
    fun placement(slot: Int) = mutable.value.layout.placement(slot)
    fun nextWidgetSlot() = (mutable.value.widgetPlacements.maxOfOrNull { it.slot } ?: -1) + 1
    fun removePlacement(source: DropTarget) = commitLayout(removePlacement(mutable.value.layout, source))
    private fun commitLayout(proposed: HomeLayout): Boolean {
        if (statePayloadInvalid) return false
        val old = mutable.value
        // Whatever changed, a large folder that lost its room becomes small rather than overlap.
        val next = fitLargeFolders(proposed)
        if (old.layout == next) return false
        undoLayout = old.layout to next
        undoImportSettings = null
        mutable.value = old.copy(homeSlots = next.slots, leadingSlots = next.leadingSlots, leftSlots = next.leftSlots, dock = next.dock, homeRows = next.rows, homeColumns = next.columns,
            widgetPlacements = next.widgetPlacements, folders = next.folders,
            widgetRestores = next.widgetRestores,
            editRevision = old.editRevision + 1, canUndoEdit = true)
        persist()
        return true
    }

    fun undoEdit(): Boolean {
        val (before, after) = undoLayout ?: return false
        val old = mutable.value
        if (!old.canUndoEdit || old.layout != after) return false
        val installed = (old.apps.map { it.id } + before.folders.map { it.id }).toSet()
        val settings = undoImportSettings
        mutable.value = old.copy(homeSlots = reconcileHomeSlots(before.slots, installed),
            leadingSlots = before.leadingSlots.map { it?.takeIf(installed::contains) },
            leftSlots = before.leftSlots.map { it?.takeIf(installed::contains) },
            dock = before.dock.map { it?.takeIf(installed::contains) }, widgetPlacements = before.widgetPlacements, folders = before.folders, homeRows = before.rows, homeColumns = before.columns,
            widgetRestores = before.widgetRestores, compact = settings?.compact ?: old.compact,
            expanded = settings?.expanded ?: old.expanded, labels = settings?.labels ?: old.labels,
            googleSearch = settings?.googleSearch ?: old.googleSearch, verticalStatus = settings?.verticalStatus ?: old.verticalStatus,
            canUndoEdit = false,
            editRevision = old.editRevision + 1)
        undoLayout = null
        undoImportSettings = null
        persist()
        return true
    }
    fun setLabels(value: Boolean) { if (statePayloadInvalid) return; undoLayout = null; undoImportSettings = null; mutable.update { it.copy(labels = value, canUndoEdit = false) }; persist() }
    /** A device-local look setting, like the dock's appearance. */
    fun setCoverStatusAtTop(value: Boolean) {
        if (statePayloadInvalid) return
        mutable.update { it.copy(coverStatusAtTop = value) }; persist()
    }
    fun setVerticalStatus(value: Boolean) { if (statePayloadInvalid) return; undoLayout = null; undoImportSettings = null; mutable.update { it.copy(verticalStatus = value, canUndoEdit = false) }; persist() }
    /** A device-local look setting, so it is not part of layout backups or layout undo. */
    fun setFolderTransparency(value: Float) {
        if (statePayloadInvalid) return
        mutable.update { it.copy(folderTransparency = value.coerceIn(0f, MAX_FOLDER_TRANSPARENCY)) }; persist()
    }
    /** A device-local look setting, like folder transparency. */
    fun setFolderShape(value: HomeShape) {
        if (statePayloadInvalid) return
        mutable.update { it.copy(folderShape = value) }; persist()
    }
    /** Device-local look settings that redraw every app icon. */
    fun setIconLook(shape: HomeShape = mutable.value.iconShape, style: IconStyle = mutable.value.iconStyle,
        whenDark: Boolean = mutable.value.iconStyleWhenDark) {
        val old = mutable.value
        if (statePayloadInvalid || (old.iconShape == shape && old.iconStyle == style && old.iconStyleWhenDark == whenDark)) return
        mutable.update { it.copy(iconShape = shape, iconStyle = style, iconStyleWhenDark = whenDark) }; persist(); refresh()
    }
    /** Whether iDuo is dark now, which a dark-only icon style and the tinted style's colours follow. */
    fun setDarkAppearance(dark: Boolean) {
        if (darkAppearance == dark) return
        darkAppearance = dark
        val state = mutable.value
        if (state.iconStyle != IconStyle.ORIGINAL && (state.iconStyleWhenDark || state.iconStyle == IconStyle.TINTED)) refresh()
    }
    /** A device-local view setting, like folder transparency. */
    fun setLibraryFolders(value: Boolean) {
        if (statePayloadInvalid) return
        mutable.update { it.copy(libraryFolders = value) }; persist()
    }
    fun setLibraryGrid(value: Boolean) {
        if (statePayloadInvalid) return
        mutable.update { it.copy(libraryGrid = value) }; persist()
    }
    /** A device-local view setting, like the All apps view. */
    fun setLeftPage(value: LeftPage) {
        if (statePayloadInvalid) return
        mutable.update { it.copy(leftPage = value) }; persist()
    }
    /** A device-local gesture setting. */
    fun setDoubleTapLock(value: Boolean) {
        if (statePayloadInvalid) return
        mutable.update { it.copy(doubleTapLock = value) }; persist()
    }
    fun setSwipeDownShade(value: Boolean) {
        if (statePayloadInvalid) return
        mutable.update { it.copy(swipeDownShade = value) }; persist()
    }
    /** Remembers [appId] as the most recently opened app. A device-local record, like the views. */
    fun noteLaunch(appId: String) {
        if (statePayloadInvalid) return
        mutable.update { it.copy(recentApps = (listOf(appId) + it.recentApps.filterNot(appId::equals)).take(MAX_RECENT_APPS)) }
        persist()
    }
    fun setGlassStyle(value: GlassStyle) {
        if (statePayloadInvalid) return
        mutable.update { it.copy(glassStyle = value) }; persist()
    }
    fun setGlassAccent(value: Boolean) {
        if (statePayloadInvalid) return
        mutable.update { it.copy(glassAccent = value) }; persist()
    }
    fun setDockBackground(value: Boolean) {
        if (statePayloadInvalid) return
        mutable.update { it.copy(dockBackground = value) }; persist()
    }
    fun setDockRecents(value: Boolean) {
        if (statePayloadInvalid) return
        mutable.update { it.copy(dockRecents = value) }; persist()
    }
    fun setSwipeUpSearch(value: Boolean) {
        if (statePayloadInvalid) return
        mutable.update { it.copy(swipeUpSearch = value) }; persist()
    }
    /**
     * Puts every app that is not yet on Home onto new pages after the last one, alphabetically,
     * and hides All apps. Turning it off takes the apps it added off Home again, except those
     * since moved into a folder or the dock.
     */
    fun setAppsOnHome(value: Boolean) {
        if (statePayloadInvalid || value == mutable.value.appsOnHome) return
        val separate = mutable.value.separateCover
        val otherIsCover = !mutable.value.showingCover
        if (value) {
            val ids = mutable.value.apps.filter { it.available }.map(AppEntry::id)
            fun placed(layout: HomeLayout) = (layout.slots + layout.leadingSlots + layout.leftSlots + layout.dock).filterNotNull().toSet() +
                layout.folders.flatMap { it.appIds }
            val added = ids.filter { it !in placed(mutable.value.layout) }.toMutableSet()
            if (separate) mutable.value.layoutFor(cover = otherIsCover).let { other -> added += ids.filter { it !in placed(other) } }
            mutable.update { it.copy(appsOnHome = true, homeAddedApps = added) }; persist()
            if (separate) updateLayoutFor(otherIsCover) { appendHomeApps(it, ids, onNewPage = true) }
            commitLayout(appendHomeApps(mutable.value.layout, ids, onNewPage = true))
        } else {
            val added = mutable.value.homeAddedApps
            mutable.update { it.copy(appsOnHome = false, homeAddedApps = emptySet()) }; persist()
            if (separate) updateLayoutFor(otherIsCover) { removeHomeApps(it, added) }
            commitLayout(removeHomeApps(mutable.value.layout, added))
        }
    }
    fun setDockMode(value: DockMode) {
        if (statePayloadInvalid) return
        mutable.update { it.copy(dockMode = value) }
        // Five columns need the dock's room, so an always-shown dock takes the cover back to four.
        if (value == DockMode.SHOWN) setCoverColumns(DEFAULT_HOME_COLUMNS)
        persist()
    }

    /** Whether the activity is on the cover screen; the Home fields follow it when the cover has its own layout. */
    private var onCover = false

    /** Shows the Home layout for the cover or the inner screen. */
    fun showDisplay(cover: Boolean) {
        onCover = cover
        val old = mutable.value
        if (statePayloadInvalid || (cover && old.separateCover) == old.showingCover) return
        swapLayouts()
    }

    private fun swapLayouts() {
        val old = mutable.value
        val next = old.otherLayout ?: return
        undoLayout = null; undoImportSettings = null
        // The dock and its folders stay with the screen being shown.
        val dockFolders = old.folders.filter { it.id in old.dockFolderIds }
        val shown = next.copy(folders = next.folders.filterNot { it.id in old.dockFolderIds } + dockFolders)
        mutable.value = old.showing(shown).copy(otherLayout = old.layout.copy(folders = old.folders.filterNot { it.id in old.dockFolderIds }),
            showingCover = !old.showingCover, canUndoEdit = false, editRevision = old.editRevision + 1)
    }

    /**
     * Gives the cover its own layout or mirrors the inner screen's again. The first own layout is
     * a copy of the inner screen's; turning mirroring back on keeps it for next time.
     */
    fun setSeparateCover(value: Boolean) {
        if (statePayloadInvalid || value == mutable.value.separateCover) return
        if (value) {
            if (mutable.value.coverLayout == null) {
                val inner = mutable.value.innerLayout
                mutable.update { state -> state.copy(otherLayout = coverLayoutFrom(inner, ::widgetRestoreFor)
                    .let { cover -> cover.copy(folders = cover.folders.filterNot { it.id in state.dockFolderIds }) }) }
            }
            mutable.update { it.copy(separateCover = true) }
            showDisplay(onCover)
        } else {
            if (mutable.value.showingCover) swapLayouts()
            mutable.update { it.copy(separateCover = false) }
        }
        persist()
    }

    /** Describes a bound Android widget so the cover's copy can reconnect the same provider. */
    private fun widgetRestoreFor(placement: WidgetPlacement): WidgetRestore? = runCatching {
        val application = getApplication<Application>()
        val info = android.appwidget.AppWidgetManager.getInstance(application).getAppWidgetInfo(placement.id) ?: return null
        val serial = userManager.getSerialNumberForUser(info.profile)
        val work = serial != userManager.getSerialNumberForUser(Process.myUserHandle())
        WidgetRestore(placement.slot, info.provider.flattenToString(), serial,
            info.loadLabel(application.packageManager).takeIf { it.isNotBlank() } ?: info.provider.shortClassName,
            if (work) "Work" else "Personal", work)
    }.getOrNull()

    /** Replaces the layout [cover] or the inner screen shows with [transform]'s result. */
    private fun updateLayoutFor(cover: Boolean, transform: (HomeLayout) -> HomeLayout) {
        val old = mutable.value
        val separate = cover && old.separateCover
        if (separate == old.showingCover || old.otherLayout == null) { commitLayout(transform(old.layout)); return }
        mutable.value = old.copy(otherLayout = transform(old.otherLayout.copy(dock = old.dock)), editRevision = old.editRevision + 1)
        persist()
    }

    fun setHomeRows(rows: Int, cover: Boolean) = updateLayoutFor(cover) { resizeHomeRows(it, rows) }

    /** Four or five columns on the cover's own layout; the fifth needs a dock that is not always shown. */
    fun setCoverColumns(columns: Int) {
        val old = mutable.value
        if (statePayloadInvalid || old.coverLayout == null) return
        val allowed = if (old.dockMode == DockMode.SHOWN) DEFAULT_HOME_COLUMNS else columns
        if (!old.showingCover) {
            val cover = old.otherLayout!!.copy(dock = old.dock)
            if (cover.columns == allowed) return
            mutable.value = old.copy(otherLayout = resizeHomeColumns(cover, allowed), editRevision = old.editRevision + 1)
            persist()
        } else commitLayout(resizeHomeColumns(old.layout, allowed))
    }
    fun setCoverRotation(value: Boolean) {
        if (statePayloadInvalid) return
        mutable.update { it.copy(coverRotation = value) }; persist()
    }
    fun setNotificationBadges(value: Boolean) {
        if (statePayloadInvalid) return
        mutable.update { it.copy(notificationBadges = value) }; persist()
    }
    fun setFoldAnimation(value: Boolean) {
        if (statePayloadInvalid) return
        mutable.update { it.copy(foldAnimation = value) }; persist()
    }
    /** Switches the icon pack and redraws every app icon with it. */
    fun setIconPack(packageName: String?) {
        if (statePayloadInvalid || packageName == mutable.value.iconPack) return
        mutable.update { it.copy(iconPack = packageName) }; persist(); refresh()
    }
    /** Draws [app] with [choice] from an icon pack, or with its usual icon again when null. */
    fun setIconOverride(app: AppEntry, choice: IconChoice?) {
        if (statePayloadInvalid || mutable.value.iconOverrides[app.id] == choice) return
        mutable.update { it.copy(iconOverrides = if (choice == null) it.iconOverrides - app.id else it.iconOverrides + (app.id to choice)) }
        persist()
        refresh(app.packageName, app.user)
    }
    fun setGoogleSearch(value: Boolean) { if (statePayloadInvalid) return; undoLayout = null; undoImportSettings = null; mutable.update { it.copy(googleSearch = value, canUndoEdit = false) }; persist() }
    fun setPreset(expanded: Boolean, value: LayoutPreset) {
        if (statePayloadInvalid) return
        undoLayout = null; undoImportSettings = null
        mutable.update { if (expanded) it.copy(expanded = value.sanitized(), canUndoEdit = false) else it.copy(compact = value.sanitized(), canUndoEdit = false) }
        persist()
    }
    val retainedWidgetIds get() = (mutable.value.widgetPlacements.map { it.id } +
        mutable.value.otherLayout?.widgetPlacements.orEmpty().map { it.id } +
        (if (mutable.value.canUndoEdit) undoLayout?.first?.widgetPlacements.orEmpty().map { it.id } else emptyList())).filter { it >= 0 }.toSet()
    val canPruneWidgetIds get() = !statePayloadInvalid
    fun setWidget(slot: Int, id: Int) {
        if (statePayloadInvalid) return
        val old = mutable.value
        val existing = old.layout.placement(slot)
        val next = when {
            id == EMPTY_WIDGET -> removePlacement(old.layout, DropTarget.Widget(slot))
            existing != null -> old.layout.copy(widgetPlacements = old.widgetPlacements.map { if (it.slot == slot) it.copy(id = id) else it },
                widgetRestores = old.widgetRestores.filterNot { it.slot == slot })
            else -> placeWidget(old.layout, migrateSchema5Widgets(List(slot) { EMPTY_WIDGET } + id).single())
        }
        mutable.update { it.copy(widgetPlacements = next.widgetPlacements, widgetRestores = next.widgetRestores,
            canUndoEdit = false, editRevision = it.editRevision + 1) }
        undoLayout = null
        undoImportSettings = null
        persist()
    }

    /** Turns the widget [id] in [slot] into a placeholder that reconnects [restore]'s provider. */
    fun markWidgetNeedsBinding(slot: Int, id: Int, restore: WidgetRestore): Boolean {
        if (statePayloadInvalid) return false
        val old = mutable.value
        if (old.layout.placement(slot)?.id != id) return false
        mutable.update { it.copy(widgetPlacements = old.widgetPlacements.map { p -> if (p.slot == slot) p.copy(id = NEEDS_BINDING_WIDGET) else p },
            widgetRestores = old.widgetRestores.filterNot { it.slot == slot } + restore.copy(slot = slot),
            canUndoEdit = false, editRevision = it.editRevision + 1) }
        undoLayout = null
        undoImportSettings = null
        persist()
        return true
    }

    internal fun restoreLayout(layout: HomeLayout) {
        if (statePayloadInvalid) return
        val installed = (mutable.value.apps.map { it.id } + layout.folders.map { it.id }).toSet()
        mutable.update { it.copy(homeSlots = reconcileHomeSlots(layout.slots, installed),
            leadingSlots = layout.slotsForPage(-1).map { id -> id?.takeIf { it in installed || isFolderId(it) } },
            leftSlots = layout.slotsForPage(LEFT_HOME_PAGE).map { id -> id?.takeIf { it in installed || isFolderId(it) } },
            dock = layout.dock.map { id -> id?.takeIf { it in installed || isFolderId(it) } }, widgetPlacements = layout.widgetPlacements, homeRows = layout.rows, homeColumns = layout.columns,
            folders = layout.folders, widgetRestores = layout.widgetRestores,
            canUndoEdit = false, editRevision = it.editRevision + 1) }
        undoLayout = null
        undoImportSettings = null
        persist()
    }

    private fun persist() {
        if (needsMigration || statePayloadInvalid) return
        val current = mutable.value
        // Saved state always holds the inner screen's layout at the top level.
        val s = current.showing(current.innerLayout)
        fun preset(p: LayoutPreset) = JSONObject().put("iconSize", p.iconSize).put("rowGap", p.rowGap)
            .put("dockWidth", p.dockWidth).put("dockPosition", p.dockPosition).put("dockAlignToGrid", p.dockAlignToGrid)
        val widgets = JSONArray().also { array -> s.widgetPlacements.forEach { w -> array.put(JSONObject()
            .put("slot", w.slot).put("id", w.id).put("page", w.page).put("column", w.column).put("row", w.row)
            .put("spanX", w.spanX).put("spanY", w.spanY)) } }
        val folders = JSONArray().also { array -> s.folders.forEach { folder -> array.put(JSONObject()
            .put("id", folder.id).put("title", folder.title).put("apps", JSONArray(folder.appIds))
            .apply { if (folder.large) put("large", true) }) } }
        val restores = JSONArray().also { array -> s.widgetRestores.forEach { restore -> array.put(JSONObject()
            .put("slot", restore.slot).put("provider", restore.providerComponent).put("userSerial", restore.userSerial)
            .put("title", restore.title).put("profileLabel", restore.profileLabel).put("work", restore.isWork)
            .put("sourceScope", restore.sourceScope)) } }
        val data = JSONObject().put("schema", 10).put("pinned", JSONArray(s.order)).put("homeSlots", JSONArray(s.homeSlots))
            .put("leadingSlots", JSONArray(s.leadingSlots)).put("leftSlots", JSONArray(s.leftSlots)).put("dock", JSONArray(s.dock))
            .put("widgets", widgets).put("labels", s.labels)
            .put("folders", folders)
            .put("restores", restores)
            .put("googleSearch", s.googleSearch)
            .put("verticalStatus", s.verticalStatus)
            .put("coverStatusAtTop", s.coverStatusAtTop)
            .put("homeRows", s.homeRows)
            .put("folderTransparency", s.folderTransparency.toDouble())
            .put("folderShape", s.folderShape.name)
            .put("iconShape", s.iconShape.name)
            .put("iconStyle", s.iconStyle.name)
            .put("iconStyleWhenDark", s.iconStyleWhenDark)
            .put("libraryGrid", s.libraryGrid)
            .put("libraryFolders", s.libraryFolders)
            .put("leftPage", s.leftPage.name)
            .put("dockBackground", s.dockBackground)
            .put("glassStyle", s.glassStyle.name)
            .put("glassAccent", s.glassAccent)
            .put("doubleTapLock", s.doubleTapLock)
            .put("swipeDownShade", s.swipeDownShade)
            .put("swipeUpSearch", s.swipeUpSearch)
            .put("coverRotation", s.coverRotation)
            .put("foldAnimation", s.foldAnimation)
            .put("notificationBadges", s.notificationBadges)
            .put("iconPack", s.iconPack ?: "")
            .put("iconOverrides", JSONObject().also { all -> s.iconOverrides.forEach { (id, choice) ->
                all.put(id, JSONObject().put("pack", choice.pack).put("drawable", choice.drawable)) } })
            .put("appsOnHome", s.appsOnHome)
            .put("homeAddedApps", JSONArray(s.homeAddedApps.toList()))
            .put("dockMode", s.dockMode.name)
            .put("recentApps", JSONArray(s.recentApps))
            .put("dockRecents", s.dockRecents)
            .put("separateCover", s.separateCover)
            .put("compact", preset(s.compact)).put("expanded", preset(s.expanded))
        current.coverLayout?.let { data.put("cover", encodeCoverLayout(it)) }
        val editor = prefs.edit()
        if (legacyRaw != null && sourceSchema == 2 && !prefs.contains("state_v2_backup"))
            editor.putString("state_v2_backup", legacyRaw)
        if (legacyRaw != null && sourceSchema < 4 && !prefs.contains("state_v3_backup"))
            editor.putString("state_v3_backup", legacyRaw)
        if (legacyRaw != null && sourceSchema < 5 && !prefs.contains("state_v4_backup"))
            editor.putString("state_v4_backup", legacyRaw)
        if (legacyRaw != null && sourceSchema < 6 && !prefs.contains("state_v5_backup"))
            editor.putString("state_v5_backup", legacyRaw)
        if (legacyRaw != null && sourceSchema < 7 && !prefs.contains("state_v6_backup"))
            editor.putString("state_v6_backup", legacyRaw)
        if (legacyRaw != null && sourceSchema < 8 && !prefs.contains("state_v7_backup"))
            editor.putString("state_v7_backup", legacyRaw)
        if (legacyRaw != null && sourceSchema < 9 && !prefs.contains("state_v8_backup"))
            editor.putString("state_v8_backup", legacyRaw)
        if (legacyRaw != null && sourceSchema < 10 && !prefs.contains("state_v9_backup"))
            editor.putString("state_v9_backup", legacyRaw)
        editor.putString("state", data.toString()).putBoolean("initialized", true).apply()
    }

    private fun load(): LauncherState = runCatching {
        val j = JSONObject(prefs.getString("state", "{}") ?: "{}")
        fun preset(key: String, default: LayoutPreset): LayoutPreset {
            val p = j.optJSONObject(key) ?: return default
            val loaded = LayoutPreset(p.optDouble("iconSize", default.iconSize.toDouble()).toFloat(),
                p.optDouble("rowGap", default.rowGap.toDouble()).toFloat(),
                p.optDouble("dockWidth", default.dockWidth.toDouble()).toFloat(),
                p.optDouble("dockPosition", default.dockPosition.toDouble()).toFloat(),
                p.optBoolean("dockAlignToGrid", true)).sanitized()
            return upgradePreset(loaded, j.optInt("schema", 1), key == "expanded")
        }
        val order = j.optJSONArray(if (j.optInt("schema", 1) >= 2) "pinned" else "order") ?: JSONArray()
        val cells = j.optJSONArray("homeSlots").takeIf { j.optInt("schema", 1) >= 4 } ?: order
        val schema = j.optInt("schema", 1)
        require(schema <= 10) { "Unsupported saved-state schema $schema" }
        val storedSlots = List(cells.length()) { cells.optString(it).takeIf { id -> id.isNotBlank() && id != "null" } }
        // Schema 10 stores five columns of eight rows per page; schema 9 stored four columns of
        // eight rows, older schemas four of six. Schemas 2..5 are rebuilt by migrateSchema5Apps
        // directly in the current format.
        val rawSlots = when {
            schema in 2..5 || schema >= 10 -> storedSlots
            schema == 9 -> upgradeLegacySlots(storedSlots, GRID_ROWS)
            else -> upgradeLegacySlots(storedSlots)
        }
        val legacySlots = normalizeHomeSlots(rawSlots)
        val rawLeadingSlots = if (schema >= 8) {
            val leading = j.optJSONArray("leadingSlots") ?: error("Schema 8 requires a leading slot array")
            val storedCells = when { schema >= 10 -> HOME_CELLS; schema == 9 -> SCHEMA9_HOME_CELLS; else -> LEGACY_HOME_CELLS }
            require(leading.length() == storedCells)
            val stored = List(storedCells) { leading.optString(it).takeIf { id -> id.isNotBlank() && id != "null" } }
            if (schema >= 10) stored else upgradeLegacyLeadingSlots(stored, if (schema == 9) GRID_ROWS else LEGACY_GRID_ROWS)
        } else List(HOME_CELLS) { null }
        // Saved states from before the extra left page have no such array.
        val rawLeftSlots = j.optJSONArray("leftSlots")?.let { left ->
            require(left.length() == HOME_CELLS)
            List(HOME_CELLS) { left.optString(it).takeIf { id -> id.isNotBlank() && id != "null" } }
        } ?: List(HOME_CELLS) { null }
        val dockArray = j.optJSONArray("dock")
        val loadedDock = List((dockArray?.length() ?: 0).coerceIn(MIN_DOCK_SLOTS, MAX_DOCK_SLOTS)) {
            dockArray?.optString(it)?.takeIf { it.isNotBlank() && it != "null" }
        }
        val widgetArray = j.optJSONArray("widgets")
        val placements = if (schema >= 6) {
            require(widgetArray != null) { "Schema $schema requires a widget placement array" }
            fun strictInt(objectValue: JSONObject, key: String): Int {
                val number = objectValue.get(key) as? Number ?: error("$key must be an integer")
                val value = number.toDouble()
                require(value.isFinite() && value % 1.0 == 0.0 && value >= Int.MIN_VALUE && value <= Int.MAX_VALUE) {
                    "$key must be a finite integer"
                }
                return value.toInt()
            }
            List(widgetArray.length()) { index ->
                val w = widgetArray.getJSONObject(index)
                WidgetPlacement(strictInt(w, "slot"), strictInt(w, "id"), strictInt(w, "page"), strictInt(w, "column"), strictInt(w, "row"),
                    strictInt(w, "spanX"), strictInt(w, "spanY"))
            }.also { loaded ->
                // Validate in the rows the payload was written with, then convert.
                val storedRows = if (schema <= 8) LEGACY_GRID_ROWS else GRID_ROWS
                require(loaded.map { it.slot }.distinct().size == loaded.size) { "Widget placement slots must be unique" }
                loaded.forEach { placement ->
                    val baseGeometry = placement.slot >= 0 && placement.id != EMPTY_WIDGET && placement.page >= LEFT_HOME_PAGE &&
                        placement.column >= 0 && placement.row >= 0 && placement.spanX in 1..DEFAULT_HOME_COLUMNS &&
                        placement.spanY in 1..storedRows && placement.column + placement.spanX <= DEFAULT_HOME_COLUMNS
                    val insideGrid = placement.row + placement.spanY <= storedRows
                    val migratedOverflow = placement.page > 0 && placement.slot / 3 == placement.page && placement.slot % 3 == 2 &&
                        placement.column == 0 && placement.row == storedRows && placement.spanX == LEGACY_GRID_COLUMNS && placement.spanY == 4
                    require(baseGeometry && (insideGrid || migratedOverflow)) { "Invalid widget placement" }
                }
            }.map { if (schema <= 8) upgradeLegacyPlacement(it) else it }
        } else {
            val ids = if (schema < 5) List(3) { index ->
                (widgetArray?.optInt(index, -1) ?: -1).let {
                    if (it < 0) listOf(CLOCK_WIDGET, DATE_WIDGET, INFO_WIDGET)[index] else it
                }
            } else List(widgetArray?.length() ?: 0) { widgetArray!!.optInt(it, EMPTY_WIDGET) }
            migrateSchema5Widgets(ids)
        }.filterNot { placement -> schema < 8 && placement == WidgetPlacement(2, INFO_WIDGET, -1, 0, 0, 4, 6) }
        val folders = if (schema >= 7) {
            val array = j.optJSONArray("folders") ?: error("Schema 7 requires a folder array")
            List(array.length()) { index ->
                val item = array.getJSONObject(index)
                val apps = item.getJSONArray("apps")
                FolderEntry(item.getString("id"), item.getString("title"), List(apps.length()) { apps.getString(it) }, large = item.optBoolean("large"))
            }.also { loaded ->
                require(loaded.map(FolderEntry::id).distinct().size == loaded.size)
                require(loaded.flatMap(FolderEntry::appIds).distinct().size == loaded.sumOf { it.appIds.size })
                loaded.forEach { folder ->
                    require(isFolderId(folder.id) && folder.title.isNotBlank() && folder.appIds.size >= 2)
                    require(folder.appIds.none { it.isBlank() || isReservedFolderId(it) })
                }
                val children = loaded.flatMapTo(mutableSetOf(), FolderEntry::appIds)
                val folderIds = loaded.mapTo(mutableSetOf(), FolderEntry::id)
                val rawFolderRefs = (rawSlots + rawLeadingSlots + rawLeftSlots + loadedDock).filterNotNull().filter(::isReservedFolderId)
                require(rawFolderRefs.all(::isFolderId))
                require(rawFolderRefs.size == folderIds.size && rawFolderRefs.toSet() == folderIds)
                require((rawSlots + rawLeadingSlots + rawLeftSlots + loadedDock).none { it in children })
            }
        } else emptyList()
        if (schema >= 8) {
            val leadingIds = rawLeadingSlots.filterNotNull()
            require(leadingIds.distinct().size == leadingIds.size) {
                "An unfolded-only shortcut appears more than once"
            }
            val leadingApps = leadingIds.filterNot(::isReservedFolderId)
            val otherApps = rawSlots.filterNotNull().filterNot(::isReservedFolderId) +
                loadedDock.filterNotNull().filterNot(::isReservedFolderId) + folders.flatMap(FolderEntry::appIds)
            require(leadingApps.none { it in otherApps }) {
                "An unfolded-only app shortcut appears on another surface"
            }
            val occupiedLeadingCells = rawLeadingSlots.indices
                .filterTo(mutableSetOf()) { rawLeadingSlots[it] != null }
                .mapTo(mutableSetOf()) { homeCellIndex(-1, it) }
            require(placements.filter { it.page == -1 }.none { placement ->
                placement.coveredIndices().any { it in occupiedLeadingCells }
            }) { "An unfolded-only shortcut overlaps a widget" }
        }
        val restores = if (schema >= 7) {
            val array = j.optJSONArray("restores") ?: JSONArray()
            List(array.length()) { index ->
                val item = array.getJSONObject(index)
                WidgetRestore(item.getInt("slot"), item.getString("provider"), item.getLong("userSerial"),
                    item.getString("title"), item.getString("profileLabel"), item.optBoolean("work", false),
                    item.optString("sourceScope").takeIf { it.isNotBlank() && it != "null" })
            }.also { loaded ->
                require(loaded.map(WidgetRestore::slot).distinct().size == loaded.size)
                loaded.forEach { restore ->
                    require(restore.slot >= 0 && restore.userSerial >= 0 && restore.title.isNotBlank() &&
                        restore.profileLabel.isNotBlank() && ComponentName.unflattenFromString(restore.providerComponent) != null)
                }
                require(placements.filter { it.id == NEEDS_BINDING_WIDGET }.map { it.slot }.toSet() == loaded.map { it.slot }.toSet())
            }
        } else emptyList()
        LauncherState(homeSlots = if (schema in 2..5) migrateSchema5Apps(legacySlots) else legacySlots,
            leadingSlots = rawLeadingSlots,
            leftSlots = rawLeftSlots,
            dock = loadedDock,
            widgetPlacements = placements, folders = folders, widgetRestores = restores,
            googleSearch = j.optBoolean("googleSearch", true),
            labels = j.optBoolean("labels", true), compact = preset("compact", LayoutPreset()),
            expanded = preset("expanded", LayoutPreset()), verticalStatus = j.optBoolean("verticalStatus", true),
            coverStatusAtTop = j.optBoolean("coverStatusAtTop", true),
            homeRows = j.optInt("homeRows", DEFAULT_HOME_ROWS).coerceIn(MIN_HOME_ROWS, GRID_ROWS),
            folderTransparency = j.optDouble("folderTransparency", DEFAULT_FOLDER_TRANSPARENCY.toDouble()).toFloat()
                .takeIf { it.isFinite() }?.coerceIn(0f, MAX_FOLDER_TRANSPARENCY) ?: DEFAULT_FOLDER_TRANSPARENCY,
            folderShape = HomeShape.entries.firstOrNull { it.name == j.optString("folderShape") } ?: HomeShape.SQUARE,
            iconShape = HomeShape.entries.firstOrNull { it.name == j.optString("iconShape") } ?: HomeShape.SQUARE,
            iconStyle = IconStyle.entries.firstOrNull { it.name == j.optString("iconStyle") } ?: IconStyle.ORIGINAL,
            iconStyleWhenDark = j.optBoolean("iconStyleWhenDark", true),
            libraryGrid = j.optBoolean("libraryGrid", false),
            libraryFolders = j.optBoolean("libraryFolders", false),
            // Layouts from before Google News chose "DISCOVER", which now falls back to Google News.
            leftPage = LeftPage.entries.firstOrNull { it.name == j.optString("leftPage") } ?: LeftPage.GOOGLE_NEWS,
            dockBackground = j.optBoolean("dockBackground", true),
            glassStyle = GlassStyle.entries.firstOrNull { it.name == j.optString("glassStyle") } ?: GlassStyle.FROSTED,
            glassAccent = j.optBoolean("glassAccent", false),
            doubleTapLock = j.optBoolean("doubleTapLock", true),
            swipeDownShade = j.optBoolean("swipeDownShade", true),
            swipeUpSearch = j.optBoolean("swipeUpSearch", true),
            coverRotation = j.optBoolean("coverRotation", false),
            foldAnimation = j.optBoolean("foldAnimation", true),
            notificationBadges = j.optBoolean("notificationBadges", false),
            iconPack = j.optString("iconPack").takeIf { it.isNotEmpty() },
            iconOverrides = j.optJSONObject("iconOverrides")?.let { all -> all.keys().asSequence().mapNotNull { id ->
                all.optJSONObject(id)?.let { item -> IconChoice(item.optString("pack"), item.optString("drawable"))
                    .takeIf { it.pack.isNotBlank() && it.drawable.isNotBlank() }?.let { id to it } } }.toMap() } ?: emptyMap(),
            appsOnHome = j.optBoolean("appsOnHome", false),
            homeAddedApps = j.optJSONArray("homeAddedApps")?.let { array ->
                (0 until array.length()).mapNotNull { array.optString(it).takeIf(String::isNotBlank) }.toSet() } ?: emptySet(),
            dockMode = DockMode.entries.firstOrNull { it.name == j.optString("dockMode") } ?: DockMode.SHOWN,
            recentApps = j.optJSONArray("recentApps")?.let { array ->
                (0 until array.length()).mapNotNull { array.optString(it).takeIf(String::isNotBlank) }.distinct().take(MAX_RECENT_APPS) } ?: emptyList(),
            dockRecents = j.optBoolean("dockRecents", true),
            separateCover = j.optBoolean("separateCover", false))
            .let { it.copy(homeRows = maxOf(it.homeRows, it.layout.requiredRows())) }
            .let { loaded ->
                // A cover layout that cannot be read is dropped; the cover then mirrors the inner screen.
                val cover = j.optJSONObject("cover")?.let { runCatching { decodeCoverLayout(it, loaded.dock) }.getOrNull() }
                loaded.copy(otherLayout = cover, separateCover = loaded.separateCover && cover != null)
            }
    }.getOrElse {
        statePayloadInvalid = legacyRaw != null
        LauncherState(loading = false, error = getApplication<Application>().getString(R.string.layout_load_failed))
    }

    override fun onCleared() { launcherApps.unregisterCallback(callback) }
}

/**
 * An app's icon from [pack]: its own drawing, else the app's icon on the pack's backdrop when the
 * pack provides one, else null for the app's own icon. Work apps keep Android's badge.
 */
private fun packIcon(context: Context, pack: IconPack, info: android.content.pm.LauncherActivityInfo, user: UserHandle): Bitmap? {
    val themed = pack.iconFor(info.componentName)?.let { launcherIcon(it) }
        ?: pack.compose(launcherIcon(info.getIcon(0)), info.componentName.flattenToString())
        ?: return null
    if (user == Process.myUserHandle()) return themed
    val badged = context.packageManager.getUserBadgedIcon(android.graphics.drawable.BitmapDrawable(context.resources, themed), user)
    return badged.toBitmap(ICON_SIZE, ICON_SIZE)
}

/** An icon chosen by hand from a pack; work apps keep Android's badge. Null when the pack lacks it. */
private fun chosenIcon(context: Context, choice: IconChoice, user: UserHandle): Bitmap? {
    val drawn = IconPacks.load(context, choice.pack)?.drawable(choice.drawable)?.let(::launcherIcon) ?: return null
    if (user == Process.myUserHandle()) return drawn
    val badged = context.packageManager.getUserBadgedIcon(android.graphics.drawable.BitmapDrawable(context.resources, drawn), user)
    return badged.toBitmap(ICON_SIZE, ICON_SIZE)
}

/** How app icons are drawn: the outline they are cut to, their colouring and the tinted style's colours. */
internal data class IconLook(val shape: HomeShape = HomeShape.SQUARE, val style: IconStyle = IconStyle.ORIGINAL,
    val tint: IconTint = IconTint.FIXED)

/** A tinted icon's backdrop and the colour its picture is drawn in. */
internal data class IconTint(val backdrop: Int, val ink: Int) {
    companion object {
        /** Used where Android's palette does not apply, such as for the dark style. */
        val FIXED = IconTint(0xFF1F2A30.toInt(), 0xFFB4D0DD.toInt())

        /**
         * Android's palette from the wallpaper (Material You, or a Samsung colour palette), paired
         * the way Android's own Home pairs it for themed icons: a light ink on a dark backdrop when
         * iDuo is dark, a dark ink on a light backdrop otherwise.
         */
        fun system(resources: android.content.res.Resources, dark: Boolean): IconTint {
            fun color(id: Int) = resources.getColor(id, null)
            return if (dark) IconTint(color(android.R.color.system_neutral1_800), color(android.R.color.system_accent1_100))
            else IconTint(color(android.R.color.system_accent1_100), color(android.R.color.system_neutral2_700))
        }
    }
}

/** An app's own icon in [look]; work apps keep Android's badge. */
private fun appIcon(context: Context, info: android.content.pm.LauncherActivityInfo, user: UserHandle, look: IconLook): Bitmap {
    val drawn = launcherIcon(runCatching { info.getIcon(0) }.getOrElse { context.packageManager.defaultActivityIcon }, look)
    if (user == Process.myUserHandle()) return drawn
    val badged = context.packageManager.getUserBadgedIcon(android.graphics.drawable.BitmapDrawable(context.resources, drawn), user)
    return badged.toBitmap(ICON_SIZE, ICON_SIZE)
}

/**
 * Renders adaptive layers through [look]'s outline. A dark style keeps the app's foreground on a dark
 * backdrop. A tinted one draws the app's single-colour layer (Android 13 and later) in the tint's
 * ink on its backdrop; for an app without that layer, and for an older icon that is not adaptive,
 * one is made from its picture. With other styles, icons that are not adaptive stay as drawn.
 */
internal fun launcherIcon(drawable: Drawable, look: IconLook = IconLook()): Bitmap {
    val tinted = look.style == IconStyle.TINTED
    if (drawable !is AdaptiveIconDrawable) return if (tinted) tintedLegacyIcon(drawable, look) else drawable.toBitmap(ICON_SIZE, ICON_SIZE)
    val bitmap = Bitmap.createBitmap(ICON_SIZE, ICON_SIZE, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.clipPath(look.shape.path(ICON_SIZE.toFloat()))
    drawable.setBounds(0, 0, ICON_SIZE, ICON_SIZE)
    val monochrome = if (tinted && android.os.Build.VERSION.SDK_INT >= 33) drawable.monochrome?.mutate() else null
    val foreground = drawable.foreground
    when {
        monochrome != null -> {
            canvas.drawColor(look.tint.backdrop)
            monochrome.colorFilter = android.graphics.PorterDuffColorFilter(look.tint.ink, android.graphics.PorterDuff.Mode.SRC_IN)
            monochrome.draw(canvas)
        }
        tinted && foreground != null -> {
            canvas.drawColor(look.tint.backdrop)
            canvas.drawBitmap(madeMonochrome(foreground, look.tint.ink), 0f, 0f, null)
        }
        look.style != IconStyle.ORIGINAL -> {
            canvas.drawColor(DARK_ICON_BACKDROP)
            drawable.foreground?.draw(canvas)
        }
        else -> {
            drawable.background?.draw(canvas)
            drawable.foreground?.draw(canvas)
        }
    }
    return bitmap
}

private const val DARK_ICON_BACKDROP = 0xFF1E2326.toInt()

/** An older icon that is not adaptive, tinted: its picture made single-colour, smaller, on the backdrop. */
private fun tintedLegacyIcon(drawable: Drawable, look: IconLook): Bitmap {
    val bitmap = Bitmap.createBitmap(ICON_SIZE, ICON_SIZE, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.clipPath(look.shape.path(ICON_SIZE.toFloat()))
    canvas.drawColor(look.tint.backdrop)
    val inset = (ICON_SIZE * LEGACY_TINTED_INSET).toInt()
    drawable.setBounds(inset, inset, ICON_SIZE - inset, ICON_SIZE - inset)
    canvas.drawBitmap(madeMonochrome(drawable, look.tint.ink), 0f, 0f, null)
    return bitmap
}

/** How far in from each edge an older icon sits when tinted, as part of the side. */
private const val LEGACY_TINTED_INSET = .17f

/** A single-colour layer in [ink] made from a [picture] already given its bounds, for apps that do not ship one. */
private fun madeMonochrome(picture: Drawable, ink: Int): Bitmap {
    val source = Bitmap.createBitmap(ICON_SIZE, ICON_SIZE, Bitmap.Config.ARGB_8888)
    picture.draw(Canvas(source))
    val pixels = IntArray(ICON_SIZE * ICON_SIZE)
    source.getPixels(pixels, 0, ICON_SIZE, 0, 0, ICON_SIZE, ICON_SIZE)
    source.recycle()
    val alphas = monochromeAlphas(pixels)
    val rgb = ink and 0xFFFFFF
    for (index in pixels.indices) pixels[index] = (alphas[index] * (ink ushr 24) / 255 shl 24) or rgb
    return Bitmap.createBitmap(pixels, ICON_SIZE, ICON_SIZE, Bitmap.Config.ARGB_8888)
}

/**
 * How much ink each of a square picture's ARGB [pixels] gets in a single-colour icon, from 0 to 255.
 * A picture that fills its edge has its own background: parts get ink by how far their lightness is
 * from the edge's, so the background drops out and the logo stays. A picture on a transparent
 * background keeps its outline in light ink and its lighter parts in more, so the shapes inside a
 * coloured logo stay apart; a picture in one colour, such as a white glyph, keeps it all in full ink.
 */
internal fun monochromeAlphas(pixels: IntArray): IntArray {
    val side = kotlin.math.sqrt(pixels.size.toDouble()).toInt()
    require(side * side == pixels.size) { "Not a square picture" }
    val light = IntArray(pixels.size) { index ->
        val pixel = pixels[index]
        ((pixel shr 16 and 0xFF) * 2126 + (pixel shr 8 and 0xFF) * 7152 + (pixel and 0xFF) * 722) / 10000
    }
    fun opaque(index: Int) = pixels[index] ushr 24 >= 128
    val ring = maxOf(1, side / 24)
    val edge = pixels.indices.filter { index ->
        val x = index % side
        val y = index / side
        x < ring || y < ring || x >= side - ring || y >= side - ring
    }
    val filled = edge.count(::opaque) * 10 >= edge.size * 6
    if (filled) {
        val background = edge.filter(::opaque).map { light[it] }.sorted().let { it[it.size / 2] }
        val farthest = pixels.indices.filter(::opaque).maxOfOrNull { kotlin.math.abs(light[it] - background) } ?: 0
        val span = maxOf(farthest, MONOCHROME_MIN_SPAN)
        return IntArray(pixels.size) { index ->
            (pixels[index] ushr 24) * minOf(kotlin.math.abs(light[index] - background), span) / span
        }
    }
    var darkest = 255
    var lightest = 0
    // Faint edge pixels of a shape do not decide the range.
    pixels.indices.filter(::opaque).forEach { darkest = minOf(darkest, light[it]); lightest = maxOf(lightest, light[it]) }
    val span = lightest - darkest
    return IntArray(pixels.size) { index ->
        val alpha = pixels[index] ushr 24
        if (span < MONOCHROME_MIN_SPAN) alpha
        else alpha * (MONOCHROME_OUTLINE + (255 - MONOCHROME_OUTLINE) * (light[index] - darkest).coerceIn(0, span) / span) / 255
    }
}

/** Below this difference in lightness a picture counts as one colour. */
private const val MONOCHROME_MIN_SPAN = 48
/** The ink, out of 255, that the darkest part of a picture on a transparent background keeps. */
private const val MONOCHROME_OUTLINE = 90
