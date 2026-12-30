package com.example.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * Direct end-user API key Gemini assistant matching Ptask v1.8+.
 * Uses ONLY the key entered by the user inside Settings > Assistant IA.
 */
class GeminiAssistantService {
    private val json = Json { ignoreUnknownKeys = true }
    private val mediaType = "application/json; charset=utf-8".toMediaType()
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    data class ToolCall(val name: String, val args: JsonObject)
    data class ToolExecutionResult(val ok: Boolean, val msg: String)

    private fun declarations(): JsonArray = buildJsonArray {
        fun decl(name: String, desc: String, props: JsonObject, req: List<String> = emptyList()) {
            add(buildJsonObject {
                put("name", JsonPrimitive(name))
                put("description", JsonPrimitive(desc))
                put("parameters", buildJsonObject {
                    put("type", JsonPrimitive("OBJECT"))
                    put("properties", props)
                    if (req.isNotEmpty()) put("required", buildJsonArray { req.forEach { add(JsonPrimitive(it)) } })
                })
            })
        }
        fun prop(type: String, desc: String? = null) = buildJsonObject {
            put("type", JsonPrimitive(type))
            if (desc != null) put("description", JsonPrimitive(desc))
        }

        decl("add_task", "Crée une nouvelle tâche dans la liste", buildJsonObject {
            put("title", prop("STRING", "Titre de la tâche"))
            put("date", prop("STRING", "Date AAAA-MM-JJ (facultatif)"))
            put("time", prop("STRING", "Heure HH:MM (facultatif)"))
            put("minutes", prop("INTEGER", "Durée estimée en minutes (facultatif)"))
            put("group", prop("STRING", "Nom du groupe existant (facultatif)"))
            put("goal", prop("STRING", "Nom de l’objectif existant à lier (facultatif)"))
            put("priority", prop("INTEGER", "0 basse, 1 moyenne, 2 haute"))
            put("notes", prop("STRING"))
        }, listOf("title"))

        decl("update_task", "Modifie une tâche existante", buildJsonObject {
            put("task", prop("STRING", "id ou titre de la tâche"))
            put("title", prop("STRING"))
            put("date", prop("STRING"))
            put("time", prop("STRING"))
            put("minutes", prop("INTEGER"))
            put("notes", prop("STRING"))
        }, listOf("task"))

        decl("complete_task", "Marque une tâche comme terminée", buildJsonObject {
            put("task", prop("STRING"))
        }, listOf("task"))

        decl("delete_task", "Supprime une tâche", buildJsonObject {
            put("task", prop("STRING"))
        }, listOf("task"))

        decl("add_subtask", "Ajoute une sous-tâche à une tâche existante", buildJsonObject {
            put("task", prop("STRING"))
            put("title", prop("STRING"))
        }, listOf("task", "title"))

        decl("complete_subtask", "Coche une sous-tâche comme faite", buildJsonObject {
            put("task", prop("STRING"))
            put("subtask", prop("STRING"))
        }, listOf("task", "subtask"))

        decl("add_habit", "Crée une habitude quotidienne ou hebdomadaire", buildJsonObject {
            put("name", prop("STRING"))
            put("reminder_time", prop("STRING", "HH:MM (facultatif)"))
        }, listOf("name"))

        decl("note_habit_today", "Marque une habitude comme faite aujourd’hui", buildJsonObject {
            put("habit", prop("STRING"))
        }, listOf("habit"))

        decl("add_goal", "Crée un objectif", buildJsonObject {
            put("name", prop("STRING"))
            put("due", prop("STRING", "échéance AAAA-MM-JJ (facultatif)"))
        }, listOf("name"))

        decl("save_review", "Enregistre le bilan du jour (humeur et/ou note)", buildJsonObject {
            put("mood", prop("INTEGER", "1 difficile, 2 neutre, 3 bonne"))
            put("note", prop("STRING"))
        })
    }

    private fun systemPrompt(
        tasks: List<TaskItem>,
        groups: List<GroupItem>,
        goals: List<GoalItem>,
        habits: List<HabitItem>,
        reviews: Map<String, DayReview>
    ): String {
        val t = PtaskLogic.today()
        val ctx = buildJsonObject {
            put("aujourdhui", JsonPrimitive(t))
            put("jour", JsonPrimitive(PtaskConstants.DOW_SHORT[PtaskLogic.dow(t)]))
            put("heure", JsonPrimitive(PtaskLogic.nowHhmm()))
            put("taches", buildJsonArray {
                tasks.filter { !it.done || (it.doneAt != null && it.doneAt >= PtaskLogic.addDays(t, -7)) }
                    .take(80)
                    .forEach { x ->
                        add(buildJsonObject {
                            put("id", JsonPrimitive(x.id))
                            put("titre", JsonPrimitive(x.title))
                            put("fait", JsonPrimitive(x.done))
                            x.due?.let { put("date", JsonPrimitive(it)) }
                            x.time?.let { put("heure", JsonPrimitive(it)) }
                            x.dur?.let { put("minutes", JsonPrimitive(it)) }
                            groups.firstOrNull { it.id == x.groupId }?.let { put("groupe", JsonPrimitive(it.name)) }
                            goals.firstOrNull { it.id == x.goalId }?.let { put("objectif", JsonPrimitive(it.name)) }
                        })
                    }
            })
            put("habitudes", buildJsonArray {
                habits.forEach { h ->
                    add(buildJsonObject {
                        put("id", JsonPrimitive(h.id))
                        put("nom", JsonPrimitive(h.name))
                        put("faite_aujourdhui", JsonPrimitive(h.days[t] == true))
                        put("serie_jours", JsonPrimitive(PtaskLogic.streakOf(h, t)))
                    })
                }
            })
            put("objectifs", buildJsonArray {
                goals.forEach { g ->
                    add(buildJsonObject {
                        put("id", JsonPrimitive(g.id))
                        put("nom", JsonPrimitive(g.name))
                        g.due?.let { put("echeance", JsonPrimitive(it)) }
                    })
                }
            })
            reviews[t]?.let { rv ->
                put("bilan_du_jour", buildJsonObject {
                    put("humeur", JsonPrimitive(rv.mood))
                    put("note", JsonPrimitive(rv.note))
                })
            }
        }
        return "Tu es l’assistant intégré de Ptask, une app de productivité personnelle (tâches, sous-tâches, habitudes, objectifs, bilans du soir). " +
            "Tu réponds toujours en français, de façon concise, claire et encourageante, en tutoyant l’utilisateur. " +
            "Pour toute action concrète (créer, modifier, terminer, supprimer, noter, bilan), tu DOIS utiliser les fonctions fournies. " +
            "Pour les questions, réponds directement à partir des données ci-dessous. Dates AAAA-MM-JJ, heures HH:MM.\n\n" +
            "DONNÉES ACTUELLES DE L’UTILISATEUR :\n$ctx"
    }

    suspend fun send(
        apiKey: String,
        model: String,
        history: List<ChatMessage>,
        tasks: List<TaskItem>,
        groups: List<GroupItem>,
        goals: List<GoalItem>,
        habits: List<HabitItem>,
        reviews: Map<String, DayReview>,
        onToolCall: suspend (ToolCall) -> ToolExecutionResult
    ): Result<Pair<List<ChatMessage>, String>> = withContext(Dispatchers.IO) {
        val sysMsgs = mutableListOf<ChatMessage>()
        val contents = history.filter { !it.isSys && !it.isError }.takeLast(16).map { m ->
            buildJsonObject {
                put("role", JsonPrimitive(if (m.role == "user") "user" else "model"))
                put("parts", buildJsonArray { add(buildJsonObject { put("text", JsonPrimitive(m.text.ifEmpty { "…" })) }) })
            }
        }.toMutableList()

        val sysPrompt = systemPrompt(tasks, groups, goals, habits, reviews)

        runCatching {
            var lastText = ""
            for (round in 0 until 3) {
                val parts = callApi(apiKey, model, sysPrompt, contents)
                val calls = parts.mapNotNull { it.jsonObject["functionCall"]?.jsonObject }
                val txt = parts.mapNotNull { it.jsonObject["text"]?.jsonPrimitive?.contentOrNull }.joinToString("")
                if (calls.isEmpty()) {
                    lastText = txt.ifBlank { "…" }
                    break
                }
                if (txt.isNotBlank()) {
                    sysMsgs.add(ChatMessage(role = "ai", text = txt, ts = System.currentTimeMillis()))
                }
                contents.add(buildJsonObject {
                    put("role", JsonPrimitive("model"))
                    put("parts", parts)
                })
                val responseParts = buildJsonArray {
                    for (cl in calls) {
                        val name = cl["name"]?.jsonPrimitive?.contentOrNull.orEmpty()
                        val args = cl["args"]?.jsonObject ?: buildJsonObject {}
                        val r = onToolCall(ToolCall(name, args))
                        sysMsgs.add(ChatMessage(role = "ai", text = r.msg, ts = System.currentTimeMillis(), isSys = true))
                        add(buildJsonObject {
                            put("functionResponse", buildJsonObject {
                                put("name", JsonPrimitive(name))
                                put("response", buildJsonObject {
                                    put("ok", JsonPrimitive(r.ok))
                                    put("result", JsonPrimitive(r.msg))
                                })
                            })
                        })
                    }
                }
                contents.add(buildJsonObject {
                    put("role", JsonPrimitive("user"))
                    put("parts", responseParts)
                })
                if (round == 2) lastText = "C’est fait."
            }
            sysMsgs to lastText
        }
    }

    private fun callApi(apiKey: String, model: String, sysPrompt: String, contents: List<JsonObject>): JsonArray {
        val activeModel = PtaskConstants.normalizeAiModel(model)
        val encModel = URLEncoder.encode(activeModel, "UTF-8")
        val encKey = URLEncoder.encode(apiKey, "UTF-8")
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$encModel:generateContent?key=$encKey"
        val isLegacyModel = activeModel.startsWith("gemini-1.") || activeModel.startsWith("gemini-2.")
        val bodyJson = buildJsonObject {
            put("systemInstruction", buildJsonObject {
                put("parts", buildJsonArray { add(buildJsonObject { put("text", JsonPrimitive(sysPrompt)) }) })
            })
            put("contents", JsonArray(contents))
            put("tools", buildJsonArray {
                add(buildJsonObject { put("functionDeclarations", declarations()) })
            })
            if (isLegacyModel) {
                put("generationConfig", buildJsonObject { put("temperature", JsonPrimitive(0.4)) })
            }
        }
        val req = Request.Builder()
            .url(url)
            .post(bodyJson.toString().toRequestBody(mediaType))
            .build()
        client.newCall(req).execute().use { res ->
            val raw = res.body?.string().orEmpty()
            if (!res.isSuccessful) {
                val detail = runCatching {
                    json.parseToJsonElement(raw).jsonObject["error"]?.jsonObject?.get("message")?.jsonPrimitive?.contentOrNull.orEmpty()
                }.getOrDefault("")
                if (res.code == 429) throw IllegalStateException("Quota gratuit atteint pour aujourd’hui. Réessaie demain ou choisis un autre modèle.")
                if (res.code == 400 && detail.contains("api key", ignoreCase = true)) {
                    throw IllegalStateException("Clé API refusée. Vérifie-la dans Paramètres > Assistant IA.")
                }
                if (res.code == 404 || detail.contains("deprecated", ignoreCase = true) || detail.contains("no longer available", ignoreCase = true)) {
                    throw IllegalStateException("Le modèle « $activeModel » n’est plus disponible. Choisis un modèle récent dans Paramètres > Assistant IA.")
                }
                throw IllegalStateException("Erreur Gemini ${res.code}${if (detail.isNotBlank()) " : ${detail.take(180)}" else ""}")
            }
            val root = json.parseToJsonElement(raw).jsonObject
            val candidates = root["candidates"]?.jsonArray
            if (candidates.isNullOrEmpty()) throw IllegalStateException("Gemini n’a pas renvoyé de réponse.")
            return candidates[0].jsonObject["content"]?.jsonObject?.get("parts")?.jsonArray ?: JsonArray(emptyList())
        }
    }
}
