package com.stickbridge.presentation.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.stickbridge.domain.model.PackStatus
import com.stickbridge.presentation.viewmodel.ConversionViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConversionScreen(
    onBack: () -> Unit,
    onConversionFinished: (String) -> Unit,
    viewModel: ConversionViewModel = hiltViewModel()
) {
    val job by viewModel.conversionJob.collectAsStateWithLifecycle()
    val packWithStickers by viewModel.packWithStickers.collectAsStateWithLifecycle()

    val total = job?.totalItems ?: packWithStickers?.stickers?.count { it.isSelected } ?: 0
    val completed = job?.successfulItems ?: 0
    val failed = job?.failedItems ?: 0
    val processed = completed + failed
    val progressFraction = if (total > 0) processed.toFloat() / total else 0f
    val isFinished = job?.status == PackStatus.READY ||
        job?.status == PackStatus.PARTIAL ||
        job?.status == PackStatus.FAILED

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Converting Stickers") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = job?.stage?.ifBlank { "Preparing native media pipeline..." } ?: "Starting conversion...",
                style = MaterialTheme.typography.titleLarge
            )
            Spacer(Modifier.height(8.dp))
            job?.currentStickerName?.takeIf { it.isNotBlank() }?.let { current ->
                Text(
                    text = "Current: $current",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(16.dp))
            LinearProgressIndicator(
                progress = { progressFraction },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = "Completed: $completed / $total   •   Failed: $failed",
                style = MaterialTheme.typography.bodyMedium
            )
            Spacer(Modifier.height(24.dp))

            if (isFinished) {
                Button(
                    onClick = { onConversionFinished(viewModel.packId) },
                    enabled = completed > 0,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Preview WhatsApp Packs")
                }
            } else {
                OutlinedButton(
                    onClick = {
                        viewModel.cancel()
                        onBack()
                    }
                ) {
                    Text("Cancel")
                }
            }
        }
    }
}
