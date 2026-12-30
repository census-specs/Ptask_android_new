package com.example.data

import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

/**
 * Optional Supabase REST & RPC client matching Ptask's exact `ptask` SQL schema (`sg_*` functions).
 * Reads SUPABASE_URL and SUPABASE_PUBLISHABLE_KEY from BuildConfig (.env / Secrets).
 */
class SupabaseService {
    private val baseUrl: String = BuildConfig.SUPABASE_URL.trimEnd('/')
    private val apiKey: String = BuildConfig.SUPABASE_PUBLISHABLE_KEY
    private val json = Json { ignoreUnknownKeys = true }
    private val mediaType = "application/json; charset=utf-8".toMediaType()
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    val isConfigured: Boolean get() = baseUrl.startsWith("https://") && apiKey.isNotBlank()

    fun publicUrl(slug: String): String = "ptask://join?s=$slug"

    sealed class Result<out T> {
        data class Ok<T>(val data: T) : Result<T>()
        data class Err(val message: String, val unauthorized: Boolean = false) : Result<Nothing>()
    }

    suspend fun signIn(email: String, password: String): Result<AccountProfile> = withContext(Dispatchers.IO) {
        if (!isConfigured) return@withContext Result.Err("Configure SUPABASE_URL et SUPABASE_PUBLISHABLE_KEY dans les secrets AI Studio.")
        runCatching {
            val body = buildJsonObject {
                put("email", JsonPrimitive(email.trim()))
                put("password", JsonPrimitive(password))
            }.toString().toRequestBody(mediaType)
            val req = Request.Builder()
                .url("$baseUrl/auth/v1/token?grant_type=password")
                .addHeader("apikey", apiKey)
                .post(body)
                .build()
            client.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) return@withContext Result.Err(mapAuthError(raw), res.code == 401)
                val root = json.parseToJsonElement(raw).jsonObject
                Result.Ok(parseSession(root) ?: return@withContext Result.Err("Réponse invalide"))
            }
        }.getOrElse { Result.Err("Pas de connexion internet") }
    }

    suspend fun refreshSession(refreshToken: String): Result<AccountProfile> = withContext(Dispatchers.IO) {
        if (!isConfigured || refreshToken.isBlank()) {
            return@withContext Result.Err("Session expirée : reconnecte-toi", unauthorized = true)
        }
        runCatching {
            val body = buildJsonObject {
                put("refresh_token", JsonPrimitive(refreshToken))
            }.toString().toRequestBody(mediaType)
            val req = Request.Builder()
                .url("$baseUrl/auth/v1/token?grant_type=refresh_token")
                .addHeader("apikey", apiKey)
                .post(body)
                .build()
            client.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) return@withContext Result.Err("Session expirée : reconnecte-toi", unauthorized = true)
                val root = json.parseToJsonElement(raw).jsonObject
                Result.Ok(parseSession(root) ?: return@withContext Result.Err("Session invalide", unauthorized = true))
            }
        }.getOrElse { Result.Err("Pas de connexion internet") }
    }

    suspend fun signUp(
        firstName: String,
        lastName: String,
        username: String,
        email: String,
        phone: String,
        password: String
    ): Result<AccountProfile?> = withContext(Dispatchers.IO) {
        if (!isConfigured) return@withContext Result.Err("Configure SUPABASE_URL et SUPABASE_PUBLISHABLE_KEY dans les secrets AI Studio.")
        runCatching {
            val body = buildJsonObject {
                put("email", JsonPrimitive(email.trim()))
                put("password", JsonPrimitive(password))
                put("data", buildJsonObject {
                    put("ptask", buildJsonObject {
                        put("firstName", JsonPrimitive(firstName))
                        put("lastName", JsonPrimitive(lastName))
                        put("username", JsonPrimitive(username))
                        put("phone", JsonPrimitive(phone))
                    })
                })
            }.toString().toRequestBody(mediaType)
            val req = Request.Builder()
                .url("$baseUrl/auth/v1/signup")
                .addHeader("apikey", apiKey)
                .post(body)
                .build()
            client.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) return@withContext Result.Err(mapAuthError(raw))
                val root = json.parseToJsonElement(raw).jsonObject
                val session = parseSession(root)
                Result.Ok(session) // null if email confirmation is required
            }
        }.getOrElse { Result.Err("Pas de connexion internet") }
    }

    suspend fun resetPassword(email: String): Result<Unit> = withContext(Dispatchers.IO) {
        if (!isConfigured) return@withContext Result.Err("Synchronisation non configurée.")
        runCatching {
            val body = buildJsonObject { put("email", JsonPrimitive(email.trim())) }
                .toString().toRequestBody(mediaType)
            val req = Request.Builder()
                .url("$baseUrl/auth/v1/recover")
                .addHeader("apikey", apiKey)
                .post(body)
                .build()
            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return@withContext Result.Err(mapAuthError(res.body?.string().orEmpty()))
                Result.Ok(Unit)
            }
        }.getOrElse { Result.Err("Pas de connexion internet") }
    }

    suspend fun rpc(token: String?, fn: String, params: JsonObject = buildJsonObject {}): Result<String> =
        withContext(Dispatchers.IO) {
            if (!isConfigured) return@withContext Result.Err("Synchronisation non configurée.")
            runCatching {
                val req = Request.Builder()
                    .url("$baseUrl/rest/v1/rpc/$fn")
                    .addHeader("apikey", apiKey)
                    .addHeader("Content-Profile", "ptask")
                    .addHeader("Accept-Profile", "ptask")
                    .apply { if (!token.isNullOrBlank()) addHeader("Authorization", "Bearer $token") }
                    .post(params.toString().toRequestBody(mediaType))
                    .build()
                client.newCall(req).execute().use { res ->
                    val raw = res.body?.string().orEmpty()
                    if (!res.isSuccessful) {
                        val isAuthErr = res.code == 401 ||
                            raw.contains("jwt expired", ignoreCase = true) ||
                            raw.contains("invalid jwt", ignoreCase = true) ||
                            raw.contains("permission denied for function", ignoreCase = true)
                        return@withContext Result.Err(mapAuthError(raw), unauthorized = isAuthErr)
                    }
                    Result.Ok(raw)
                }
            }.getOrElse { Result.Err("Connexion nécessaire pour les objectifs partagés") }
        }

    suspend fun fetchSharedGoals(token: String): Result<List<SharedGoal>> {
        return when (val r = rpc(token, "sg_mine")) {
            is Result.Ok -> runCatching {
                val arr = json.parseToJsonElement(r.data).jsonArray
                Result.Ok(arr.map { parseSharedGoal(it.jsonObject) })
            }.getOrElse { Result.Err("Erreur de lecture des objectifs partagés") }
            is Result.Err -> r
        }
    }

    suspend fun fetchPublicSharedGoal(slug: String): Result<SharedGoal> {
        val params = buildJsonObject { put("p_slug", JsonPrimitive(slug)) }
        return when (val r = rpc(null, "sg_public", params)) {
            is Result.Ok -> runCatching {
                val el = json.parseToJsonElement(r.data)
                if (el is JsonNull) Result.Err("Objectif introuvable")
                else Result.Ok(parseSharedGoal(el.jsonObject))
            }.getOrElse { Result.Err("Objectif introuvable") }
            is Result.Err -> r
        }
    }

    suspend fun callSharedGoalRpc(token: String, fn: String, params: JsonObject): Result<SharedGoal?> {
        return when (val r = rpc(token, fn, params)) {
            is Result.Ok -> runCatching {
                val trimmed = r.data.trim()
                if (trimmed.isEmpty() || trimmed == "null") {
                    Result.Ok(null)
                } else {
                    val el = json.parseToJsonElement(trimmed)
                    if (el is JsonNull) Result.Ok(null)
                    else Result.Ok(parseSharedGoal(el.jsonObject))
                }
            }.getOrElse { Result.Err("Réponse inattendue du serveur") }
            is Result.Err -> r
        }
    }

    suspend fun callVoidRpc(token: String, fn: String, params: JsonObject): Result<Unit> {
        return when (val r = rpc(token, fn, params)) {
            is Result.Ok -> Result.Ok(Unit)
            is Result.Err -> r
        }
    }

    fun parseSharedGoal(obj: JsonObject): SharedGoal {
        val members = (obj["members"] as? JsonArray)?.map {
            val m = it.jsonObject
            SharedMember(
                userId = m["user_id"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                name = m["name"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                role = m["role"]?.jsonPrimitive?.contentOrNull ?: "member",
                validated = m["validated"]?.jsonPrimitive?.intOrNull ?: 0
            )
        } ?: emptyList()
        val tasks = (obj["tasks"] as? JsonArray)?.map {
            val t = it.jsonObject
            SharedTask(
                id = t["id"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                title = t["title"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                notes = t["notes"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                dur = t["dur"]?.jsonPrimitive?.intOrNull,
                assigneeId = t["assignee_id"]?.jsonPrimitive?.contentOrNull,
                assigneeName = t["assignee_name"]?.jsonPrimitive?.contentOrNull,
                status = t["status"]?.jsonPrimitive?.contentOrNull ?: "todo",
                note = t["note"]?.jsonPrimitive?.contentOrNull.orEmpty()
            )
        } ?: emptyList()
        return SharedGoal(
            id = obj["id"]?.jsonPrimitive?.contentOrNull ?: obj["slug"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            slug = obj["slug"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            name = obj["name"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            description = obj["description"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            color = obj["color"]?.jsonPrimitive?.contentOrNull?.takeIf { PtaskLogic.okColor(it) } ?: "#65558F",
            due = obj["due"]?.jsonPrimitive?.contentOrNull,
            capacity = obj["capacity"]?.jsonPrimitive?.intOrNull ?: 2,
            status = obj["status"]?.jsonPrimitive?.contentOrNull ?: "open",
            doneAt = obj["done_at"]?.jsonPrimitive?.contentOrNull,
            role = obj["role"]?.jsonPrimitive?.contentOrNull ?: "member",
            members = members,
            tasks = tasks
        )
    }

    // ---- Personal Cloud Synchronization (ptask.* tables) ----
    private fun nowIsoUtc(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US)
        sdf.timeZone = TimeZone.getTimeZone("UTC")
        return sdf.format(Date())
    }

    private fun enc(value: String): String = URLEncoder.encode(value, "UTF-8")

    private fun cleanDate(s: String?): JsonElement =
        s?.trim()?.takeIf { PtaskLogic.okDate(it) }?.let(::JsonPrimitive) ?: JsonNull

    private fun cleanOptText(s: String?, maxLen: Int = 500): JsonElement =
        s?.trim()?.takeIf { it.isNotEmpty() }?.take(maxLen)?.let(::JsonPrimitive) ?: JsonNull

    private fun cleanOptTime(s: String?): JsonElement =
        s?.trim()?.takeIf { PtaskLogic.okTime(it) }?.let(::JsonPrimitive) ?: JsonNull

    private fun isAuthError(code: Int, raw: String): Boolean =
        code == 401 ||
            raw.contains("jwt expired", ignoreCase = true) ||
            raw.contains("invalid jwt", ignoreCase = true) ||
            raw.contains("permission denied", ignoreCase = true)

    private suspend fun restGet(token: String, pathAndQuery: String): Result<JsonArray> =
        withContext(Dispatchers.IO) {
            if (!isConfigured) return@withContext Result.Err("Synchronisation non configurée.")
            runCatching {
                val req = Request.Builder()
                    .url("$baseUrl/rest/v1/$pathAndQuery")
                    .addHeader("apikey", apiKey)
                    .addHeader("Accept-Profile", "ptask")
                    .addHeader("Authorization", "Bearer $token")
                    .get()
                    .build()
                client.newCall(req).execute().use { res ->
                    val raw = res.body?.string().orEmpty()
                    if (!res.isSuccessful) {
                        return@withContext Result.Err(mapAuthError(raw), unauthorized = isAuthError(res.code, raw))
                    }
                    val trimmed = raw.trim()
                    if (trimmed.isEmpty() || trimmed == "null") Result.Ok(JsonArray(emptyList()))
                    else Result.Ok(json.parseToJsonElement(trimmed).jsonArray)
                }
            }.getOrElse { Result.Err("Erreur réseau pendant la synchronisation") }
        }

    private suspend fun restUpsert(token: String, table: String, rows: List<JsonObject>): Result<Unit> =
        withContext(Dispatchers.IO) {
            if (rows.isEmpty()) return@withContext Result.Ok(Unit)
            if (!isConfigured) return@withContext Result.Err("Synchronisation non configurée.")
            runCatching {
                rows.chunked(120).forEach { chunk ->
                    val payload = JsonArray(chunk).toString().toRequestBody(mediaType)
                    val req = Request.Builder()
                        .url("$baseUrl/rest/v1/$table")
                        .addHeader("apikey", apiKey)
                        .addHeader("Content-Profile", "ptask")
                        .addHeader("Accept-Profile", "ptask")
                        .addHeader("Authorization", "Bearer $token")
                        .addHeader("Prefer", "resolution=merge-duplicates,return=minimal")
                        .post(payload)
                        .build()
                    client.newCall(req).execute().use { res ->
                        val raw = res.body?.string().orEmpty()
                        if (!res.isSuccessful) {
                            return@withContext Result.Err(mapAuthError(raw), unauthorized = isAuthError(res.code, raw))
                        }
                    }
                }
                Result.Ok(Unit)
            }.getOrElse { Result.Err("Erreur réseau pendant l'envoi des données") }
        }

    private suspend fun restSoftDelete(
        token: String,
        userId: String,
        table: String,
        keyCol: String,
        keys: Collection<String>,
        nowIso: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (keys.isEmpty()) return@withContext Result.Ok(Unit)
        if (!isConfigured) return@withContext Result.Err("Synchronisation non configurée.")
        runCatching {
            val bodyJson = buildJsonObject {
                put("deleted_at", JsonPrimitive(nowIso))
                put("updated_at", JsonPrimitive(nowIso))
            }.toString()
            keys.distinct().chunked(80).forEach { chunk ->
                val inExpr = chunk.joinToString(",") { "\"${it.replace("\"", "")}\"" }
                val url = "$baseUrl/rest/v1/$table?user_id=eq.${enc(userId)}&$keyCol=in.(${enc(inExpr)})"
                val req = Request.Builder()
                    .url(url)
                    .addHeader("apikey", apiKey)
                    .addHeader("Content-Profile", "ptask")
                    .addHeader("Accept-Profile", "ptask")
                    .addHeader("Authorization", "Bearer $token")
                    .addHeader("Prefer", "return=minimal")
                    .patch(bodyJson.toRequestBody(mediaType))
                    .build()
                client.newCall(req).execute().use { res ->
                    val raw = res.body?.string().orEmpty()
                    if (!res.isSuccessful) {
                        return@withContext Result.Err(mapAuthError(raw), unauthorized = isAuthError(res.code, raw))
                    }
                }
            }
            Result.Ok(Unit)
        }.getOrElse { Result.Err("Erreur réseau pendant la suppression distante") }
    }

    suspend fun fetchPersonalSnapshot(token: String, userId: String): Result<PersonalCloudSnapshot> {
        val u = enc(userId)
        val gRes = restGet(token, "groups?user_id=eq.$u&select=id,name,color,deleted_at&limit=1000")
        if (gRes is Result.Err) return gRes
        val oRes = restGet(token, "goals?user_id=eq.$u&select=id,name,color,icon,due,deleted_at&limit=1000")
        if (oRes is Result.Err) return oRes
        val tRes = restGet(
            token,
            "tasks?user_id=eq.$u&select=id,title,notes,group_id,goal_id,priority,due,time_at,dur,remind,notified,repeat,focus_date,spawned,done,done_at,created_on,spent_min,subtasks,deleted_at&limit=5000"
        )
        if (tRes is Result.Err) return tRes
        val hRes = restGet(token, "habits?user_id=eq.$u&select=id,name,icon,color,days,freq,goal_id,remind,deleted_at&limit=1000")
        if (hRes is Result.Err) return hRes
        val rRes = restGet(token, "reviews?user_id=eq.$u&select=day,note,mood,focus_min,week_intent,week_done,deleted_at&limit=2000")
        if (rRes is Result.Err) return rRes
        val sRes = restGet(
            token,
            "settings?user_id=eq.$u&select=theme,seed,notif,max_daily,cap_min,work_start,work_end,streak_alert,streak_time,sunday_alert,sunday_time&limit=1"
        )
        if (sRes is Result.Err) return sRes

        return runCatching {
            val groups = mutableListOf<GroupItem>()
            val deletedGroups = mutableSetOf<String>()
            (gRes as Result.Ok).data.forEach { el ->
                val o = el.jsonObject
                val id = o["id"]?.jsonPrimitive?.contentOrNull.orEmpty()
                if (id.isBlank()) return@forEach
                if (o["deleted_at"].isNonNullJson()) {
                    deletedGroups.add(id)
                } else {
                    val col = o["color"]?.jsonPrimitive?.contentOrNull?.takeIf { PtaskLogic.okColor(it) } ?: PtaskConstants.COLORS[0]
                    groups.add(GroupItem(id = id, name = o["name"]?.jsonPrimitive?.contentOrNull.orEmpty().take(60), color = col))
                }
            }

            val goals = mutableListOf<GoalItem>()
            val deletedGoals = mutableSetOf<String>()
            (oRes as Result.Ok).data.forEach { el ->
                val o = el.jsonObject
                val id = o["id"]?.jsonPrimitive?.contentOrNull.orEmpty()
                if (id.isBlank()) return@forEach
                if (o["deleted_at"].isNonNullJson()) {
                    deletedGoals.add(id)
                } else {
                    val col = o["color"]?.jsonPrimitive?.contentOrNull?.takeIf { PtaskLogic.okColor(it) } ?: PtaskConstants.COLORS[0]
                    goals.add(
                        GoalItem(
                            id = id,
                            name = o["name"]?.jsonPrimitive?.contentOrNull.orEmpty().take(80),
                            color = col,
                            icon = o["icon"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } ?: "target",
                            due = o["due"]?.jsonPrimitive?.contentOrNull?.takeIf { PtaskLogic.okDate(it) }
                        )
                    )
                }
            }

            val tasks = mutableListOf<TaskItem>()
            val deletedTasks = mutableSetOf<String>()
            (tRes as Result.Ok).data.forEach { el ->
                val o = el.jsonObject
                val id = o["id"]?.jsonPrimitive?.contentOrNull.orEmpty()
                if (id.isBlank()) return@forEach
                if (o["deleted_at"].isNonNullJson()) {
                    deletedTasks.add(id)
                } else {
                    val subs = parseSubTasks(o["subtasks"])
                    tasks.add(
                        TaskItem(
                            id = id,
                            title = o["title"]?.jsonPrimitive?.contentOrNull.orEmpty().take(200),
                            notes = o["notes"]?.jsonPrimitive?.contentOrNull.orEmpty().take(2000),
                            groupId = o["group_id"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() },
                            goalId = o["goal_id"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() },
                            priority = (o["priority"]?.jsonPrimitive?.intOrNull ?: 0).coerceIn(0, 2),
                            due = o["due"]?.jsonPrimitive?.contentOrNull?.takeIf { PtaskLogic.okDate(it) },
                            time = o["time_at"]?.jsonPrimitive?.contentOrNull?.takeIf { PtaskLogic.okTime(it) },
                            dur = o["dur"]?.jsonPrimitive?.intOrNull?.takeIf { it in 1..1440 },
                            remind = o["remind"]?.jsonPrimitive?.contentOrNull?.takeIf { PtaskLogic.okTime(it) },
                            notified = o["notified"]?.jsonPrimitive?.contentOrNull?.takeIf { PtaskLogic.okDate(it) },
                            repeat = o["repeat"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } ?: "none",
                            focusDate = o["focus_date"]?.jsonPrimitive?.contentOrNull?.takeIf { PtaskLogic.okDate(it) },
                            spawned = o["spawned"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() },
                            done = o["done"]?.jsonPrimitive?.booleanOrNull ?: false,
                            doneAt = o["done_at"]?.jsonPrimitive?.contentOrNull?.takeIf { PtaskLogic.okDate(it) },
                            createdAt = o["created_on"]?.jsonPrimitive?.contentOrNull?.takeIf { PtaskLogic.okDate(it) } ?: "",
                            spent = o["spent_min"]?.jsonPrimitive?.intOrNull?.coerceAtLeast(0),
                            subtasks = subs
                        )
                    )
                }
            }

            val habits = mutableListOf<HabitItem>()
            val deletedHabits = mutableSetOf<String>()
            (hRes as Result.Ok).data.forEach { el ->
                val o = el.jsonObject
                val id = o["id"]?.jsonPrimitive?.contentOrNull.orEmpty()
                if (id.isBlank()) return@forEach
                if (o["deleted_at"].isNonNullJson()) {
                    deletedHabits.add(id)
                } else {
                    val col = o["color"]?.jsonPrimitive?.contentOrNull?.takeIf { PtaskLogic.okColor(it) } ?: PtaskConstants.COLORS[0]
                    habits.add(
                        HabitItem(
                            id = id,
                            name = o["name"]?.jsonPrimitive?.contentOrNull.orEmpty().take(80),
                            icon = o["icon"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } ?: "target",
                            color = col,
                            days = parseHabitDays(o["days"]),
                            freq = parseHabitFreq(o["freq"]),
                            goalId = o["goal_id"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() },
                            remind = o["remind"]?.jsonPrimitive?.contentOrNull?.takeIf { PtaskLogic.okTime(it) }
                        )
                    )
                }
            }

            val reviews = linkedMapOf<String, DayReview>()
            val deletedReviews = mutableSetOf<String>()
            (rRes as Result.Ok).data.forEach { el ->
                val o = el.jsonObject
                val day = o["day"]?.jsonPrimitive?.contentOrNull.orEmpty()
                if (!PtaskLogic.okDate(day)) return@forEach
                if (o["deleted_at"].isNonNullJson()) {
                    deletedReviews.add(day)
                } else {
                    val mood = (o["mood"]?.jsonPrimitive?.intOrNull ?: 0).coerceIn(0, 3)
                    reviews[day] = DayReview(
                        note = o["note"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                        mood = mood,
                        focus = (o["focus_min"]?.jsonPrimitive?.intOrNull ?: 0).coerceIn(0, 1440),
                        intent = o["week_intent"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                        wk = o["week_done"]?.jsonPrimitive?.booleanOrNull ?: false,
                        emoji = PtaskConstants.moodFor(null, mood)?.key.orEmpty()
                    )
                }
            }

            val settingsObj = (sRes as Result.Ok).data.firstOrNull()?.jsonObject
            val settingsPatch = settingsObj?.let { o ->
                val ws = o["work_start"]?.jsonPrimitive?.contentOrNull?.takeIf { PtaskLogic.okTime(it) } ?: "08:00"
                val we = o["work_end"]?.jsonPrimitive?.contentOrNull?.takeIf {
                    PtaskLogic.okTime(it) && PtaskLogic.tmin(it) > PtaskLogic.tmin(ws)
                } ?: "18:00"
                CloudSettingsPatch(
                    theme = if (o["theme"]?.jsonPrimitive?.contentOrNull == "dark") "dark" else "light",
                    seed = o["seed"]?.jsonPrimitive?.contentOrNull?.takeIf { PtaskLogic.okColor(it) } ?: "#65558F",
                    notif = o["notif"]?.jsonPrimitive?.booleanOrNull ?: false,
                    maxDaily = (o["max_daily"]?.jsonPrimitive?.intOrNull ?: 6).coerceIn(1, 20),
                    capMin = (o["cap_min"]?.jsonPrimitive?.intOrNull ?: 480).coerceIn(60, 960),
                    workStart = ws,
                    workEnd = we,
                    streakAlert = o["streak_alert"]?.jsonPrimitive?.booleanOrNull ?: true,
                    streakTime = o["streak_time"]?.jsonPrimitive?.contentOrNull?.takeIf { PtaskLogic.okTime(it) } ?: "20:00",
                    sundayAlert = o["sunday_alert"]?.jsonPrimitive?.booleanOrNull ?: true,
                    sundayTime = o["sunday_time"]?.jsonPrimitive?.contentOrNull?.takeIf { PtaskLogic.okTime(it) } ?: "18:00"
                )
            }

            Result.Ok(
                PersonalCloudSnapshot(
                    groups = groups,
                    deletedGroupIds = deletedGroups,
                    goals = goals,
                    deletedGoalIds = deletedGoals,
                    tasks = tasks,
                    deletedTaskIds = deletedTasks,
                    habits = habits,
                    deletedHabitIds = deletedHabits,
                    reviews = reviews,
                    deletedReviewDays = deletedReviews,
                    settings = settingsPatch
                )
            )
        }.getOrElse { Result.Err("Erreur de lecture des données synchronisées") }
    }

    suspend fun pushPersonalChanges(
        token: String,
        userId: String,
        groups: List<GroupItem>,
        deletedGroupIds: Set<String>,
        goals: List<GoalItem>,
        deletedGoalIds: Set<String>,
        tasks: List<TaskItem>,
        deletedTaskIds: Set<String>,
        habits: List<HabitItem>,
        deletedHabitIds: Set<String>,
        reviews: Map<String, DayReview>,
        deletedReviewDays: Set<String>,
        settings: PtaskSettings?,
        validGroupIds: Set<String>,
        validGoalIds: Set<String>
    ): Result<Unit> {
        val now = nowIsoUtc()

        if (groups.isNotEmpty()) {
            val rows = groups.map { g ->
                buildJsonObject {
                    put("id", JsonPrimitive(g.id))
                    put("user_id", JsonPrimitive(userId))
                    put("name", JsonPrimitive(g.name.take(60)))
                    put("color", JsonPrimitive(if (PtaskLogic.okColor(g.color)) g.color else PtaskConstants.COLORS[0]))
                    put("updated_at", JsonPrimitive(now))
                    put("deleted_at", JsonNull)
                }
            }
            val r = restUpsert(token, "groups", rows)
            if (r is Result.Err) return r
        }

        if (goals.isNotEmpty()) {
            val rows = goals.map { g ->
                buildJsonObject {
                    put("id", JsonPrimitive(g.id))
                    put("user_id", JsonPrimitive(userId))
                    put("name", JsonPrimitive(g.name.take(80)))
                    put("color", JsonPrimitive(if (PtaskLogic.okColor(g.color)) g.color else PtaskConstants.COLORS[0]))
                    put("icon", JsonPrimitive(g.icon.ifBlank { "target" }))
                    put("due", cleanDate(g.due))
                    put("updated_at", JsonPrimitive(now))
                    put("deleted_at", JsonNull)
                }
            }
            val r = restUpsert(token, "goals", rows)
            if (r is Result.Err) return r
        }

        if (tasks.isNotEmpty()) {
            val rows = tasks.map { t ->
                val safeGroup = t.groupId?.takeIf { it in validGroupIds }
                val safeGoal = t.goalId?.takeIf { it in validGoalIds }
                buildJsonObject {
                    put("id", JsonPrimitive(t.id))
                    put("user_id", JsonPrimitive(userId))
                    put("title", JsonPrimitive(t.title.take(200)))
                    put("notes", JsonPrimitive(t.notes.take(2000)))
                    put("group_id", safeGroup?.let(::JsonPrimitive) ?: JsonNull)
                    put("goal_id", safeGoal?.let(::JsonPrimitive) ?: JsonNull)
                    put("priority", JsonPrimitive(t.priority.coerceIn(0, 2)))
                    put("due", cleanDate(t.due))
                    put("time_at", cleanOptTime(t.time))
                    put("dur", t.dur?.takeIf { it in 1..1440 }?.let(::JsonPrimitive) ?: JsonNull)
                    put("remind", cleanOptTime(t.remind))
                    put("notified", cleanDate(t.notified))
                    put("repeat", JsonPrimitive(t.repeat.ifBlank { "none" }))
                    put("focus_date", cleanDate(t.focusDate))
                    put("spawned", cleanOptText(t.spawned, 120))
                    put("done", JsonPrimitive(t.done))
                    put("done_at", cleanDate(t.doneAt))
                    put("created_on", cleanDate(t.createdAt))
                    put("spent_min", t.spent?.takeIf { it >= 0 }?.let(::JsonPrimitive) ?: JsonNull)
                    put("subtasks", buildJsonArray {
                        t.subtasks.forEach { st ->
                            add(buildJsonObject {
                                put("id", JsonPrimitive(st.id))
                                put("title", JsonPrimitive(st.title))
                                put("done", JsonPrimitive(st.done))
                            })
                        }
                    })
                    put("updated_at", JsonPrimitive(now))
                    put("deleted_at", JsonNull)
                }
            }
            val r = restUpsert(token, "tasks", rows)
            if (r is Result.Err) return r
        }

        if (habits.isNotEmpty()) {
            val rows = habits.map { h ->
                val safeGoal = h.goalId?.takeIf { it in validGoalIds }
                buildJsonObject {
                    put("id", JsonPrimitive(h.id))
                    put("user_id", JsonPrimitive(userId))
                    put("name", JsonPrimitive(h.name.take(80)))
                    put("icon", JsonPrimitive(h.icon.ifBlank { "target" }))
                    put("color", JsonPrimitive(if (PtaskLogic.okColor(h.color)) h.color else PtaskConstants.COLORS[0]))
                    put("days", buildJsonObject {
                        h.days.forEach { (k, v) -> put(k, JsonPrimitive(v)) }
                    })
                    put("freq", buildJsonArray {
                        h.freq.filter { it in 0..6 }.distinct().forEach { add(JsonPrimitive(it)) }
                    })
                    put("goal_id", safeGoal?.let(::JsonPrimitive) ?: JsonNull)
                    put("remind", cleanOptTime(h.remind))
                    put("updated_at", JsonPrimitive(now))
                    put("deleted_at", JsonNull)
                }
            }
            val r = restUpsert(token, "habits", rows)
            if (r is Result.Err) return r
        }

        if (reviews.isNotEmpty()) {
            val rows = reviews.entries.mapNotNull { (day, rev) ->
                if (!PtaskLogic.okDate(day)) return@mapNotNull null
                buildJsonObject {
                    put("user_id", JsonPrimitive(userId))
                    put("day", JsonPrimitive(day))
                    put("note", JsonPrimitive(rev.note.take(2000)))
                    put("mood", JsonPrimitive(rev.mood.coerceIn(0, 3)))
                    put("focus_min", JsonPrimitive(rev.focus.coerceIn(0, 1440)))
                    put("week_intent", JsonPrimitive(rev.intent.take(400)))
                    put("week_done", JsonPrimitive(rev.wk))
                    put("updated_at", JsonPrimitive(now))
                    put("deleted_at", JsonNull)
                }
            }
            val r = restUpsert(token, "reviews", rows)
            if (r is Result.Err) return r
        }

        if (settings != null) {
            val row = buildJsonObject {
                put("user_id", JsonPrimitive(userId))
                put("theme", JsonPrimitive(if (settings.theme == "dark") "dark" else "light"))
                put("seed", JsonPrimitive(if (PtaskLogic.okColor(settings.seed)) settings.seed else "#65558F"))
                put("notif", JsonPrimitive(settings.notif))
                put("max_daily", JsonPrimitive(settings.maxDaily.coerceIn(1, 20)))
                put("cap_min", JsonPrimitive(settings.capMin.coerceIn(60, 960)))
                put("work_start", JsonPrimitive(if (PtaskLogic.okTime(settings.workStart)) settings.workStart else "08:00"))
                put("work_end", JsonPrimitive(if (PtaskLogic.okTime(settings.workEnd)) settings.workEnd else "18:00"))
                put("streak_alert", JsonPrimitive(settings.streakAlert))
                put("streak_time", JsonPrimitive(if (PtaskLogic.okTime(settings.streakTime)) settings.streakTime else "20:00"))
                put("sunday_alert", JsonPrimitive(settings.sundayAlert))
                put("sunday_time", JsonPrimitive(if (PtaskLogic.okTime(settings.sundayTime)) settings.sundayTime else "18:00"))
                put("updated_at", JsonPrimitive(now))
            }
            val r = restUpsert(token, "settings", listOf(row))
            if (r is Result.Err) return r
        }

        // Soft deletes in reverse dependency order
        if (deletedReviewDays.isNotEmpty()) {
            val r = restSoftDelete(token, userId, "reviews", "day", deletedReviewDays.filter { PtaskLogic.okDate(it) }, now)
            if (r is Result.Err) return r
        }
        if (deletedHabitIds.isNotEmpty()) {
            val r = restSoftDelete(token, userId, "habits", "id", deletedHabitIds, now)
            if (r is Result.Err) return r
        }
        if (deletedTaskIds.isNotEmpty()) {
            val r = restSoftDelete(token, userId, "tasks", "id", deletedTaskIds, now)
            if (r is Result.Err) return r
        }
        if (deletedGoalIds.isNotEmpty()) {
            val r = restSoftDelete(token, userId, "goals", "id", deletedGoalIds, now)
            if (r is Result.Err) return r
        }
        if (deletedGroupIds.isNotEmpty()) {
            val r = restSoftDelete(token, userId, "groups", "id", deletedGroupIds, now)
            if (r is Result.Err) return r
        }

        return Result.Ok(Unit)
    }

    private fun JsonElement?.isNonNullJson(): Boolean =
        this != null && this !is JsonNull && this.toString() != "null"

    private fun parseSubTasks(el: JsonElement?): List<SubTask> {
        val arr = when (el) {
            is JsonArray -> el
            is JsonPrimitive -> if (el.isString) runCatching { json.parseToJsonElement(el.content).jsonArray }.getOrNull() else null
            else -> null
        } ?: return emptyList()
        return arr.mapNotNull { item ->
            runCatching {
                val o = item.jsonObject
                val id = o["id"]?.jsonPrimitive?.contentOrNull ?: PtaskLogic.uid()
                val title = o["title"]?.jsonPrimitive?.contentOrNull.orEmpty()
                if (title.isBlank()) null
                else SubTask(id = id, title = title, done = o["done"]?.jsonPrimitive?.booleanOrNull ?: false)
            }.getOrNull()
        }
    }

    private fun parseHabitDays(el: JsonElement?): Map<String, Boolean> {
        val obj = when (el) {
            is JsonObject -> el
            is JsonPrimitive -> if (el.isString) runCatching { json.parseToJsonElement(el.content).jsonObject }.getOrNull() else null
            else -> null
        } ?: return emptyMap()
        return buildMap {
            obj.forEach { (k, v) ->
                val done = (v as? JsonPrimitive)?.booleanOrNull ?: false
                if (done) put(k, true)
            }
        }
    }

    private fun parseHabitFreq(el: JsonElement?): List<Int> {
        val arr = when (el) {
            is JsonArray -> el
            is JsonPrimitive -> if (el.isString) runCatching { json.parseToJsonElement(el.content).jsonArray }.getOrNull() else null
            else -> null
        } ?: return listOf(0, 1, 2, 3, 4, 5, 6)
        return arr.mapNotNull { (it as? JsonPrimitive)?.intOrNull?.takeIf { d -> d in 0..6 } }
            .distinct()
            .ifEmpty { listOf(0, 1, 2, 3, 4, 5, 6) }
    }

    private fun parseSession(root: JsonObject): AccountProfile? {
        val token = root["access_token"]?.jsonPrimitive?.contentOrNull.orEmpty()
        val user = root["user"]?.jsonObject ?: return null
        if (token.isBlank()) return null
        val refresh = root["refresh_token"]?.jsonPrimitive?.contentOrNull.orEmpty()
        val expiresIn = root["expires_in"]?.jsonPrimitive?.longOrNull ?: 3600L
        val expiresAtMs = root["expires_at"]?.jsonPrimitive?.longOrNull?.let { it * 1000L }
            ?: (System.currentTimeMillis() + expiresIn * 1000L)
        return parseUser(user, token, refresh, expiresAtMs)
    }

    private fun parseUser(user: JsonObject, token: String, refresh: String, expiresAtMs: Long): AccountProfile {
        val m = user["user_metadata"] as? JsonObject
        val p = m?.get("ptask") as? JsonObject
        val full = m?.get("full_name")?.jsonPrimitive?.contentOrNull.orEmpty()
        return AccountProfile(
            userId = user["id"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            firstName = p?.get("firstName")?.jsonPrimitive?.contentOrNull
                ?: full.split(" ").firstOrNull().orEmpty(),
            lastName = p?.get("lastName")?.jsonPrimitive?.contentOrNull
                ?: full.split(" ").drop(1).joinToString(" "),
            username = p?.get("username")?.jsonPrimitive?.contentOrNull.orEmpty(),
            email = user["email"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            phone = p?.get("phone")?.jsonPrimitive?.contentOrNull.orEmpty(),
            accessToken = token,
            refreshToken = refresh,
            expiresAtMs = expiresAtMs
        )
    }

    private fun mapAuthError(raw: String): String {
        val lower = raw.lowercase()
        return when {
            "invalid login" in lower -> "E-mail ou mot de passe incorrect"
            "not confirmed" in lower -> "E-mail pas encore confirmé : ouvre le lien reçu par mail"
            "already registered" in lower || "already exists" in lower -> "Un compte existe déjà avec cet e-mail"
            "rate limit" in lower || "too many" in lower -> "Trop de tentatives : réessaie dans quelques minutes"
            "network" in lower || "failed to" in lower -> "Pas de connexion internet"
            "weak" in lower || "at least" in lower -> "Mot de passe trop faible (6 caractères minimum)"
            "jwt expired" in lower || "invalid jwt" in lower || "permission denied for function" in lower ->
                "Session expirée : reconnecte-toi"
            "complet" in lower || "capacity" in lower -> "Cet objectif a atteint son nombre maximum de membres"
            "introuvable" in lower || "not found" in lower -> "Élément introuvable ou supprimé"
            "déjà" in lower && "pris" in lower -> "Cette tâche est déjà prise par un autre membre"
            else -> runCatching {
                val o = json.parseToJsonElement(raw).jsonObject
                o["msg"]?.jsonPrimitive?.contentOrNull
                    ?: o["message"]?.jsonPrimitive?.contentOrNull
                    ?: o["error_description"]?.jsonPrimitive?.contentOrNull
                    ?: o["hint"]?.jsonPrimitive?.contentOrNull
                    ?: "Une erreur est survenue"
            }.getOrDefault("Une erreur est survenue")
        }
    }
}
