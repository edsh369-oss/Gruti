package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.data.CommissionMath
import com.example.data.CommissionType
import com.example.data.JobRecord
import com.example.data.JobStatus
import com.example.data.PeriodFilter
import com.example.data.UserRole
import com.example.data.Workspace
import com.example.notifications.JobNotificationEvent
import com.example.notifications.JobNotificationHelper
import com.example.notifications.NotificationPreferences
import com.example.ui.components.JobFormSheet
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SummaryScreen
import com.example.ui.theme.ControlDeComisionesTheme
import com.example.ui.theme.DisplaySettings
import com.example.ui.theme.WallpaperConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp")
class DiagnosticCheckTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `commission math handles partCost netAmount and period filters accurately`() {
        assertEquals(listOf(PeriodFilter.DAY, PeriodFilter.WEEK, PeriodFilter.MONTH), PeriodFilter.entries)

        val pctCommission = CommissionMath.calculateCommission(
            totalCharged = 1000.0,
            type = CommissionType.PERCENTAGE,
            ratePct = 20.0,
            fixedAmount = 0.0,
            partCost = 400.0,
        )
        assertEquals(120.0, pctCommission, 0.001)

        val clampedLoss = CommissionMath.calculateCommission(
            totalCharged = 100.0,
            type = CommissionType.PERCENTAGE,
            ratePct = 20.0,
            fixedAmount = 0.0,
            partCost = 250.0,
        )
        assertEquals(0.0, clampedLoss, 0.001)

        val todayMs = CommissionMath.todayUtcMidnightMillis()
        val job = JobRecord(
            id = "j1",
            jobDateMillis = todayMs,
            description = "Cambio de pantalla",
            totalCharged = 1500.0,
            partCost = 500.0,
            status = JobStatus.REVIEWED.name,
            commissionType = CommissionType.PERCENTAGE.name,
            commissionRate = 20.0,
            commissionEarned = 200.0,
        )
        assertEquals(1000.0, job.netAmount, 0.001)

        val summary = CommissionMath.computeSummary(listOf(job), PeriodFilter.WEEK, 0, todayMs)
        assertEquals(1500.0, summary.totalCharged, 0.001)
        assertEquals(500.0, summary.totalPartCost, 0.001)
        assertEquals(1000.0, summary.totalNet, 0.001)
        assertEquals(200.0, summary.totalCommission, 0.001)

        val csv = CommissionMath.buildCsvContent(summary)
        assertTrue(csv.contains("Gasto Pieza"))
        assertTrue(csv.contains("500.0"))
        assertTrue(csv.contains("1000.0"))
    }

    @Test
    fun `notification prefs retain most recent ids and helper handles calls safely`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = NotificationPreferences(context)
        val manyIds = (1..520).map { "job_$it" }.toSet()
        prefs.saveSeenBossPendingIds(manyIds)
        val saved = prefs.getSeenBossPendingIds()
        assertEquals(500, saved.size)
        assertTrue("Expected most recent job_520 to be kept", "job_520" in saved)
        assertFalse("Expected oldest job_1 to be pruned", "job_1" in saved)

        // Should never throw even without runtime permission granted in JVM test environment
        JobNotificationHelper.ensureChannel(context)
        JobNotificationHelper.showNotification(
            context,
            JobNotificationEvent.NewJobForBoss(
                jobId = "diag_1",
                title = "Nuevo trabajo por revisar",
                body = "Servicio de prueba",
            ),
        )
    }

    @Test
    fun `settings screen renders notifications switch and author signature`() {
        var toggledTo: Boolean? = null
        val ws = Workspace(id = "w1", ownerUid = "u1", name = "Taller Test", inviteCode = "ABC123", memberUids = listOf("u1"))
        composeTestRule.setContent {
            ControlDeComisionesTheme(darkTheme = false, dynamicColor = false) {
                SettingsScreen(
                    workspace = ws,
                    currentUserName = "Ana",
                    currentUserEmail = "ana@example.com",
                    activeRole = UserRole.EMPLOYEE,
                    isBusy = false,
                    displaySettings = DisplaySettings(),
                    wallpaperConfig = WallpaperConfig(),
                    onThemeModeChange = {},
                    onDynamicColorChange = {},
                    onOpenWallpaperPicker = {},
                    onWallpaperIntensityChange = {},
                    onSaveWorkspaceSettings = { _, _ -> },
                    onSignOut = {},
                    notificationsEnabled = true,
                    onNotificationsEnabledChange = { toggledTo = it },
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_notifications_switch").performScrollTo().assertIsDisplayed().performClick()
        assertEquals(false, toggledTo)
        composeTestRule.onNode(hasScrollAction()).performScrollToNode(hasTestTag("settings_author_signature"))
        composeTestRule.onNodeWithTag("settings_author_signature").assertIsDisplayed()
        composeTestRule.onNodeWithText("edsh369-oss").assertIsDisplayed()
    }

    @Test
    fun `summary screen renders week strip and month calendar without crashing`() {
        val todayMs = CommissionMath.todayUtcMidnightMillis()
        val job = JobRecord(
            id = "j_week",
            jobDateMillis = todayMs,
            description = "Reparación semanal",
            totalCharged = 800.0,
            partCost = 200.0,
            status = JobStatus.PENDING.name,
        )
        val weekSummary = CommissionMath.computeSummary(listOf(job), PeriodFilter.WEEK, 0, todayMs)
        val monthSummary = CommissionMath.computeSummary(listOf(job), PeriodFilter.MONTH, 0, todayMs)

        composeTestRule.setContent {
            ControlDeComisionesTheme(darkTheme = false, dynamicColor = false) {
                SummaryScreen(
                    summary = weekSummary,
                    periodFilter = PeriodFilter.WEEK,
                    activeRole = UserRole.EMPLOYEE,
                    employeeDailyHistory = emptyList(),
                    onFilterChange = {},
                    onShiftPeriod = {},
                    onJumpToDay = {},
                    onOpenCalculator = {},
                    onOpenExport = {},
                    onAddJob = {},
                    onGoToJobs = {},
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("liquid_glass_week_strip").assertIsDisplayed()
        composeTestRule.onNodeWithTag("compact_day_group_$todayMs").performScrollTo().assertIsDisplayed()

        assertEquals(1, monthSummary.jobs.size)
    }

    @Test
    fun `summary screen renders month calendar without crashing`() {
        val todayMs = CommissionMath.todayUtcMidnightMillis()
        val job = JobRecord(
            id = "j_month",
            jobDateMillis = todayMs,
            description = "Servicio mensual",
            totalCharged = 1200.0,
            partCost = 300.0,
            status = JobStatus.REVIEWED.name,
            commissionEarned = 180.0,
        )
        val monthSummary = CommissionMath.computeSummary(listOf(job), PeriodFilter.MONTH, 0, todayMs)

        composeTestRule.setContent {
            ControlDeComisionesTheme(darkTheme = true, dynamicColor = false) {
                SummaryScreen(
                    summary = monthSummary,
                    periodFilter = PeriodFilter.MONTH,
                    activeRole = UserRole.EMPLOYEE,
                    employeeDailyHistory = emptyList(),
                    onFilterChange = {},
                    onShiftPeriod = {},
                    onJumpToDay = {},
                    onOpenCalculator = {},
                    onOpenExport = {},
                    onAddJob = {},
                    onGoToJobs = {},
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("liquid_glass_month_calendar").assertIsDisplayed()
    }

    @Test
    fun `job form sheet validates and saves partCost`() {
        var savedDesc = ""
        var savedCharged = 0.0
        var savedPart = 0.0
        composeTestRule.setContent {
            ControlDeComisionesTheme(darkTheme = false, dynamicColor = false) {
                JobFormSheet(
                    existingJob = null,
                    isBusy = false,
                    onDismiss = {},
                    onSave = { _, desc, charged, part, _ ->
                        savedDesc = desc
                        savedCharged = charged
                        savedPart = part
                    },
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("job_description_input").performScrollTo().performTextInput("Batería nueva")
        composeTestRule.onNodeWithTag("job_amount_input").performScrollTo().performTextInput("950")
        composeTestRule.onNodeWithTag("job_part_cost_input").performScrollTo().performTextInput("350")
        composeTestRule.onNodeWithTag("save_job_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        assertEquals("Batería nueva", savedDesc)
        assertEquals(950.0, savedCharged, 0.001)
        assertEquals(350.0, savedPart, 0.001)
    }
}
