package com.example

import android.content.Context
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ApplicationProvider
import com.example.lionora.controller.GameController
import com.example.lionora.data.LocalPreferencesRepository
import com.example.lionora.data.SavedMatchData
import com.example.lionora.data.SavedMove
import com.example.lionora.engine.AiDifficulty
import com.example.lionora.engine.ArmyColor
import com.example.lionora.engine.ChessEngine
import com.example.lionora.engine.GameMode
import com.example.lionora.engine.Square
import com.example.lionora.engine.TimeControlOption
import com.example.lionora.ui.board.hitTestBoardSquare
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `app name matches LIONORA`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("LIONORA", context.getString(R.string.app_name))
    }

    @Test
    fun `main menu navigates to practice arena and toggles 2D 3D and Arabic RTL`() {
        composeTestRule.waitForIdle()
        composeTestRule.onAllNodesWithText("LIONORA").onFirst().assertIsDisplayed()

        // Cycle language EN -> AR and verify Arabic title appears
        composeTestRule.onNodeWithTag("menu_language_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onAllNodesWithText("ليونورا").onFirst().assertIsDisplayed()

        // Cycle AR -> FR -> EN
        composeTestRule.onNodeWithTag("menu_language_button").performClick()
        composeTestRule.onNodeWithTag("menu_language_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onAllNodesWithText("LIONORA").onFirst().assertIsDisplayed()

        // Enter Practice Arena
        composeTestRule.onNodeWithTag("play_practice_button").performScrollTo().performClick()
        composeTestRule.mainClock.advanceTimeBy(500)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("chessboard_3d").assertIsDisplayed()

        // Switch to 2D board view
        composeTestRule.onNodeWithTag("toggle_2d_3d_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("chessboard_2d").assertIsDisplayed()

        // Open restart confirmation dialog & verify
        composeTestRule.onNodeWithTag("restart_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("confirm_restart_button").assertIsDisplayed()
    }

    @Test
    fun `live feature hubs open Play vs AI arena and Google Sign-In gate for cloud modes`() {
        composeTestRule.waitForIdle()

        // Tap Play Online when signed out -> opens AuthGateDialog with Google Sign-In button
        composeTestRule.onNodeWithTag("hub_play_online").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("auth_gate_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("google_sign_in_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("auth_gate_dialog_close").performClick()
        composeTestRule.waitForIdle()

        // Tap Play vs AI -> opens AI difficulty setup and launches arena
        composeTestRule.onNodeWithTag("hub_play_vs_ai").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("ai_setup_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("ai_start_battle_button").performScrollTo().performClick()
        composeTestRule.mainClock.advanceTimeBy(600)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("chessboard_3d").assertIsDisplayed()
    }

    @Test
    fun `saved AI match preserves silver army and grandmaster difficulty`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = LocalPreferencesRepository(context)
        val saved = SavedMatchData(
            mode = GameMode.PLAY_VS_AI,
            timeControl = TimeControlOption.BLITZ_5_0,
            moves = listOf(SavedMove("e2", "e4", null)),
            goldRemainingMillis = 290_000L,
            silverRemainingMillis = 300_000L,
            humanArmy = ArmyColor.ROYAL_SILVER,
            aiDifficulty = AiDifficulty.GRANDMASTER
        )
        repo.saveMatch(saved)
        val loaded = repo.loadSavedMatch()
        assertNotNull(loaded)
        assertEquals(GameMode.PLAY_VS_AI, loaded!!.mode)
        assertEquals(ArmyColor.ROYAL_SILVER, loaded.humanArmy)
        assertEquals(AiDifficulty.GRANDMASTER, loaded.aiDifficulty)
        assertEquals(1, loaded.moves.size)
        repo.saveMatch(null)
    }

    @Test
    fun `royal silver responds after AI gold opening and shows turn hint when tapped early`() {
        composeTestRule.waitForIdle()
        val controller = ViewModelProvider(composeTestRule.activity)[GameController::class.java]

        // In 2P mode at start of play, tapping Silver pawn e7 shows goldMovesFirstHint
        controller.startNewMatch(GameMode.LOCAL_TWO_PLAYER)
        controller.onSquareTapped(Square(6, 4))
        composeTestRule.waitForIdle()
        assertEquals(controller.uiState.value.strings.goldMovesFirstHint, controller.uiState.value.turnHint)

        // Start Play vs AI as Royal Silver: AI opens Gold, then Royal Silver can select and move e7 -> e5
        controller.startAiMatch(AiDifficulty.GRANDMASTER, ArmyColor.ROYAL_SILVER, TimeControlOption.RAPID_10_5)
        composeTestRule.mainClock.advanceTimeBy(1200)
        composeTestRule.waitForIdle()
        val deadline = System.currentTimeMillis() + 5000L
        while (controller.uiState.value.turn != ArmyColor.ROYAL_SILVER && System.currentTimeMillis() < deadline) {
            Thread.sleep(50)
            composeTestRule.waitForIdle()
        }
        assertEquals(ArmyColor.ROYAL_SILVER, controller.uiState.value.turn)
        assertTrue(controller.uiState.value.flipped)

        // Select Silver pawn at e7 and move to e5
        controller.onSquareTapped(Square(6, 4))
        composeTestRule.waitForIdle()
        assertEquals(Square(6, 4), controller.uiState.value.selectedSquare)
        assertTrue(Square(4, 4) in controller.uiState.value.legalTargets)

        controller.onSquareTapped(Square(4, 4))
        composeTestRule.waitForIdle()
        assertEquals(2, controller.uiState.value.moveHistory.size)
    }

    @Test
    fun `3D hitTest picks back-rank Royal Silver piece when board is flipped`() {
        val board = ChessEngine().getBoard()
        // At yaw = 180 (flipped for Royal Silver), rank 7 (e8 King) sits at the bottom center.
        // Tapping slightly above the square base (where the 3D Lion King's body/head renders) still picks e8!
        val w = 1000f
        val h = 1000f
        val cx = w * 0.5f
        val cy = h * 0.53f
        val pitchRad = Math.toRadians(46.0)
        val cosP = kotlin.math.cos(pitchRad).toFloat()
        val sinP = kotlin.math.sin(pitchRad).toFloat()
        val camDist = 17.5f
        val focal = minOf(w, h) * 1.32f

        // Projected base of e8 (file=4, rank=7) at yaw=180 => x1 = -0.5, y1 = -3.5, wz = 0.02
        val x1 = -0.5f
        val y1 = -3.5f
        val wz = 0.02f
        val depth = camDist + y1 * cosP - wz * sinP
        val baseX = cx + (x1 / depth) * focal
        val baseY = cy + (-(y1 * sinP + wz * cosP) / depth) * focal
        val unit = (focal / depth) * 0.94f

        // Tap on the upper head/crown area of the Silver Lion King (above base, which would otherwise miss the board!)
        val hit = hitTestBoardSquare(
            tap = Offset(baseX, baseY - unit * 0.55f),
            width = w,
            height = h,
            yawDeg = 180f,
            pitchDeg = 46f,
            zoom = 1.0f,
            board = board,
            legalTargets = emptySet()
        )
        assertEquals(Square(7, 4), hit)
    }
}
