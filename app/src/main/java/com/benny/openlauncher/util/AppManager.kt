package com.benny.openlauncher.util

import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.os.UserHandle
import com.benny.openlauncher.activity.HomeActivity
import com.benny.openlauncher.interfaces.AppDeleteListener
import com.benny.openlauncher.interfaces.AppUpdateListener
import com.benny.openlauncher.model.App
import com.benny.openlauncher.model.Item
import java.text.Collator
import java.text.Normalizer
import java.util.ArrayList
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.slf4j.LoggerFactory

/**
 * Holds the installed-app list (including work-profile apps) and notifies
 * listeners when it changes.
 *
 * Only the application context is retained, so passing an Activity here no
 * longer leaks it for the lifetime of the singleton.
 */
class AppManager(context: Context) {

    private val _context: Context = context.applicationContext
    private val _packageManager: PackageManager = _context.packageManager

    @Volatile
    private var _apps: List<App> = ArrayList()

    @Volatile
    private var _nonFilteredApps: List<App> = ArrayList()

    @JvmField
    val _updateListeners: MutableList<AppUpdateListener> = ArrayList()

    @JvmField
    val _deleteListeners: MutableList<AppDeleteListener> = ArrayList()

    @JvmField
    var _recreateAfterGettingApps: Boolean = false

    private val _scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var _loadJob: Job? = null

    fun getPackageManager(): PackageManager = _packageManager

    fun getContext(): Context = _context

    fun findApp(intent: Intent?): App? {
        val component = intent?.component ?: return null
        val packageName = component.packageName
        val className = component.className
        return _apps.firstOrNull { it._className == className && it._packageName == packageName }
    }

    fun getApps(): List<App> = _apps

    fun getNonFilteredApps(): List<App> = _nonFilteredApps

    fun init() {
        getAllApps()
    }

    /** (Re)loads the app list in the background, cancelling any load in flight. */
    fun getAllApps() {
        _loadJob?.cancel()
        _loadJob = _scope.launch { loadApps() }
    }

    fun getAllApps(context: Context?, includeHidden: Boolean): List<App> =
        if (includeHidden) getNonFilteredApps() else getApps()

    fun findItemApp(item: Item): App? = findApp(item.getIntent())

    fun createApp(intent: Intent): App? {
        return try {
            val info = _packageManager.resolveActivity(intent, 0) ?: return null
            val packageName = intent.component?.packageName ?: return null
            val shortcutInfo = Tool.getShortcutInfo(getContext(), packageName)
            App(_packageManager, info, shortcutInfo)
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    fun onAppUpdated(context: Context, intent: Intent) {
        getAllApps()
    }

    fun addUpdateListener(updateListener: AppUpdateListener) {
        _updateListeners.add(updateListener)
    }

    fun addDeleteListener(deleteListener: AppDeleteListener) {
        _deleteListeners.add(deleteListener)
    }

    /** Notifies update listeners; a listener returning true is unregistered. */
    fun notifyUpdateListeners(apps: List<App>) {
        val iter = _updateListeners.iterator()
        while (iter.hasNext()) {
            if (iter.next().onAppUpdated(apps)) {
                iter.remove()
            }
        }
    }

    /** Notifies delete listeners; a listener returning true is unregistered. */
    fun notifyRemoveListeners(apps: List<App>) {
        val iter = _deleteListeners.iterator()
        while (iter.hasNext()) {
            if (iter.next().onAppDeleted(apps)) {
                iter.remove()
            }
        }
    }

    /**
     * Ranked, diacritics-insensitive search over [apps] (the visible apps by
     * default). Scores: exact label 400, label prefix 300, word prefix 200,
     * acronym prefix 150, substring 100. Non-matches are dropped; ties break
     * by label. A blank query returns [apps] unchanged, in its existing order.
     */
    @JvmOverloads
    fun rankAndFilter(query: String, apps: List<App> = _apps): List<App> {
        val normalizedQuery = normalizeForSearch(query).trim()
        if (normalizedQuery.isEmpty()) return apps

        val collator = Collator.getInstance()
        return apps
            .mapNotNull { app ->
                val score = scoreApp(normalizedQuery, normalizeForSearch(app._label ?: ""))
                if (score > 0) app to score else null
            }
            .sortedWith(
                compareByDescending<Pair<App, Int>> { it.second }
                    .thenComparator { one, two ->
                        collator.compare(one.first._label ?: "", two.first._label ?: "")
                    }
            )
            .map { it.first }
    }

    private fun scoreApp(query: String, label: String): Int {
        if (label == query) return 400
        if (label.startsWith(query)) return 300
        val words = label.split(WORD_SPLIT_REGEX).filter { it.isNotEmpty() }
        if (words.any { it.startsWith(query) }) return 200
        val acronym = words.joinToString("") { it.first().toString() }
        if (acronym.startsWith(query)) return 150
        if (label.contains(query)) return 100
        return 0
    }

    private suspend fun loadApps() {
        try {
            val oldApps = _apps
            val nonFilteredAppsTemp = ArrayList<App>()

            // Work-profile support: LauncherApps covers every profile,
            // including the personal one. minSdk is 26, so no pre-O path.
            val launcherApps =
                _context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as LauncherApps
            for (userHandle in launcherApps.profiles) {
                for (info in launcherApps.getActivityList(null, userHandle)) {
                    currentCoroutineContext().ensureActive()
                    val shortcutInfo =
                        Tool.getShortcutInfo(getContext(), info.componentName.packageName)
                    val app = App(_packageManager, info, shortcutInfo)
                    app._userHandle = userHandle
                    LOG.debug(
                        "adding work profile to non filtered list: {}, {}, {}",
                        app._label, app._packageName, app._className
                    )
                    nonFilteredAppsTemp.add(app)
                }
            }

            // Sort the apps by label.
            val collator = Collator.getInstance()
            nonFilteredAppsTemp.sortWith { one, two ->
                collator.compare(one._label, two._label)
            }

            val hiddenList = AppSettings.get().getHiddenAppsList()
            val appsTemp: MutableList<App> = if (hiddenList != null) {
                val hiddenSet = hiddenList.toHashSet()
                nonFilteredAppsTemp.filterTo(ArrayList()) {
                    it.getComponentName() !in hiddenSet
                }
            } else {
                ArrayList(nonFilteredAppsTemp)
            }

            val removedApps = getRemovedApps(oldApps, appsTemp)

            // Do not apply side effects from a superseded load.
            currentCoroutineContext().ensureActive()
            for (app in removedApps) {
                HomeActivity._db?.deleteItems(app)
            }

            val appSettings = AppSettings.get()
            val iconPack = appSettings.getIconPack()
            if (iconPack.isNotEmpty() &&
                Tool.isPackageInstalled(iconPack, _packageManager)
            ) {
                IconPackHelper.applyIconPack(
                    this,
                    Tool.dp2px(appSettings.getIconSize().toFloat()),
                    iconPack,
                    appsTemp
                )
            }

            withContext(Dispatchers.Main) {
                _apps = appsTemp
                _nonFilteredApps = nonFilteredAppsTemp

                if (removedApps.isNotEmpty()) {
                    notifyRemoveListeners(removedApps)
                }
                notifyUpdateListeners(appsTemp)

                if (_recreateAfterGettingApps) {
                    _recreateAfterGettingApps = false
                    // _context is the application context, so recreate the
                    // running HomeActivity instance instead, if there is one.
                    val activity = (_context as? HomeActivity) ?: HomeActivity._launcher
                    activity?.recreate()
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            LOG.error("failed to load apps", e)
        }
    }

    companion object {
        private val LOG = LoggerFactory.getLogger("AppManager")

        @Volatile
        private var appManager: AppManager? = null

        @JvmStatic
        fun getInstance(context: Context?): AppManager =
            appManager ?: synchronized(this) {
                appManager
                    ?: AppManager(requireNotNull(context) { "context == null" })
                        .also { appManager = it }
            }

        /**
         * Every app in [oldApps] that is no longer in [newApps], matched by
         * package + class + user handle (App.equals only compares the
         * package, which would hide a removed activity or profile copy).
         * Empty on the first load, when [oldApps] is empty.
         */
        @JvmStatic
        fun getRemovedApps(oldApps: List<App>, newApps: List<App>): List<App> {
            if (oldApps.isEmpty()) return ArrayList()
            val newKeys = newApps.mapTo(HashSet()) { identityKey(it) }
            return oldApps.filterTo(ArrayList()) { identityKey(it) !in newKeys }
        }

        private fun identityKey(app: App): Triple<String?, String?, UserHandle?> =
            Triple(app._packageName, app._className, app._userHandle)
    }
}

private val COMBINING_MARKS_REGEX = Regex("\\p{Mn}+")
private val WORD_SPLIT_REGEX = Regex("[^\\p{L}\\p{N}]+")

/** Lowercases and strips diacritics, so "cafe" matches "Café". */
private fun normalizeForSearch(text: String): String =
    Normalizer.normalize(text, Normalizer.Form.NFD)
        .replace(COMBINING_MARKS_REGEX, "")
        .lowercase(Locale.ROOT)
