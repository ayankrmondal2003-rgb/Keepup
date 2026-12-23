package com.ayan.keepup.feature.studio

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/** Studio tab: the time-lapse grid ([StudioGridContent]); tapping a card opens its Time-lapse studio. */
@Composable
fun StudioScreen(onOpenSession: (Long) -> Unit, viewModel: StudioViewModel = hiltViewModel()) {
    val sections by viewModel.sections.collectAsStateWithLifecycle()
    StudioGridContent(sections, onOpenSession)
}
