package com.ayan.keepup.core.designsystem.theme

import androidx.compose.ui.graphics.Color
import com.ayan.keepup.domain.model.RecapFrame

/** Polaroid paper for each Recap "frame" swatch (04_Recap.html), on screen and in the export. */
fun RecapFrame.paperColor(): Color = when (this) {
    RecapFrame.White -> FocusColors.PolaroidPaper
    RecapFrame.Blush -> FocusColors.Blush
    RecapFrame.Sage -> FocusColors.SageLight
    RecapFrame.Lilac -> FocusColors.Lilac
}

/**
 * The pastel of the washi tape on a polaroid of this frame colour, chosen to stand out
 * from the paper (blush tape vanished on the blush frame). Drawn at 80% like all tape
 * in the designs (`FocusColors.tape`).
 */
fun RecapFrame.tapeColor(): Color = when (this) {
    RecapFrame.White -> FocusColors.Blush
    RecapFrame.Blush -> FocusColors.Butter
    RecapFrame.Sage -> FocusColors.Blush
    // Sage light was too faint on lilac; the stronger sage border colour shows (owner, 13 Dec).
    RecapFrame.Lilac -> FocusColors.SageBorder
}
