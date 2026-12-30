package com.example.data

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsBike
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.*
import androidx.compose.ui.graphics.vector.ImageVector

object PtaskConstants {
    const val APP_VERSION = "1.12"

    val COLORS = listOf(
        "#65558F",
        "#984061",
        "#00658F",
        "#386A20",
        "#825500",
        "#B3261E",
        "#00696E",
        "#4B5EA9"
    )

    val PRIO_LABELS = listOf("Basse", "Moyenne", "Haute")
    val DURS = listOf(15, 30, 45, 60, 90, 120)
    val FOCUS_LENS = listOf(15, 25, 45, 60)
    val FREQ_ORDER = listOf(1, 2, 3, 4, 5, 6, 0) // Lun..Dim
    val DOW_SHORT = listOf("Dim", "Lun", "Mar", "Mer", "Jeu", "Ven", "Sam")
    val DOW_TWO = listOf("Di", "Lu", "Ma", "Me", "Je", "Ve", "Sa")
    val DOW_ONE = listOf("D", "L", "M", "M", "J", "V", "S")
    val QUICK_HOURS = listOf("09:00", "12:00", "14:00", "17:00", "19:00")
    val AI_MODELS = listOf("gemini-3.5-flash-lite", "gemini-3.8-flash", "gemini-4-hydrogen")
    const val DEFAULT_AI_MODEL = "gemini-3.5-flash-lite"

    data class AiModelOption(val id: String, val label: String, val subtitle: String)

    val AI_MODEL_OPTIONS = listOf(
        AiModelOption("gemini-3.5-flash-lite", "Gemini 3.5 Flash-Lite", "Rapide et léger (recommandé)"),
        AiModelOption("gemini-3.8-flash", "Gemini 3.8 Flash", "Équilibré et puissant"),
        AiModelOption("gemini-4-hydrogen", "Gemini 4 Hydrogen", "Polyvalent et récent")
    )

    fun normalizeAiModel(model: String?): String {
        val m = model?.trim().orEmpty()
        if (m.isBlank() || m.startsWith("gemini-1.") || m.startsWith("gemini-2.")) {
            return DEFAULT_AI_MODEL
        }
        return m
    }

    data class DayMood(
        val key: String,
        val mood: Int,
        val label: String,
        val iconRes: Int,
        val accentHex: String,
        val legacyEmoji: String
    )

    val DAY_MOODS = listOf(
        DayMood("very_hard", 1, "Très dure", com.example.R.drawable.ic_mood_very_hard, "#B3261E", "\uD83D\uDE23"),
        DayMood("hard", 1, "Dure", com.example.R.drawable.ic_mood_hard, "#D97706", "\uD83D\uDE15"),
        DayMood("neutral", 2, "Moyenne", com.example.R.drawable.ic_mood_neutral, "#65558F", "\uD83D\uDE10"),
        DayMood("good", 3, "Bonne", com.example.R.drawable.ic_mood_good, "#2E7D32", "\uD83D\uDE42"),
        DayMood("great", 3, "Superbe", com.example.R.drawable.ic_mood_great, "#D99A00", "\uD83E\uDD29")
    )

    val MOOD_SCORES: Map<String, Int> = buildMap {
        DAY_MOODS.forEach {
            put(it.key, it.mood)
            put(it.legacyEmoji, it.mood)
        }
    }

    fun moodFor(keyOrEmoji: String?, fallbackMood: Int = 0): DayMood? {
        if (!keyOrEmoji.isNullOrBlank()) {
            DAY_MOODS.firstOrNull { it.key == keyOrEmoji || it.legacyEmoji == keyOrEmoji }?.let { return it }
        }
        return when (fallbackMood) {
            1 -> DAY_MOODS[1]
            2 -> DAY_MOODS[2]
            3 -> DAY_MOODS[3]
            else -> null
        }
    }

    data class IconOption(val key: String, val label: String, val icon: ImageVector)

    val HABIT_ICONS: List<IconOption> = listOf(
        IconOption("meditate", "Méditer", Icons.Rounded.SelfImprovement),
        IconOption("run", "Courir", Icons.AutoMirrored.Rounded.DirectionsRun),
        IconOption("book", "Lire", Icons.AutoMirrored.Rounded.MenuBook),
        IconOption("water", "Eau", Icons.Rounded.WaterDrop),
        IconOption("food", "Repas", Icons.Rounded.Restaurant),
        IconOption("sleep", "Sommeil", Icons.Rounded.Bedtime),
        IconOption("write", "Écrire", Icons.Rounded.Edit),
        IconOption("music", "Musique", Icons.Rounded.MusicNote),
        IconOption("learn", "Apprendre", Icons.Rounded.Lightbulb),
        IconOption("strength", "Sport", Icons.Rounded.FitnessCenter),
        IconOption("target", "Objectif", Icons.Rounded.TrackChanges),
        IconOption("leaf", "Nature", Icons.Rounded.Eco),
        IconOption("home", "Maison", Icons.Rounded.Home),
        IconOption("coffee", "Pause", Icons.Rounded.Coffee),
        IconOption("alarm", "Réveil", Icons.Rounded.Alarm),
        IconOption("star", "Favori", Icons.Rounded.Star),
        IconOption("heart", "Santé", Icons.Rounded.Favorite),
        IconOption("sun", "Matin", Icons.Rounded.WbSunny),
        IconOption("money", "Budget", Icons.Rounded.Savings),
        IconOption("cart", "Courses", Icons.Rounded.ShoppingCart),
        IconOption("code", "Code", Icons.Rounded.Code),
        IconOption("brush", "Créatif", Icons.Rounded.Brush),
        IconOption("camera", "Photo", Icons.Rounded.PhotoCamera),
        IconOption("headphones", "Audio", Icons.Rounded.Headphones),
        IconOption("bike", "Vélo", Icons.AutoMirrored.Rounded.DirectionsBike),
        IconOption("swim", "Nage", Icons.Rounded.Pool),
        IconOption("pill", "Soin", Icons.Rounded.Medication),
        IconOption("shower", "Douche", Icons.Rounded.Shower),
        IconOption("gamepad", "Jeu", Icons.Rounded.SportsEsports),
        IconOption("paw", "Animal", Icons.Rounded.Pets),
        IconOption("gift", "Cadeau", Icons.Rounded.CardGiftcard)
    )

    private val ICON_MAP: Map<String, ImageVector> = HABIT_ICONS.associate { it.key to it.icon }

    fun iconFor(key: String): ImageVector = ICON_MAP[key] ?: Icons.Rounded.TrackChanges

    data class NewsEntry(val title: String, val desc: String, val icon: ImageVector)
    data class NewsVersion(val version: String, val title: String, val items: List<NewsEntry>)

    val NEWS = listOf(
        NewsVersion(
            "1.12",
            "Des écrans qui prennent vie",
            listOf(
                NewsEntry("Ma journée", "Un nouveau bouton ouvre un grand écran animé : tes tâches du jour apparaissent une à une, tu peux en ajouter pour aujourd'hui, puis « Se lancer ».", Icons.Rounded.WbSunny),
                NewsEntry("Un bilan du soir en plusieurs pages", "Tes tâches, tes habitudes et ta semaine en schémas animés, puis ton ressenti du jour et une note.", Icons.Rounded.DarkMode),
                NewsEntry("Rituel du dimanche animé", "Même contenu, mais en plein écran, avec une transition différente à chaque page.", Icons.Rounded.AutoFixHigh)
            )
        ),
        NewsVersion(
            "1.11",
            "Bilan, agenda, habitudes : design revu",
            listOf(
                NewsEntry("Un Bilan bien structuré", "Chaque bloc a sa place, avec comparaison de semaine et séries d'habitudes.", Icons.Rounded.BarChart),
                NewsEntry("Un agenda clair", "Calendrier mensuel compact et tâches du jour sélectionné toujours accessibles.", Icons.Rounded.CalendarMonth),
                NewsEntry("Habitudes et objectifs alignés", "Cartes espacées régulièrement et pastilles de la semaine groupées.", Icons.Rounded.Repeat)
            )
        ),
        NewsVersion(
            "1.8",
            "Ton assistant Ptask",
            listOf(
                NewsEntry("Assistant en langage naturel", "Écris « Crée un rdv dentiste vendredi à 10h » pour créer, modifier ou terminer des tâches, habitudes et objectifs.", Icons.Rounded.AutoAwesome),
                NewsEntry("Ta clé Gemini, ton contrôle", "Une clé personnelle enregistrée localement sur ton appareil.", Icons.Rounded.Info)
            )
        )
    )
}
