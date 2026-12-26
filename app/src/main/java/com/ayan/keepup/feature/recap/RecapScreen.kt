package com.ayan.keepup.feature.recap

import android.Manifest
import android.content.ActivityNotFoundException
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ayan.keepup.core.designsystem.component.stoic.SectionHeading
import com.ayan.keepup.core.designsystem.component.stoic.SegmentedChips
import com.ayan.keepup.core.designsystem.component.stoic.StepDots
import com.ayan.keepup.core.designsystem.component.stoic.StoicButton
import com.ayan.keepup.core.designsystem.component.stoic.StoicButtonColor
import com.ayan.keepup.core.designsystem.component.stoic.StoicPushedPage
import com.ayan.keepup.core.designsystem.component.stoic.stoicPage
import com.ayan.keepup.core.designsystem.icon.KitIcon
import com.ayan.keepup.core.designsystem.icon.StoicIcons
import com.ayan.keepup.core.designsystem.theme.LightBarIconsWhileShown
import com.ayan.keepup.core.designsystem.theme.StoicColors
import com.ayan.keepup.core.designsystem.theme.StoicType
import com.ayan.keepup.data.share.ShareTarget
import com.ayan.keepup.data.timelapse.RecapPainter
import com.ayan.keepup.domain.model.RecapCard
import com.ayan.keepup.domain.model.StickerBackground
import com.ayan.keepup.domain.model.StickerInk
import com.ayan.keepup.domain.model.StickerLayout
import com.ayan.keepup.feature.studio.Destination
import com.ayan.keepup.feature.studio.POST_DESTINATIONS
import com.ayan.keepup.feature.studio.ShareSheet
import com.ayan.keepup.feature.studio.ShareUi
import com.ayan.keepup.feature.studio.StickerEditor
import com.ayan.keepup.feature.studio.StickerStage
import com.ayan.keepup.feature.studio.VIDEO_DESTINATIONS
import com.ayan.keepup.feature.studio.rememberBackgroundPickers
import com.ayan.keepup.feature.studio.shareMessage

/** The share sheet's rows for a 9:16 card (a PNG): a story first, as the cards are made for one. */
private val CARD_DESTINATIONS = listOf(
    Destination("Instagram Story", "Share this card to your story", KitIcon.Camera, ShareTarget.InstagramStory),
    Destination("WhatsApp Status", "Share to your status", KitIcon.Chat, ShareTarget.WhatsAppStatus),
    Destination("More apps", "Open device sharing options", KitIcon.More, ShareTarget.MoreApps),
    Destination("Save PNG", "Save a copy to your device", KitIcon.Download, null),
)

/** Which share sheet is open: the card on screen, or the totals sticker in the editor. */
private enum class RecapSheet { Card, Sticker }

/**
 * A monthly recap or Year in Focus (Phase 4 T9; not in Figma, shown to the owner as phone stills):
 * the story cards side by side (swipe), "Share this card", then the totals sticker with its ink and
 * the studio's sticker editor for the user's own photo or video.
 */
@Composable
fun RecapScreen(onBack: () -> Unit, viewModel: RecapViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val share by viewModel.share.collectAsStateWithLifecycle()
    val editor by viewModel.editor.collectAsStateWithLifecycle()
    val editorPhoto by viewModel.editorPhoto.collectAsStateWithLifecycle()
    val ink by viewModel.ink.collectAsStateWithLifecycle()
    val ready = state as? RecapUi.Ready
    val pager = rememberPagerState { ready?.cards?.size ?: 0 }
    var sheetOpen by rememberSaveable { mutableStateOf(false) }
    // Kept after closing, so the sheet keeps its rows while it slides away.
    var sheetKind by rememberSaveable { mutableStateOf(RecapSheet.Card) }
    // Where the "Making it… / Saved ✓" line shows: under the card's button or the sticker's.
    var messageAtSticker by rememberSaveable { mutableStateOf(false) }

    // Android 8–9 only: saving into the gallery needs the storage permission, asked on Save.
    val askStorage = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) viewModel.retrySave() else viewModel.storagePermissionDenied()
    }
    LaunchedEffect(share) {
        if (share == ShareUi.NeedsPermission) askStorage.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
    }
    val context = LocalContext.current
    LaunchedEffect(viewModel) {
        viewModel.shareRequests.collect { intent ->
            try {
                context.startActivity(intent)
            } catch (e: ActivityNotFoundException) {
                context.startActivity(viewModel.chooser(intent))
            }
        }
    }
    val pickers = rememberBackgroundPickers(viewModel::pickBackground)

    BackHandler(enabled = sheetOpen || editor != null) {
        if (sheetOpen) sheetOpen = false else viewModel.closeEditor()
    }

    Box(Modifier.fillMaxSize().stoicPage()) {
        when (val s = state) {
            RecapUi.Loading -> Unit
            is RecapUi.Empty -> StoicPushedPage(s.title, onBack) {
                Text("There's no focus left to recap here.", style = StoicType.BodySmall, color = StoicColors.Soft)
            }
            is RecapUi.Ready -> RecapContent(
                ready = s,
                pager = pager,
                ink = ink,
                cardMessage = shareMessage(share).takeIf { !messageAtSticker },
                stickerMessage = shareMessage(share).takeIf { messageAtSticker },
                busy = share is ShareUi.Making,
                onBack = onBack,
                onShareCard = {
                    messageAtSticker = false
                    viewModel.clearSaved()
                    sheetKind = RecapSheet.Card
                    sheetOpen = true
                },
                onPickInk = viewModel::pickInk,
                onOpenEditor = viewModel::openEditor,
                onSaveSticker = {
                    messageAtSticker = true
                    viewModel.saveSticker()
                },
            )
        }

        val editing = editor
        if (editing != null && ready != null) {
            StickerEditor(
                editor = editing,
                photo = editorPhoto,
                layout = StickerLayout.Totals,
                ink = ink,
                content = ready.sticker,
                shareMessage = shareMessage(share),
                busy = share is ShareUi.Making,
                onPickMedia = pickers.pickMedia,
                onTakePhoto = pickers.takePhoto,
                onPickFrame = viewModel::pickFrame,
                onMove = viewModel::moveSticker,
                onShare = {
                    sheetKind = RecapSheet.Sticker
                    sheetOpen = true
                },
                onClose = viewModel::closeEditor,
            )
        }

        // The share sheet: scrim fades, sheet slides up from the bottom (as in the studio).
        AnimatedVisibility(sheetOpen && ready != null, enter = fadeIn(), exit = fadeOut()) {
            LightBarIconsWhileShown(bottomSheet = true)
            Box(
                Modifier
                    .fillMaxSize()
                    .background(StoicColors.ScrimShare)
                    .clickable(remember { MutableInteractionSource() }, indication = null) { sheetOpen = false },
            )
        }
        AnimatedVisibility(
            sheetOpen && ready != null,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically { it },
            exit = slideOutVertically { it },
        ) {
            if (ready != null) {
                val forSticker = sheetKind == RecapSheet.Sticker
                val video = forSticker && editor?.background is StickerBackground.Video
                val page = pager.currentPage
                ShareSheet(
                    title = if (forSticker) "Share with your sticker" else "Share this card",
                    subtitle = if (forSticker) "${ready.title} · ${if (video) "MP4" else "PNG"} · ${editor?.frame?.label?.substringAfter("· ").orEmpty()}"
                    else "${ready.title} · card ${page + 1} of ${ready.cards.size} · PNG · 9:16",
                    destinations = when {
                        !forSticker -> CARD_DESTINATIONS
                        video -> VIDEO_DESTINATIONS
                        else -> POST_DESTINATIONS
                    },
                    onPick = { target ->
                        sheetOpen = false
                        if (forSticker) viewModel.shareSticker(target) else viewModel.shareCard(page, target)
                    },
                    onSave = {
                        sheetOpen = false
                        if (forSticker) viewModel.saveSticker() else viewModel.saveCard(page)
                    },
                    onClose = { sheetOpen = false },
                )
            }
        }
    }
}

@Composable
private fun RecapContent(
    ready: RecapUi.Ready,
    pager: PagerState,
    ink: StickerInk,
    cardMessage: String?,
    stickerMessage: String?,
    busy: Boolean,
    onBack: () -> Unit,
    onShareCard: () -> Unit,
    onPickInk: (StickerInk) -> Unit,
    onOpenEditor: () -> Unit,
    onSaveSticker: () -> Unit,
) {
    val context = LocalContext.current
    val painter = remember { RecapPainter(context) }
    StoicPushedPage(ready.title, onBack) {
        Text(ready.subtitle, style = StoicType.BodySmall, color = StoicColors.Soft)
        // The cards side by side, the next ones peeking in at the edges.
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val cardWidth = minOf(maxWidth * 0.74f, 270.dp)
            HorizontalPager(
                pager,
                Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = (maxWidth - cardWidth) / 2),
                pageSize = PageSize.Fixed(cardWidth),
                pageSpacing = 12.dp,
                beyondViewportPageCount = 1,
            ) { page ->
                RecapCardPicture(ready.cards[page], painter, Modifier.width(cardWidth))
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            StepDots(ready.cards.size, pager.currentPage)
        }
        cardMessage?.let { Message(it) }
        StoicButton("Share this card", onShareCard, Modifier.fillMaxWidth(), height = 56.dp, icon = StoicIcons.Share, enabled = !busy)
        Text(
            "PNG · 9:16 story · card ${pager.currentPage + 1} of ${ready.cards.size}",
            style = StoicType.Label,
            color = StoicColors.Soft,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        SectionHeading("Totals sticker", Modifier.padding(top = 14.dp))
        Text(
            "Your totals as a see-through sticker, for your own photo or video.",
            style = StoicType.BodySmall,
            color = StoicColors.Soft,
        )
        StickerStage(null, StickerLayout.Totals, ink, ready.sticker, Modifier.fillMaxWidth().height(190.dp))
        SegmentedChips(listOf("Light ink", "Dark ink"), selectedIndex = ink.ordinal, onSelect = { onPickInk(StickerInk.entries[it]) })
        stickerMessage?.let { Message(it) }
        // One sage button a page (Share this card): the sticker's two are dark, the first with sage text.
        StoicButton(
            "Add to a photo or video", onOpenEditor, Modifier.fillMaxWidth(),
            color = StoicButtonColor.Dark, contentColor = StoicColors.Accent, height = 52.dp, icon = StoicIcons.Photo, enabled = !busy,
        )
        StoicButton("Save sticker (PNG)", onSaveSticker, Modifier.fillMaxWidth(), color = StoicButtonColor.Dark, height = 48.dp, enabled = !busy)
    }
}

@Composable
private fun Message(text: String) {
    Text(text, style = StoicType.Label, color = StoicColors.Soft, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
}

/** A card as it will be shared: drawn by [RecapPainter], the painter of the exported PNG. */
@Composable
private fun RecapCardPicture(card: RecapCard, painter: RecapPainter, modifier: Modifier = Modifier) {
    Canvas(
        modifier
            .aspectRatio(9f / 16f)
            .clip(RoundedCornerShape(20.dp))
            .border(1.dp, StoicColors.PictureRing, RoundedCornerShape(20.dp))
            .semantics { contentDescription = describeCard(card) },
    ) {
        drawIntoCanvas { painter.draw(it.nativeCanvas, card, size.width) }
    }
}
