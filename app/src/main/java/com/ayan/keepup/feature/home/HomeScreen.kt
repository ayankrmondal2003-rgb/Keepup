package com.ayan.keepup.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.maxLengthTrim
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ayan.keepup.core.designsystem.component.AccentTitle
import com.ayan.keepup.core.designsystem.component.AvatarCircle
import com.ayan.keepup.core.designsystem.component.AvatarStack
import com.ayan.keepup.core.designsystem.component.IconCircleButton
import com.ayan.keepup.core.designsystem.component.PastelTag
import com.ayan.keepup.core.designsystem.component.PhotoPlaceholder
import com.ayan.keepup.core.designsystem.component.PillButton
import com.ayan.keepup.core.designsystem.component.PolaroidCard
import com.ayan.keepup.core.designsystem.component.SessionPhoto
import com.ayan.keepup.core.designsystem.component.ProgressRing
import com.ayan.keepup.core.designsystem.component.SectionHeader
import com.ayan.keepup.core.designsystem.component.StickyNote
import com.ayan.keepup.core.designsystem.component.TapeSpec
import com.ayan.keepup.core.designsystem.component.TintedCard
import com.ayan.keepup.core.designsystem.component.TodoRow
import com.ayan.keepup.core.designsystem.icon.FocusIcons
import com.ayan.keepup.core.designsystem.theme.FocusColors
import com.ayan.keepup.core.designsystem.theme.FocusShapes
import com.ayan.keepup.core.designsystem.theme.FocusSpacing
import com.ayan.keepup.core.designsystem.theme.FocusTheme
import com.ayan.keepup.core.designsystem.theme.FocusType
import com.ayan.keepup.core.util.formatGoal
import com.ayan.keepup.core.util.formatStudyTime
import com.ayan.keepup.domain.model.TodoItem
import kotlin.math.roundToInt

/** Home (01_Home.html). [contentPadding] keeps the content clear of the floating nav bar. */
@Composable
fun HomeScreen(
    onStartSession: () -> Unit,
    onOpenJournal: () -> Unit,
    onOpenCircle: () -> Unit,
    onOpenSession: (Long) -> Unit,
    contentPadding: PaddingValues,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    HomeContent(
        state = state,
        contentPadding = contentPadding,
        actions = HomeActions(
            onStartSession = onStartSession,
            onOpenJournal = onOpenJournal,
            onOpenCircle = onOpenCircle,
            onOpenSession = onOpenSession,
            onTodoDone = viewModel::setTodoDone,
            onAddTodo = viewModel::addTodo,
            onDeleteTodo = viewModel::deleteTodo,
        ),
    )
}

data class HomeActions(
    val onStartSession: () -> Unit = {},
    val onOpenJournal: () -> Unit = {},
    val onOpenCircle: () -> Unit = {},
    /** A polaroid was tapped: open that session's recap. */
    val onOpenSession: (Long) -> Unit = {},
    val onTodoDone: (Long, Boolean) -> Unit = { _, _ -> },
    val onAddTodo: (String) -> Unit = {},
    val onDeleteTodo: (Long) -> Unit = {},
)

@Composable
private fun HomeContent(state: HomeUiState, contentPadding: PaddingValues, actions: HomeActions) {
    // Focus "parking spot": finishing a to-do moves focus here, which closes the
    // keyboard without Android handing focus to another text field.
    val screenFocus = remember { FocusRequester() }

    Column(
        Modifier
            .fillMaxSize()
            .background(FocusColors.Background)
            .focusRequester(screenFocus)
            .focusable()
            .windowInsetsPadding(WindowInsets.ime)
            .verticalScroll(rememberScrollState())
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(contentPadding)
            .padding(start = FocusSpacing.ScreenHorizontal, end = FocusSpacing.ScreenHorizontal, top = FocusSpacing.ScreenTopTab),
        verticalArrangement = Arrangement.spacedBy(FocusSpacing.SectionGap),
    ) {
        Header(state, actions.onOpenJournal)
        GoalCard(state)
        Column {
            SectionHeader(
                "today's pages",
                actionText = "see journal",
                onAction = actions.onOpenJournal,
                modifier = Modifier.padding(bottom = 8.dp),
            )
            TodayPages(state.pages, actions.onOpenSession)
        }
        // align-items: stretch → the library card is as tall as the sticky note.
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            TodoNote(
                todos = state.todos,
                onDone = actions.onTodoDone,
                onAdd = actions.onAddTodo,
                onDelete = actions.onDeleteTodo,
                doneTyping = { screenFocus.requestFocus() },
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
            LibraryCard(actions.onOpenCircle, Modifier.fillMaxHeight())
        }
        PillButton("Start a study session", actions.onStartSession, Modifier.fillMaxWidth(), leadingIcon = FocusIcons.Sparkle)
    }
}

@Composable
private fun Header(state: HomeUiState, onOpenJournal: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
        Column(Modifier.weight(1f)) {
            Text(state.dateLine, style = FocusType.DateLine, color = FocusColors.Muted)
            AccentTitle("${state.greeting}, you", "you", FocusType.TitleHome, Modifier.padding(top = 4.dp))
            Text("one page at a time", style = FocusType.HandTagline, color = FocusColors.Muted, modifier = Modifier.padding(top = 2.dp))
        }
        // The mockup's avatar links to "Your journal".
        AvatarCircle(
            "u", FocusColors.Lilac,
            textColor = FocusColors.LilacAvatarInk, borderColor = FocusColors.Card, ringColor = FocusColors.Border,
            modifier = Modifier.clickable(role = Role.Button, onClickLabel = "Open your journal", onClick = onOpenJournal),
        )
    }
}

@Composable
private fun GoalCard(state: HomeUiState) {
    val percent = (state.goalProgress * 100).roundToInt()
    TintedCard(FocusColors.SageLight, Modifier.fillMaxWidth(), contentPadding = PaddingValues(vertical = 16.dp, horizontal = 18.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            ProgressRing(state.goalProgress.coerceIn(0f, 1f), "$percent%", contentDescription = "$percent percent of today's goal")
            Column(Modifier.weight(1f)) {
                Text("today you've studied", style = FocusType.Label, color = FocusColors.SageCardInk)
                Text(formatStudyTime(state.creditedTodaySeconds), style = FocusType.HeroNumber, color = FocusColors.Ink, modifier = Modifier.padding(top = 2.dp))
                Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PastelTag("goal ${formatGoal(state.dailyGoalMinutes)}")
                    if (state.streakDays > 0) PastelTag("${state.streakDays}-day streak")
                }
            }
        }
    }
}

/** The mockup's three polaroid looks (tilt, tape colour/position), reused in turn. */
private data class PageLook(val rotation: Float, val tape: TapeSpec, val dropDp: Int)

private val PageLooks = listOf(
    PageLook(-3f, TapeSpec.small(FocusColors.Butter, 30.dp, 4f), 0),
    PageLook(2f, TapeSpec.small(FocusColors.Blush, 28.dp, -5f), 6),
    PageLook(-1.5f, TapeSpec.small(FocusColors.Lilac, 32.dp, 3f), 0),
)

/**
 * One polaroid per session today. Three fill the row like the mockup; more scroll
 * sideways. With none yet, a faded empty polaroid invites the first one.
 */
@Composable
private fun TodayPages(pages: List<TodayPage>, onOpen: (Long) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 6.dp)) {
        // 102 dp content + 2×6 padding + 2×1 border = 116 dp each; shrink a little on narrow phones.
        val contentWidth: Dp = ((maxWidth / 3) - 14.dp).coerceAtMost(102.dp)
        when {
            pages.isEmpty() -> EmptyPages(contentWidth)
            pages.size == 3 -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                pages.forEachIndexed { i, page -> PagePolaroid(page, PageLooks[i], contentWidth, onOpen) }
            }
            else -> {
                // A scrolling row clips at its own edges, so stretch it out to the screen
                // edges (over the 20 + 4 dp side padding) and pad the content back in:
                // cards then slide off-screen instead of being cut off mid-page.
                val edge = FocusSpacing.ScreenHorizontal + 4.dp
                Row(
                    Modifier
                        .requiredWidth(maxWidth + edge * 2)
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = edge),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    pages.forEachIndexed { i, page -> PagePolaroid(page, PageLooks[i % PageLooks.size], contentWidth, onOpen) }
                }
            }
        }
    }
}

@Composable
private fun PagePolaroid(page: TodayPage, look: PageLook, contentWidth: Dp, onOpen: (Long) -> Unit) {
    PolaroidCard(
        contentWidth = contentWidth,
        // The small polaroid only fits a short caption, so last night's session just says so.
        caption = if (page.fromLastNight) {
            "from last night"
        } else {
            "${page.subject} · ${formatStudyTime(page.creditedSeconds)}"
        },
        framePadding = 6.dp,
        rotationDegrees = look.rotation,
        tape = look.tape,
        captionStyle = FocusType.HandCaptionSmall,
        captionPadding = PaddingValues(top = 3.dp, bottom = 4.dp),
        modifier = Modifier
            .padding(top = look.dropDp.dp)
            .clickable(role = Role.Button, onClickLabel = "Open this session's recap") { onOpen(page.sessionId) },
    ) {
        // A frame from the session's video; the placeholder until the thumbnail is made.
        Box(Modifier.size(width = 90.dp.coerceAtMost(contentWidth), height = 86.dp)) {
            SessionPhoto(page.thumbnailPath, Modifier.fillMaxSize())
            if (page.interrupted) {
                PastelTag(
                    "interrupted",
                    background = FocusColors.Blush,
                    textColor = FocusColors.BlushInk,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 5.dp),
                )
            }
        }
    }
}

@Composable
private fun EmptyPages(contentWidth: Dp) {
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
        PolaroidCard(
            contentWidth = contentWidth,
            caption = "page one?",
            framePadding = 6.dp,
            rotationDegrees = PageLooks[0].rotation,
            tape = PageLooks[0].tape,
            captionStyle = FocusType.HandCaptionSmall,
            captionPadding = PaddingValues(top = 3.dp, bottom = 4.dp),
            modifier = Modifier.alpha(0.6f),
        ) { PhotoPlaceholder(Modifier.size(width = 90.dp.coerceAtMost(contentWidth), height = 86.dp)) }
        Text(
            "nothing on the desk yet today. your first page is one tap away.",
            style = FocusType.HandAside,
            color = FocusColors.Muted,
        )
    }
}

/**
 * The butter sticky note. Tap a line to tick it; "+ add" writes a new one; a long
 * press on any line shows remove buttons until "done".
 */
@Composable
private fun TodoNote(
    todos: List<TodoItem>,
    onDone: (Long, Boolean) -> Unit,
    onAdd: (String) -> Unit,
    onDelete: (Long) -> Unit,
    doneTyping: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var editing by rememberSaveable { mutableStateOf(false) }
    var adding by rememberSaveable { mutableStateOf(false) }
    // Leave edit mode once the list is empty.
    LaunchedEffect(todos.isEmpty()) { if (todos.isEmpty()) editing = false }

    StickyNote(modifier) {
        Text("to-do today", style = FocusType.HandHeading, color = FocusColors.Ink, modifier = Modifier.padding(bottom = 4.dp))
        todos.forEach { item ->
            TodoRow(
                label = item.text,
                done = item.isDone,
                onToggle = { onDone(item.id, it) },
                onLongClick = { editing = !editing; adding = false },
                onLongClickLabel = if (editing) "Stop editing" else "Edit list",
                trailing = if (editing) {
                    {
                        IconCircleButton(
                            FocusIcons.Close, "Remove ${item.text}", { onDelete(item.id) },
                            size = 24.dp, iconSize = 14.dp, iconTint = FocusColors.ButterInk,
                        )
                    }
                } else null,
            )
        }
        when {
            adding -> NewTodoField(onAdd = onAdd, onFinished = { adding = false; doneTyping() })
            editing -> NoteAction("done", onClick = { editing = false })
            else -> NoteAction("+ add", onClick = { adding = true })
        }
    }
}

/** A quiet text line at the bottom of the note ("+ add" / "done"). */
@Composable
private fun NoteAction(text: String, onClick: () -> Unit) {
    Box(
        Modifier
            .heightIn(min = 28.dp)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(text, style = FocusType.Body, color = FocusColors.ButterInk)
    }
}

/**
 * Typing a new to-do, styled like a row with an empty dashed box. Done adds it and
 * stays open for the next one; Done on an empty line (or tapping away) closes it.
 */
@Composable
private fun NewTodoField(onAdd: (String) -> Unit, onFinished: () -> Unit) {
    val text = rememberTextFieldState()
    val focusRequester = remember { FocusRequester() }
    var hadFocus by remember { mutableStateOf(false) }

    fun commit(): Boolean {
        val value = text.text.toString()
        if (value.isBlank()) return false
        onAdd(value)
        text.clearText()
        return true
    }

    Row(
        Modifier.fillMaxWidth().heightIn(min = 28.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // An empty, faded version of the row's checkbox.
        Box(Modifier.size(15.dp).border(1.5.dp, FocusColors.ButterInk.copy(alpha = 0.45f), RoundedCornerShape(4.dp)))
        BasicTextField(
            state = text,
            inputTransformation = InputTransformation.maxLengthTrim(MAX_TODO_LENGTH),
            lineLimits = TextFieldLineLimits.SingleLine,
            textStyle = FocusType.Body.copy(color = FocusColors.Ink),
            cursorBrush = SolidColor(FocusColors.ButterInk),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            onKeyboardAction = {
                if (!commit()) {
                    hadFocus = false
                    onFinished()
                }
            },
            modifier = Modifier
                .weight(1f)
                .focusRequester(focusRequester)
                .onFocusChanged {
                    if (it.isFocused) {
                        hadFocus = true
                    } else if (hadFocus) {
                        hadFocus = false
                        commit()
                        onFinished()
                    }
                }
                .semantics { contentDescription = "New to-do" },
            decorator = { field ->
                Box {
                    if (text.text.isEmpty()) Text("new to-do", style = FocusType.Body, color = FocusColors.ButterInk.copy(alpha = 0.6f))
                    field()
                }
            },
        )
    }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
}

/** "in the library" (fake friends until the Study circle exists). Opens the Circle tab. */
@Composable
private fun LibraryCard(onClick: () -> Unit, modifier: Modifier = Modifier) {
    // CSS width 118 + 12 padding each side = 142 dp.
    Column(
        modifier
            .width(142.dp)
            .heightIn(min = 120.dp)
            .clip(FocusShapes.CardSmall)
            .background(FocusColors.Lilac)
            .clickable(role = Role.Button, onClickLabel = "Open study circle", onClick = onClick)
            .padding(12.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Text("in the library", style = FocusType.Label, color = FocusColors.LilacInk)
        AvatarStack(listOf("r" to FocusColors.Blush, "a" to FocusColors.SageLight, "k" to FocusColors.Butter), cardColor = FocusColors.Lilac)
        Text("3 friends studying now", style = FocusType.CardText, color = FocusColors.Ink)
    }
}

private const val MAX_TODO_LENGTH = 60

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun HomeContentPreview() = FocusTheme {
    HomeContent(
        state = HomeUiState(
            greeting = "Good afternoon",
            dateLine = "Saturday · 12 December",
            creditedTodaySeconds = 272 * 60,
            goalProgress = 0.76f,
            streakDays = 7,
            pages = listOf(
                TodayPage(1, "chem", 130 * 60, false),
                TodayPage(2, "dsa", 85 * 60, true),
                TodayPage(3, "reading", 57 * 60, false),
            ),
            todos = listOf(
                TodoItem(1, "ch. 7 notes", 0, 1),
                TodoItem(2, "20 problems", 0, 1),
                TodoItem(3, "revise formulas", 0),
            ),
        ),
        contentPadding = PaddingValues(bottom = 92.dp),
        actions = HomeActions(),
    )
}
