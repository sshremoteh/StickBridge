package com.stickbridge.presentation.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.stickbridge.domain.model.WhatsAppPack
import com.stickbridge.presentation.viewmodel.WhatsAppPreviewViewModel
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WhatsAppPreviewScreen(
    onBack: () -> Unit,
    viewModel: WhatsAppPreviewViewModel = hiltViewModel()
) {
    val splitResult by viewModel.splitResult.collectAsStateWithLifecycle()
    val targets = viewModel.installedTargets
    var editingPack by remember { mutableStateOf<WhatsAppPack?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("WhatsApp Packs") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        val packs = splitResult?.validPacks.orEmpty()
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            splitResult?.let { res ->
                if (res.excludedStaticCount > 0 || res.excludedAnimatedCount > 0) {
                    item {
                        Card(shape = RoundedCornerShape(14.dp)) {
                            Text(
                                text = "WhatsApp requires 3–30 stickers per pack. Excluded under minimum: " +
                                    "${res.excludedStaticCount} static, ${res.excludedAnimatedCount} animated.",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                }
            }

            itemsIndexed(packs, key = { _, p -> p.identifier }) { _, pack ->
                WhatsAppPackCard(
                    pack = pack,
                    installedTargets = targets,
                    onEdit = { editingPack = pack },
                    onAddToWhatsApp = { pkg -> viewModel.addToWhatsApp(pack, pkg) },
                    onSetCover = { path -> viewModel.updateMetadata(pack.name, pack.publisher, path) }
                )
            }
        }
    }

    editingPack?.let { pack ->
        var name by remember(pack) { mutableStateOf(pack.name) }
        var publisher by remember(pack) { mutableStateOf(pack.publisher) }
        AlertDialog(
            onDismissRequest = { editingPack = null },
            title = { Text("Edit Pack Info") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Pack Name") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = publisher,
                        onValueChange = { publisher = it },
                        label = { Text("Publisher") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.updateMetadata(name, publisher, pack.trayImagePath)
                    editingPack = null
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { editingPack = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun WhatsAppPackCard(
    pack: WhatsAppPack,
    installedTargets: List<Pair<String, String>>,
    onEdit: () -> Unit,
    onAddToWhatsApp: (String?) -> Unit,
    onSetCover: (String) -> Unit
) {
    Card(shape = RoundedCornerShape(20.dp)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(12.dp)),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    AsyncImage(
                        model = File(pack.trayImagePath),
                        contentDescription = "Pack Cover",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(pack.name, style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${pack.publisher} • ${pack.stickers.size} stickers",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                AssistChip(
                    onClick = {},
                    label = { Text(if (pack.isAnimated) "Animated" else "Static") }
                )
                IconButton(onClick = onEdit) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Edit")
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(pack.stickers, key = { _, s -> s.id }) { _, sticker ->
                    Surface(
                        modifier = Modifier
                            .size(68.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                sticker.convertedFilePath?.let(onSetCover)
                            },
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    ) {
                        sticker.convertedFilePath?.let { path ->
                            AsyncImage(
                                model = File(path),
                                contentDescription = sticker.emoji,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            }

            if (installedTargets.size <= 1) {
                Button(
                    onClick = { onAddToWhatsApp(installedTargets.firstOrNull()?.first) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Add to WhatsApp")
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    installedTargets.forEach { (pkg, label) ->
                        OutlinedButton(
                            onClick = { onAddToWhatsApp(pkg) },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Add to $label")
                        }
                    }
                }
            }
        }
    }
}
