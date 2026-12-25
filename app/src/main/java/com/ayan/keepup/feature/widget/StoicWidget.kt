package com.ayan.keepup.feature.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.ayan.keepup.MainActivity
import com.ayan.keepup.R
import com.ayan.keepup.core.designsystem.theme.WidgetColors
import com.ayan.keepup.core.util.TimeSource
import com.ayan.keepup.domain.model.CountedSessionStatuses
import com.ayan.keepup.domain.recording.SessionManager
import com.ayan.keepup.domain.repository.SessionRepository
import com.ayan.keepup.domain.repository.SettingsRepository
import com.ayan.keepup.domain.repository.StreakFreezeRepository
import com.ayan.keepup.domain.usecase.ProductivityCalculator
import com.ayan.keepup.domain.usecase.ProductivityRange
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.Dispatchers

/**
 * Phase 3 A6: the home-screen widget, written with Jetpack Glance (Compose-style code that
 * Android turns into RemoteViews, the only thing a launcher can show). Widgets can't use the
 * app's bundled fonts, so the texts use the phone's own font; the colours are [WidgetColors].
 *
 * Layouts for four size buckets (Glance draws each once; the launcher shows the largest that
 * fits): 4×2 (the default) with a short or a long button label, 2×2, and 2×2 with room for the
 * streak line. Each fits its bucket's
 * smallest size, and grows into a bigger widget through the weighted spacer.
 */
class StoicWidget : GlanceAppWidget() {

    override val sizeMode = SizeMode.Responsive(setOf(SMALL, SMALL_TALL, WIDE, WIDE_ROOMY))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val deps = widgetDeps(context)
        val zone = ZoneId.systemDefault()
        val first = widgetUiFlow(deps, zone).first()
        scheduleNewDayUpdate(context, deps.time().currentTimeMillis(), zone)
        provideContent {
            // Glance keeps this composition alive for a while after an update; the flow keeps it
            // current meanwhile (a new session, the goal, the day changing).
            val ui by remember { widgetUiFlow(deps, zone) }.collectAsState(first)
            WidgetContent(ui, recordAction(context), openAppAction(context))
        }
    }

    companion object {
        /** 2×2 cells at their smallest (Android's 70 × cells − 30 dp). */
        val SMALL = DpSize(110.dp, 110.dp)
        /** 2×2 cells on most phones: tall enough for the streak line. */
        val SMALL_TALL = DpSize(110.dp, 150.dp)
        /** 4×2 cells at their smallest: the button just says "Start". */
        val WIDE = DpSize(250.dp, 110.dp)
        /** 4×2 cells on most phones: room for "Start session". */
        val WIDE_ROOMY = DpSize(320.dp, 110.dp)
    }
}

/** Receives Android's widget broadcasts (added, resized, removed, the periodic update) for [StoicWidget]. */
class StoicWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = StoicWidget()

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        // The last widget was removed: no need to wake up at midnight any more.
        context.getSystemService(AlarmManager::class.java).cancel(newDayIntent(context))
    }
}

/** Redraws every Stoic widget on the home screen, if there is one. */
suspend fun updateStoicWidgets(context: Context) {
    if (GlanceAppWidgetManager(context).getGlanceIds(StoicWidget::class.java).isNotEmpty()) {
        StoicWidget().updateAll(context)
    }
}

@EntryPoint
@InstallIn(SingletonComponent::class)
interface WidgetEntryPoint {
    fun sessions(): SessionRepository
    fun settings(): SettingsRepository
    fun freezes(): StreakFreezeRepository
    fun calculator(): ProductivityCalculator
    fun sessionManager(): SessionManager
    fun time(): TimeSource
}

/** A widget isn't created by Hilt, so it asks the app's container for what it needs. */
private fun widgetDeps(context: Context): WidgetEntryPoint =
    EntryPointAccessors.fromApplication(context.applicationContext, WidgetEntryPoint::class.java)

/** Today's focus and streak as Profile counts them (frozen days included), the goal, an open session. */
private fun widgetUiFlow(deps: WidgetEntryPoint, zone: ZoneId): Flow<WidgetUi> = combine(
    deps.sessions().observeSessionsStartedBetween(0, Long.MAX_VALUE, CountedSessionStatuses),
    deps.settings().settings.map { it.dailyGoalMinutes }.distinctUntilChanged(),
    deps.freezes().observeFrozenDays(),
    deps.sessionManager().state.map(::widgetSession).distinctUntilChanged(),
    todayFlow(deps.time(), zone),
) { sessions, goalMinutes, frozen, session, today ->
    val all = deps.calculator().summarize(sessions, ProductivityRange.ALL_TIME, today, zone, frozen)
    widgetUi(all.todaySeconds, goalMinutes, all.currentStreak, session)
}.distinctUntilChanged().flowOn(Dispatchers.Default)

private fun todayFlow(time: TimeSource, zone: ZoneId): Flow<LocalDate> = flow {
    while (true) {
        emit(Instant.ofEpochMilli(time.currentTimeMillis()).atZone(zone).toLocalDate())
        delay(60_000)
    }
}.distinctUntilChanged()

/**
 * "Today" turns into a new day at midnight even when nothing else happens: an inexact alarm
 * (no permission needed) asks the widgets to redraw within ten minutes after it. Re-armed on
 * every draw.
 */
private fun scheduleNewDayUpdate(context: Context, nowMillis: Long, zone: ZoneId) {
    val nextDay = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate().plusDays(1)
    val at = nextDay.atStartOfDay(zone).toInstant().toEpochMilli() + NEW_DAY_DELAY_MS
    context.getSystemService(AlarmManager::class.java)
        .setWindow(AlarmManager.RTC, at, NEW_DAY_WINDOW_MS, newDayIntent(context))
}

private fun newDayIntent(context: Context): PendingIntent {
    val receiver = ComponentName(context, StoicWidgetReceiver::class.java)
    val ids = AppWidgetManager.getInstance(context).getAppWidgetIds(receiver)
    val intent = Intent(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
        .setComponent(receiver)
        .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
    return PendingIntent.getBroadcast(
        context,
        NEW_DAY_REQUEST,
        intent,
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
}

private const val NEW_DAY_REQUEST = 4701
private const val NEW_DAY_DELAY_MS = 30_000L
private const val NEW_DAY_WINDOW_MS = 10 * 60_000L

/** "Start session": opens the app straight on Record (see [MainActivity.ACTION_RECORD]). */
private fun recordAction(context: Context): Action = actionStartActivity(
    Intent(context, MainActivity::class.java)
        .setAction(MainActivity.ACTION_RECORD)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
)

/** The rest of the widget opens the app as its icon does (back to where the user was). */
private fun openAppAction(context: Context): Action = actionStartActivity(
    Intent(context, MainActivity::class.java)
        .setAction(Intent.ACTION_MAIN)
        .addCategory(Intent.CATEGORY_LAUNCHER)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
)

// ---- layout ------------------------------------------------------------------------------------

/**
 * The widget's look (Momentum M8, not drawn: stills approved by the owner): the app's tinted card,
 * the symbol in the logo's colour, today's time with a sage goal line, the streak in a small pill
 * and the sage "Start session" button. Also drawn by the debug host for stills and the picker preview.
 */
@Composable
fun WidgetContent(ui: WidgetUi, onRecord: Action, onOpen: Action) {
    val size = LocalSize.current
    val small = size.width < StoicWidget.WIDE.width
    Box(
        GlanceModifier
            .fillMaxSize()
            .appWidgetBackground()
            .background(ImageProvider(R.drawable.widget_card))
            .clickable(onOpen),
    ) {
        if (small) SmallLayout(ui, onRecord, withLine = size.height >= StoicWidget.SMALL_TALL.height) else WideLayout(ui, onRecord, roomy = size.width >= StoicWidget.WIDE_ROOMY.width)
    }
}

@Composable
private fun WideLayout(ui: WidgetUi, onRecord: Action, roomy: Boolean) {
    Column(GlanceModifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 11.dp)) {
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Symbol(13.dp, 14.dp)
            Spacer(GlanceModifier.width(6.dp))
            Text("Today", style = text(13, WidgetColors.Soft, FontWeight.Medium))
            Spacer(GlanceModifier.defaultWeight())
            ui.streak?.let { StreakPill(it) }
        }
        Spacer(GlanceModifier.defaultWeight())
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            Column(GlanceModifier.defaultWeight()) {
                Text(ui.today, style = text(28, WidgetColors.Ink, FontWeight.Medium), maxLines = 1)
                Spacer(GlanceModifier.height(2.dp))
                GoalBar(ui.goalFraction)
                Spacer(GlanceModifier.height(4.dp))
                Text(ui.goalLine, style = text(12, WidgetColors.Muted), maxLines = 1)
            }
            Spacer(GlanceModifier.width(12.dp))
            RecordButton(
                if (roomy) ui.button else ui.shortButton,
                onRecord,
                GlanceModifier.height(48.dp).padding(horizontal = 18.dp),
            )
        }
    }
}

@Composable
private fun SmallLayout(ui: WidgetUi, onRecord: Action, withLine: Boolean) {
    Column(GlanceModifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 10.dp)) {
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Symbol(12.dp, 13.dp)
            Spacer(GlanceModifier.width(5.dp))
            Text("Today", style = text(12, WidgetColors.Soft, FontWeight.Medium))
        }
        Text(ui.today, style = text(24, WidgetColors.Ink, FontWeight.Medium), maxLines = 1)
        if (withLine) Text(ui.streak ?: ui.goalLine, style = text(12, WidgetColors.Muted), maxLines = 1)
        Spacer(GlanceModifier.defaultWeight())
        // 40 tall at the smallest size (the time needs the rest); 48 once there is room.
        RecordButton(ui.shortButton, onRecord, GlanceModifier.fillMaxWidth().height(if (withLine) 48.dp else 40.dp))
    }
}

@Composable
private fun Symbol(width: androidx.compose.ui.unit.Dp, height: androidx.compose.ui.unit.Dp) {
    Image(
        ImageProvider(R.drawable.widget_symbol),
        contentDescription = null,
        modifier = GlanceModifier.size(width, height),
        colorFilter = tint(WidgetColors.Logo),
    )
}

/** "5-day streak" with the flame, as Progress's streak pill. */
@Composable
private fun StreakPill(text: String) {
    Row(
        GlanceModifier
            .background(ImageProvider(R.drawable.widget_round_pill))
            .padding(start = 8.dp, end = 10.dp, top = 3.dp, bottom = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(
            ImageProvider(R.drawable.widget_flame),
            contentDescription = null,
            modifier = GlanceModifier.size(12.dp),
            colorFilter = tint(WidgetColors.Accent),
        )
        Spacer(GlanceModifier.width(4.dp))
        Text(text, style = text(12, WidgetColors.Soft, FontWeight.Medium), maxLines = 1)
    }
}

@Composable
private fun GoalBar(fraction: Float) {
    LinearProgressIndicator(
        progress = fraction,
        modifier = GlanceModifier.fillMaxWidth().height(6.dp),
        color = ColorProvider(WidgetColors.ProgressFill),
        backgroundColor = ColorProvider(WidgetColors.ProgressTrack),
    )
}

/** The sage button with the record dot. */
@Composable
private fun RecordButton(label: String, onRecord: Action, modifier: GlanceModifier) {
    Row(
        modifier
            .background(ImageProvider(R.drawable.widget_sage_button))
            .clickable(onRecord)
            .semantics { contentDescription = "$label: open Record in Stoic" },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(
            ImageProvider(R.drawable.widget_dot),
            contentDescription = null,
            modifier = GlanceModifier.size(8.dp),
            colorFilter = tint(WidgetColors.OnButton),
        )
        Spacer(GlanceModifier.width(7.dp))
        Text(label, style = text(14, WidgetColors.OnButton, FontWeight.Medium), maxLines = 1)
    }
}

private fun tint(color: androidx.compose.ui.graphics.Color) = ColorFilter.tint(ColorProvider(color))

private fun text(size: Int, color: androidx.compose.ui.graphics.Color, weight: FontWeight = FontWeight.Normal) =
    TextStyle(color = ColorProvider(color), fontSize = size.sp, fontWeight = weight)
