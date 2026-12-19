package com.aegis.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.FormatQuote
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aegis.app.domain.model.MotivationalWallpaper
import com.aegis.app.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MotivationalSettingsScreen(
    isEnabled: Boolean,
    wallpapers: List<MotivationalWallpaper>,
    onToggleEnabled: (Boolean) -> Unit,
    onAddCustomWallpaper: (String, String, String) -> Unit,
    onDeleteCustomWallpaper: (String) -> Unit,
    onNavigateBack: () -> Unit
) {
    var showAddDialog by remember { mutableStateOf(false) }
    var currentPreview by remember(wallpapers) {
        mutableStateOf(wallpapers.randomOrNull() ?: MotivationalWallpaper.PRESET_WALLPAPERS.first())
    }

    fun shufflePreview() {
        val next = wallpapers.filter { it.id != currentPreview.id }.randomOrNull() ?: currentPreview
        currentPreview = next
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Motivational Wallpapers") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Filled.ArrowBack, "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { showAddDialog = true }) {
                        Icon(Icons.Filled.Add, "Add Custom Quote")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = DarkBackground)
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                containerColor = AegisPurple,
                contentColor = Color.White
            ) {
                Icon(Icons.Filled.Add, "Add Quote")
            }
        },
        containerColor = DarkBackground
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            contentPadding = PaddingValues(bottom = 80.dp, top = 8.dp)
        ) {
            // ─── Enable / Disable Toggle Card ───
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = DarkSurface)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.FormatQuote,
                                contentDescription = null,
                                tint = AegisPurple,
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Show Wallpapers on Restriction",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Shuffles motivational quotes whenever an app is blocked during restricted time",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                        }
                        Switch(
                            checked = isEnabled,
                            onCheckedChange = onToggleEnabled,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = AegisPurple
                            )
                        )
                    }
                }
            }

            // ─── Live Wallpaper Card Preview ───
            item {
                Text(
                    text = "Live Preview",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold
                )
            }

            item {
                WallpaperCardPreview(
                    wallpaper = currentPreview,
                    onShuffle = { shufflePreview() }
                )
            }

            // ─── Wallpapers & Quotes Library Header ───
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Quotes Library (${wallpapers.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    TextButton(onClick = { showAddDialog = true }) {
                        Icon(Icons.Filled.Add, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add Custom")
                    }
                }
            }

            // ─── Custom Quotes Section (if any) ───
            val customQuotes = wallpapers.filter { it.isCustom }
            if (customQuotes.isNotEmpty()) {
                item {
                    Text(
                        text = "Your Custom Quotes",
                        style = MaterialTheme.typography.labelMedium,
                        color = AegisPurple
                    )
                }

                items(customQuotes, key = { it.id }) { quoteItem ->
                    WallpaperLibraryItem(
                        wallpaper = quoteItem,
                        onDelete = { onDeleteCustomWallpaper(quoteItem.id) }
                    )
                }
            }

            // ─── Preset Quotes Section ───
            item {
                Text(
                    text = "Built-in Motivational Quotes",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary
                )
            }

            items(wallpapers.filter { !it.isCustom }, key = { it.id }) { quoteItem ->
                WallpaperLibraryItem(
                    wallpaper = quoteItem,
                    onDelete = null
                )
            }
        }
    }

    if (showAddDialog) {
        AddCustomQuoteDialog(
            onDismiss = { showAddDialog = false },
            onConfirm = { quote, author, category ->
                onAddCustomWallpaper(quote, author, category)
                showAddDialog = false
            }
        )
    }
}

@Composable
fun WallpaperCardPreview(
    wallpaper: MotivationalWallpaper,
    onShuffle: () -> Unit
) {
    val bgGradient = Brush.linearGradient(
        listOf(
            Color(wallpaper.gradientColorStart),
            Color(wallpaper.gradientColorEnd)
        )
    )

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(bgGradient)
                .padding(24.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxWidth()
            ) {
                // Category Tag
                Surface(
                    color = Color.White.copy(alpha = 0.15f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = wallpaper.category.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                }

                Spacer(Modifier.height(16.dp))

                Icon(
                    imageVector = Icons.Outlined.FormatQuote,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.6f),
                    modifier = Modifier.size(36.dp)
                )

                Spacer(Modifier.height(8.dp))

                Text(
                    text = "\"${wallpaper.quote}\"",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontStyle = FontStyle.Italic,
                    textAlign = TextAlign.Center,
                    lineHeight = 24.sp
                )

                Spacer(Modifier.height(12.dp))

                Text(
                    text = "— ${wallpaper.author}",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White.copy(alpha = 0.85f),
                    fontWeight = FontWeight.Medium
                )

                Spacer(Modifier.height(20.dp))

                OutlinedButton(
                    onClick = onShuffle,
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = Color.White
                    ),
                    border = ButtonDefaults.outlinedButtonBorder(enabled = true).copy(
                        brush = Brush.horizontalGradient(listOf(Color.White.copy(alpha = 0.6f), Color.White.copy(alpha = 0.6f)))
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Outlined.Shuffle, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Shuffle Wallpaper Quote", fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
fun WallpaperLibraryItem(
    wallpaper: MotivationalWallpaper,
    onDelete: (() -> Unit)?
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = DarkSurface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .background(Color(wallpaper.gradientColorStart), RoundedCornerShape(5.dp))
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "\"${wallpaper.quote}\"",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.Medium
                )
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "— ${wallpaper.author}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "• ${wallpaper.category}",
                        style = MaterialTheme.typography.labelSmall,
                        color = AegisPurple
                    )
                }
            }
            if (onDelete != null) {
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Filled.Delete,
                        contentDescription = "Delete Quote",
                        tint = BlockedRed.copy(alpha = 0.8f)
                    )
                }
            }
        }
    }
}

@Composable
fun AddCustomQuoteDialog(
    onDismiss: () -> Unit,
    onConfirm: (quote: String, author: String, category: String) -> Unit
) {
    var quoteText by remember { mutableStateOf("") }
    var authorText by remember { mutableStateOf("") }
    var categoryText by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Add Motivational Quote", color = TextPrimary, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "Create your personal motivational quote to stay focused when temptation arises.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                OutlinedTextField(
                    value = quoteText,
                    onValueChange = { quoteText = it },
                    label = { Text("Motivational Quote") },
                    placeholder = { Text("e.g. Put down the phone and work on your dream.") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                    maxLines = 4
                )
                OutlinedTextField(
                    value = authorText,
                    onValueChange = { authorText = it },
                    label = { Text("Author / Source (Optional)") },
                    placeholder = { Text("e.g. My Future Self") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                OutlinedTextField(
                    value = categoryText,
                    onValueChange = { categoryText = it },
                    label = { Text("Category Tag (Optional)") },
                    placeholder = { Text("e.g. Focus, Discipline, Vision") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (quoteText.isNotBlank()) {
                        onConfirm(
                            quoteText.trim(),
                            authorText.trim().ifEmpty { "Personal Note" },
                            categoryText.trim().ifEmpty { "Custom" }
                        )
                    }
                },
                enabled = quoteText.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = AegisPurple)
            ) {
                Text("Add Quote")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextSecondary)
            }
        },
        containerColor = DarkSurface
    )
}
