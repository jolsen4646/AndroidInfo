package com.example.androidinfo.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.androidinfo.R
import com.example.androidinfo.data.InfoAction
import com.example.androidinfo.data.InfoSection
import com.example.androidinfo.nfc.NfcAntennaData

/** Long lists start collapsed so the hardware sections are reachable without much scrolling. */
private val COLLAPSED_BY_DEFAULT = listOf("sensors", "connectivity", "features")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InfoScreen(viewModel: InfoViewModel = viewModel()) {
    val context = LocalContext.current
    val sections by viewModel.sections.collectAsStateWithLifecycle()
    var collapsed by rememberSaveable { mutableStateOf(COLLAPSED_BY_DEFAULT) }
    var antennaOverlay by remember { mutableStateOf<NfcAntennaData?>(null) }

    // NFC, biometric enrolment and similar can change while the app is in the background.
    LifecycleResumeEffect(viewModel) {
        viewModel.refresh()
        onPauseOrDispose { }
    }

    Box(Modifier.fillMaxSize()) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("AndroidInfo") },
                    actions = {
                        IconButton(
                            onClick = { ReportExporter.share(context, sections) },
                            enabled = sections.isNotEmpty(),
                        ) {
                            Icon(painterResource(R.drawable.ic_share), contentDescription = "Share report")
                        }
                    },
                )
            },
        ) { padding ->
            if (sections.isEmpty()) {
                Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(padding),
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(sections, key = { it.id }) { section ->
                        SectionCard(
                            section = section,
                            expanded = section.id !in collapsed,
                            onToggle = {
                                collapsed = if (section.id in collapsed) collapsed - section.id else collapsed + section.id
                            },
                            onAction = { action ->
                                when (action) {
                                    InfoAction.SHOW_NFC_ANTENNA -> antennaOverlay = viewModel.antennaData()
                                }
                            },
                        )
                    }
                }
            }
        }

        antennaOverlay?.let { data ->
            NfcAntennaOverlay(data = data, onDismiss = { antennaOverlay = null })
        }
    }
}

@Composable
private fun SectionCard(
    section: InfoSection,
    expanded: Boolean,
    onToggle: () -> Unit,
    onAction: (InfoAction) -> Unit,
) {
    Card(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggle)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(section.title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            Icon(
                painter = painterResource(R.drawable.ic_expand),
                contentDescription = if (expanded) "Collapse" else "Expand",
                modifier = Modifier.rotate(if (expanded) 180f else 0f),
            )
        }
        AnimatedVisibility(visible = expanded) {
            Column(Modifier.padding(bottom = 8.dp)) {
                section.groups.forEachIndexed { index, group ->
                    if (index > 0) HorizontalDivider(Modifier.padding(vertical = 6.dp))
                    group.title?.let {
                        Text(
                            text = it,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    for (item in group.items) {
                        InfoRow(item, onAction)
                    }
                }
            }
        }
    }
}
