package com.prefixguard.app.ui

import android.app.Application
import android.app.role.RoleManager
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.prefixguard.app.PrefixGuardApp
import com.prefixguard.app.data.db.AllowEntry
import com.prefixguard.app.data.db.BlockAction
import com.prefixguard.app.data.db.BlockRule
import com.prefixguard.app.data.db.BlockedCallLog
import com.prefixguard.app.data.db.RuleType
import com.prefixguard.app.data.prefs.RetentionPolicy
import com.prefixguard.app.data.prefs.UserSettings
import com.prefixguard.app.domain.StatsCalculator
import com.prefixguard.app.domain.StatsGranularity
import com.prefixguard.app.domain.StatsSummary
import com.prefixguard.app.domain.StatsTimeframe
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class MainTab(val label: String) {
    RULES("Rules"),
    BLOCKED("Blocked"),
    STATS("Stats"),
    SETTINGS("Settings")
}

data class RuleFilter(
    val matchType: RuleType,
    val pattern: String,
    val label: String
)

data class PermissionStatus(
    val hasCallScreeningRole: Boolean = false,
    val hasContactsPermission: Boolean = false,
    val hasNotificationPermission: Boolean = true
)

data class MainUiState(
    val activeTab: MainTab = MainTab.RULES,
    val rules: List<BlockRule> = emptyList(),
    val allowList: List<AllowEntry> = emptyList(),
    val blockedLogs: List<BlockedCallLog> = emptyList(),
    val settings: UserSettings = UserSettings(),
    val permissions: PermissionStatus = PermissionStatus(),
    val statsGranularity: StatsGranularity = StatsGranularity.DAY,
    val statsTimeframe: StatsTimeframe = StatsTimeframe.ALL,
    val stats: StatsSummary = StatsCalculator.compute(emptyList(), emptyList()),
    val blockedRuleFilter: RuleFilter? = null,
    val blockedSearchQuery: String = ""
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as PrefixGuardApp
    private val repository = app.repository
    val decisionEngine = app.decisionEngine

    private val activeTab = MutableStateFlow(MainTab.RULES)
    private val statsGranularity = MutableStateFlow(StatsGranularity.DAY)
    private val statsTimeframe = MutableStateFlow(StatsTimeframe.ALL)
    private val blockedRuleFilter = MutableStateFlow<RuleFilter?>(null)
    private val blockedSearchQuery = MutableStateFlow("")
    private val permissions = MutableStateFlow(readPermissionStatus())

    private val _messages = MutableSharedFlow<String>()
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    val uiState: StateFlow<MainUiState> = combine(
        combine(
            repository.rulesFlow,
            repository.allowListFlow,
            repository.logsFlow,
            repository.settings.settingsFlow
        ) { rules, allowList, logs, settings ->
            Quad(rules, allowList, logs, settings)
        },
        combine(
            activeTab,
            permissions,
            statsGranularity,
            statsTimeframe
        ) { tab, perms, granularity, timeframe ->
            Quad(tab, perms, granularity, timeframe)
        },
        combine(
            blockedRuleFilter,
            blockedSearchQuery
        ) { filter, query ->
            filter to query
        }
    ) { data, ui, logFilters ->
        val (rules, allowList, logs, settings) = data
        val (tab, perms, granularity, timeframe) = ui
        val (ruleFilter, searchQuery) = logFilters

        val stats = StatsCalculator.compute(
            logs = logs,
            activeRules = rules,
            ruleTimeframe = timeframe
        )

        MainUiState(
            activeTab = tab,
            rules = rules,
            allowList = allowList,
            blockedLogs = logs,
            settings = settings,
            permissions = perms,
            statsGranularity = granularity,
            statsTimeframe = timeframe,
            stats = stats,
            blockedRuleFilter = ruleFilter,
            blockedSearchQuery = searchQuery
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MainUiState(permissions = readPermissionStatus())
    )

    fun refreshPermissions() {
        permissions.value = readPermissionStatus()
    }

    private fun readPermissionStatus(): PermissionStatus {
        val roleManager = app.getSystemService(RoleManager::class.java)
        val hasRole = roleManager?.isRoleHeld(RoleManager.ROLE_CALL_SCREENING) == true
        val hasContacts = ContextCompat.checkSelfPermission(
            app,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
        val hasNotifications = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                app,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        return PermissionStatus(
            hasCallScreeningRole = hasRole,
            hasContactsPermission = hasContacts,
            hasNotificationPermission = hasNotifications
        )
    }

    fun selectTab(tab: MainTab) {
        activeTab.value = tab
    }

    fun setStatsGranularity(granularity: StatsGranularity) {
        statsGranularity.value = granularity
    }

    fun setStatsTimeframe(timeframe: StatsTimeframe) {
        statsTimeframe.value = timeframe
    }

    fun openBlockedLogsForRule(matchType: RuleType, pattern: String, label: String) {
        blockedRuleFilter.value = RuleFilter(matchType, pattern, label)
        blockedSearchQuery.value = ""
        activeTab.value = MainTab.BLOCKED
    }

    fun clearBlockedRuleFilter() {
        blockedRuleFilter.value = null
    }

    fun setBlockedSearchQuery(query: String) {
        blockedSearchQuery.value = query
    }

    fun saveRule(
        existingId: Long? = null,
        label: String,
        pattern: String,
        matchType: RuleType,
        action: BlockAction,
        isEnabled: Boolean = true,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.saveRule(
                existingId = existingId,
                label = label,
                pattern = pattern,
                matchType = matchType,
                action = action,
                isEnabled = isEnabled
            ).onSuccess {
                onSuccess()
                val msg = if (existingId == null || existingId == 0L) "Rule added" else "Rule updated"
                _messages.emit(msg)
            }.onFailure { err ->
                onError(err.message ?: "Could not save rule")
            }
        }
    }

    fun addPresetRule(label: String, prefix: String) {
        viewModelScope.launch {
            val action = uiState.value.settings.defaultAction
            val exists = uiState.value.rules.any {
                it.matchType == RuleType.PREFIX && it.pattern == prefix
            }
            if (exists) {
                _messages.emit("Rule for $prefix already exists")
                return@launch
            }
            repository.saveRule(
                label = label,
                pattern = prefix,
                matchType = RuleType.PREFIX,
                action = action
            ).onSuccess {
                _messages.emit("Added $label ($prefix)")
            }.onFailure {
                _messages.emit(it.message ?: "Could not add preset")
            }
        }
    }

    fun toggleRule(rule: BlockRule) {
        viewModelScope.launch { repository.toggleRule(rule) }
    }

    fun deleteRule(rule: BlockRule) {
        viewModelScope.launch {
            repository.deleteRule(rule)
            _messages.emit("Deleted rule \"${rule.label}\"")
        }
    }

    fun allowNumber(phoneNumber: String, label: String = "") {
        viewModelScope.launch {
            repository.addAllowEntry(phoneNumber, label)
                .onSuccess { _messages.emit("Added $phoneNumber to Allowlist") }
                .onFailure { _messages.emit(it.message ?: "Invalid number") }
        }
    }

    fun deleteAllowEntry(entry: AllowEntry) {
        viewModelScope.launch {
            repository.deleteAllowEntry(entry)
            _messages.emit("Removed ${entry.phoneNumber} from Allowlist")
        }
    }

    fun deleteLog(log: BlockedCallLog) {
        viewModelScope.launch { repository.deleteLog(log) }
    }

    fun clearAllLogs() {
        viewModelScope.launch {
            repository.clearLogs()
            _messages.emit("Blocked history cleared")
        }
    }

    fun setProtectionEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.settings.setProtectionEnabled(enabled) }
    }

    fun setAlwaysAllowContacts(enabled: Boolean) {
        viewModelScope.launch { repository.settings.setAlwaysAllowContacts(enabled) }
    }

    fun setDefaultCountryCode(code: String) {
        viewModelScope.launch {
            repository.settings.setDefaultCountryCode(code)
            _messages.emit("Country code updated")
        }
    }

    fun setDefaultAction(action: BlockAction) {
        viewModelScope.launch { repository.settings.setDefaultAction(action) }
    }

    fun setSkipSystemNotification(skip: Boolean) {
        viewModelScope.launch { repository.settings.setSkipSystemNotification(skip) }
    }

    fun setPostLocalNotification(enabled: Boolean) {
        viewModelScope.launch { repository.settings.setPostLocalNotification(enabled) }
    }

    fun setRetentionPolicy(policy: RetentionPolicy) {
        viewModelScope.launch {
            repository.settings.setRetentionPolicy(policy)
            repository.pruneIfNeeded(policy)
            _messages.emit("Retention set to ${policy.label}")
        }
    }

    suspend fun exportBackupJson(): String = repository.exportBackupJson()

    fun importBackupJson(json: String) {
        viewModelScope.launch {
            repository.importBackupJson(json)
                .onSuccess { (rulesCount, allowCount) ->
                    _messages.emit("Imported $rulesCount new rule(s) and $allowCount allowlist entry(s)")
                }
                .onFailure {
                    _messages.emit("Invalid backup file")
                }
        }
    }

    private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)
}
