package com.example.lionora.data

import android.content.Context
import android.content.SharedPreferences
import com.example.lionora.engine.AiDifficulty
import com.example.lionora.engine.ArmyColor
import com.example.lionora.engine.BoardViewMode
import com.example.lionora.engine.GameMode
import com.example.lionora.engine.TimeControlOption
import com.example.lionora.i18n.AppLanguage
import org.json.JSONArray
import org.json.JSONObject

data class UserPreferences(
    val language: AppLanguage = AppLanguage.ENGLISH,
    val soundEnabled: Boolean = true,
    val viewMode: BoardViewMode = BoardViewMode.VIEW_3D,
    val autoFlipTwoPlayer: Boolean = false,
    val reducedEffects: Boolean = false,
    val timeControl: TimeControlOption = TimeControlOption.RAPID_10_5,
    val equippedThemeId: String = RoyalShopTheme.CLASSIC_NAVY.id
)

data class SavedMatchData(
    val mode: GameMode,
    val timeControl: TimeControlOption,
    val moves: List<SavedMove>,
    val goldRemainingMillis: Long,
    val silverRemainingMillis: Long,
    val humanArmy: ArmyColor = ArmyColor.ROYAL_GOLD,
    val aiDifficulty: AiDifficulty = AiDifficulty.TACTICIAN
)

data class SavedMove(
    val fromAlg: String,
    val toAlg: String,
    val promoSymbol: String?
)

class LocalPreferencesRepository(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("lionora_prefs_v1", Context.MODE_PRIVATE)

    fun loadPreferences(): UserPreferences {
        val lang = AppLanguage.fromCode(prefs.getString(KEY_LANGUAGE, AppLanguage.ENGLISH.code))
        val sound = prefs.getBoolean(KEY_SOUND, true)
        val viewStr = prefs.getString(KEY_VIEW_MODE, BoardViewMode.VIEW_3D.name)
        val viewMode = runCatching { BoardViewMode.valueOf(viewStr ?: "") }
            .getOrDefault(BoardViewMode.VIEW_3D)
        val autoFlip = prefs.getBoolean(KEY_AUTO_FLIP, false)
        val reduced = prefs.getBoolean(KEY_REDUCED_FX, false)
        val tcStr = prefs.getString(KEY_TIME_CONTROL, TimeControlOption.RAPID_10_5.name)
        val tc = runCatching { TimeControlOption.valueOf(tcStr ?: "") }
            .getOrDefault(TimeControlOption.RAPID_10_5)
        val themeId = prefs.getString(KEY_EQUIPPED_THEME, RoyalShopTheme.CLASSIC_NAVY.id)
            ?: RoyalShopTheme.CLASSIC_NAVY.id

        return UserPreferences(
            language = lang,
            soundEnabled = sound,
            viewMode = viewMode,
            autoFlipTwoPlayer = autoFlip,
            reducedEffects = reduced,
            timeControl = tc,
            equippedThemeId = RoyalShopTheme.fromId(themeId).id
        )
    }

    fun savePreferences(userPrefs: UserPreferences) {
        prefs.edit()
            .putString(KEY_LANGUAGE, userPrefs.language.code)
            .putBoolean(KEY_SOUND, userPrefs.soundEnabled)
            .putString(KEY_VIEW_MODE, userPrefs.viewMode.name)
            .putBoolean(KEY_AUTO_FLIP, userPrefs.autoFlipTwoPlayer)
            .putBoolean(KEY_REDUCED_FX, userPrefs.reducedEffects)
            .putString(KEY_TIME_CONTROL, userPrefs.timeControl.name)
            .putString(KEY_EQUIPPED_THEME, userPrefs.equippedThemeId)
            .apply()
    }

    fun saveMatch(match: SavedMatchData?) {
        if (match == null) {
            prefs.edit().remove(KEY_SAVED_MATCH).apply()
            return
        }
        val root = JSONObject().apply {
            put("mode", match.mode.name)
            put("timeControl", match.timeControl.name)
            put("goldMs", match.goldRemainingMillis)
            put("silverMs", match.silverRemainingMillis)
            put("humanArmy", match.humanArmy.name)
            put("aiDifficulty", match.aiDifficulty.name)
            val arr = JSONArray()
            match.moves.forEach { mv ->
                arr.put(JSONObject().apply {
                    put("from", mv.fromAlg)
                    put("to", mv.toAlg)
                    if (mv.promoSymbol != null) put("promo", mv.promoSymbol)
                })
            }
            put("moves", arr)
        }
        prefs.edit().putString(KEY_SAVED_MATCH, root.toString()).apply()
    }

    fun loadSavedMatch(): SavedMatchData? {
        val raw = prefs.getString(KEY_SAVED_MATCH, null) ?: return null
        return runCatching {
            val root = JSONObject(raw)
            val mode = GameMode.valueOf(root.getString("mode"))
            val tc = TimeControlOption.valueOf(root.getString("timeControl"))
            val goldMs = root.getLong("goldMs")
            val silverMs = root.getLong("silverMs")
            val humanArmy = runCatching { ArmyColor.valueOf(root.optString("humanArmy", ArmyColor.ROYAL_GOLD.name)) }
                .getOrDefault(ArmyColor.ROYAL_GOLD)
            val aiDifficulty = runCatching { AiDifficulty.valueOf(root.optString("aiDifficulty", AiDifficulty.TACTICIAN.name)) }
                .getOrDefault(AiDifficulty.TACTICIAN)
            val arr = root.getJSONArray("moves")
            val moves = buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        SavedMove(
                            fromAlg = obj.getString("from"),
                            toAlg = obj.getString("to"),
                            promoSymbol = if (obj.has("promo")) obj.getString("promo") else null
                        )
                    )
                }
            }
            SavedMatchData(mode, tc, moves, goldMs, silverMs, humanArmy, aiDifficulty)
        }.getOrNull()
    }

    private companion object {
        const val KEY_LANGUAGE = "language"
        const val KEY_SOUND = "sound_enabled"
        const val KEY_VIEW_MODE = "view_mode"
        const val KEY_AUTO_FLIP = "auto_flip_2p"
        const val KEY_REDUCED_FX = "reduced_effects"
        const val KEY_TIME_CONTROL = "time_control"
        const val KEY_SAVED_MATCH = "saved_match_json"
        const val KEY_EQUIPPED_THEME = "equipped_theme"
    }
}
