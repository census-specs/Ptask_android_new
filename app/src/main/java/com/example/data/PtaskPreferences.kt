package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.ptaskDataStore by preferencesDataStore(name = "ptask_prefs")

class PtaskPreferences(private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private object Keys {
        val SETTINGS = stringPreferencesKey("settings_json")
        val AI_KEY_ENC = stringPreferencesKey("ai_key_enc")
        val FOCUS = stringPreferencesKey("focus_json")
        val CHATS = stringPreferencesKey("chats_json")
        val CUR_CHAT = stringPreferencesKey("cur_chat")
        val ACCOUNT = stringPreferencesKey("account_json")
        val ACCESS_TOKEN_ENC = stringPreferencesKey("access_token_enc")
        val REFRESH_TOKEN_ENC = stringPreferencesKey("refresh_token_enc")
        val SHARED_GOALS = stringPreferencesKey("shared_goals_json")
        val HABIT_NOTIFIED = stringPreferencesKey("habit_notified_json")
        val VIEW = stringPreferencesKey("last_view")
        val FILTER = stringPreferencesKey("last_filter")
        val LAST_FOCUS_LEN = intPreferencesKey("last_focus_len")
        val SYNC_QUEUE = stringPreferencesKey("personal_sync_queue_json")
    }

    val settingsFlow: Flow<PtaskSettings> = context.ptaskDataStore.data.map { p ->
        val base = p[Keys.SETTINGS]?.let { runCatching { json.decodeFromString<PtaskSettings>(it) }.getOrNull() }
            ?: PtaskSettings()
        val encKey = p[Keys.AI_KEY_ENC].orEmpty()
        val aiKey = if (encKey.isNotEmpty()) SecureStore.decrypt(encKey) else base.aiKey
        base.copy(aiKey = aiKey, aiModel = PtaskConstants.normalizeAiModel(base.aiModel))
    }

    val focusFlow: Flow<FocusSession?> = context.ptaskDataStore.data.map { p ->
        p[Keys.FOCUS]?.let { runCatching { json.decodeFromString<FocusSession>(it) }.getOrNull() }
            ?.takeIf { System.currentTimeMillis() - it.createdAtMs < 12 * 3600_000L }
    }

    val chatsFlow: Flow<List<ChatConversation>> = context.ptaskDataStore.data.map { p ->
        p[Keys.CHATS]?.let { runCatching { json.decodeFromString<List<ChatConversation>>(it) }.getOrNull() }
            ?: emptyList()
    }

    val curChatFlow: Flow<String?> = context.ptaskDataStore.data.map { it[Keys.CUR_CHAT] }

    val accountFlow: Flow<AccountProfile?> = context.ptaskDataStore.data.map { p ->
        val base = p[Keys.ACCOUNT]?.let { runCatching { json.decodeFromString<AccountProfile>(it) }.getOrNull() }
            ?: return@map null
        val atEnc = p[Keys.ACCESS_TOKEN_ENC].orEmpty()
        val rtEnc = p[Keys.REFRESH_TOKEN_ENC].orEmpty()
        base.copy(
            accessToken = if (atEnc.isNotEmpty()) SecureStore.decrypt(atEnc) else base.accessToken,
            refreshToken = if (rtEnc.isNotEmpty()) SecureStore.decrypt(rtEnc) else base.refreshToken
        )
    }

    val sharedGoalsFlow: Flow<List<SharedGoal>> = context.ptaskDataStore.data.map { p ->
        p[Keys.SHARED_GOALS]?.let { runCatching { json.decodeFromString<List<SharedGoal>>(it) }.getOrNull() }
            ?: emptyList()
    }

    val habitNotifiedFlow: Flow<Map<String, String>> = context.ptaskDataStore.data.map { p ->
        p[Keys.HABIT_NOTIFIED]?.let { runCatching { json.decodeFromString<Map<String, String>>(it) }.getOrNull() }
            ?: emptyMap()
    }

    val lastFocusLenFlow: Flow<Int> = context.ptaskDataStore.data.map { it[Keys.LAST_FOCUS_LEN] ?: 25 }

    val lastViewFlow: Flow<PtaskView> = context.ptaskDataStore.data.map { p ->
        val id = p[Keys.VIEW]
        PtaskView.entries.firstOrNull { it.id == id } ?: PtaskView.TASKS
    }

    val lastFilterFlow: Flow<TaskFilter> = context.ptaskDataStore.data.map { p ->
        val id = p[Keys.FILTER]
        TaskFilter.entries.firstOrNull { it.id == id } ?: TaskFilter.TODAY
    }

    val syncQueueFlow: Flow<PersonalSyncQueue> = context.ptaskDataStore.data.map { p ->
        p[Keys.SYNC_QUEUE]?.let { runCatching { json.decodeFromString<PersonalSyncQueue>(it) }.getOrNull() }
            ?: PersonalSyncQueue()
    }

    suspend fun saveSettings(s: PtaskSettings) {
        val encAiKey = if (s.aiKey.isNotBlank()) SecureStore.encrypt(s.aiKey) else ""
        val sanitized = s.copy(aiKey = "")
        context.ptaskDataStore.edit {
            it[Keys.SETTINGS] = json.encodeToString(sanitized)
            if (encAiKey.isNotEmpty()) it[Keys.AI_KEY_ENC] = encAiKey else it.remove(Keys.AI_KEY_ENC)
        }
    }

    suspend fun saveFocus(f: FocusSession?) {
        context.ptaskDataStore.edit {
            if (f == null) it.remove(Keys.FOCUS) else it[Keys.FOCUS] = json.encodeToString(f)
        }
    }

    suspend fun saveLastFocusLen(len: Int) {
        context.ptaskDataStore.edit { it[Keys.LAST_FOCUS_LEN] = len }
    }

    suspend fun saveLastNav(view: PtaskView, filter: TaskFilter) {
        context.ptaskDataStore.edit {
            it[Keys.VIEW] = view.id
            it[Keys.FILTER] = filter.id
        }
    }

    suspend fun saveChats(chats: List<ChatConversation>, curChat: String?) {
        context.ptaskDataStore.edit {
            it[Keys.CHATS] = json.encodeToString(chats.take(30))
            if (curChat == null) it.remove(Keys.CUR_CHAT) else it[Keys.CUR_CHAT] = curChat
        }
    }

    suspend fun saveAccount(account: AccountProfile?) {
        context.ptaskDataStore.edit {
            if (account == null) {
                it.remove(Keys.ACCOUNT)
                it.remove(Keys.ACCESS_TOKEN_ENC)
                it.remove(Keys.REFRESH_TOKEN_ENC)
            } else {
                val encAt = SecureStore.encrypt(account.accessToken)
                val encRt = SecureStore.encrypt(account.refreshToken)
                it[Keys.ACCOUNT] = json.encodeToString(account.copy(accessToken = "", refreshToken = ""))
                if (encAt.isNotEmpty()) it[Keys.ACCESS_TOKEN_ENC] = encAt else it.remove(Keys.ACCESS_TOKEN_ENC)
                if (encRt.isNotEmpty()) it[Keys.REFRESH_TOKEN_ENC] = encRt else it.remove(Keys.REFRESH_TOKEN_ENC)
            }
        }
    }

    suspend fun saveSharedGoals(goals: List<SharedGoal>) {
        context.ptaskDataStore.edit { it[Keys.SHARED_GOALS] = json.encodeToString(goals) }
    }

    suspend fun saveHabitNotified(map: Map<String, String>) {
        context.ptaskDataStore.edit { it[Keys.HABIT_NOTIFIED] = json.encodeToString(map) }
    }

    suspend fun saveSyncQueue(queue: PersonalSyncQueue) {
        context.ptaskDataStore.edit { it[Keys.SYNC_QUEUE] = json.encodeToString(queue) }
    }

    suspend fun clearAll() {
        context.ptaskDataStore.edit { it.clear() }
    }
}
