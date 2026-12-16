package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.CreatorProfile
import com.example.data.model.LibraryCategory
import com.example.data.model.PublishedMovie
import com.example.data.model.StudioFormat
import com.example.data.model.StudioLibraryCatalog
import com.example.ui.viewmodel.StudioViewModel
import com.example.ui.viewmodel.UiState

@Composable
fun LibraryCommunityScreen(
    viewModel: StudioViewModel,
    onUseTemplateInStudio: (String, StudioFormat) -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedTab by remember { mutableIntStateOf(0) }

    Column(modifier = modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("AI Content Library") },
                modifier = Modifier.testTag("tab_library"),
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("Community & Market") },
                modifier = Modifier.testTag("tab_community"),
            )
        }

        if (selectedTab == 0) {
            AiContentLibraryTab(
                viewModel = viewModel,
                onUseTemplateInStudio = onUseTemplateInStudio,
            )
        } else {
            CommunityMarketplaceTab(
                viewModel = viewModel,
                onUseTemplateInStudio = onUseTemplateInStudio,
            )
        }
    }
}

@Composable
private fun AiContentLibraryTab(
    viewModel: StudioViewModel,
    onUseTemplateInStudio: (String, StudioFormat) -> Unit,
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(LibraryCategory.ALL) }
    val charactersState by viewModel.charactersState.collectAsStateWithLifecycle()
    val projectsState by viewModel.projectsState.collectAsStateWithLifecycle()

    val filteredAssets = remember(searchQuery, selectedCategory) {
        StudioLibraryCatalog.assets.filter { asset ->
            val catMatch = selectedCategory == LibraryCategory.ALL || asset.category == selectedCategory
            val qMatch = searchQuery.isBlank() ||
                asset.title.contains(searchQuery, ignoreCase = true) ||
                asset.subtitle.contains(searchQuery, ignoreCase = true) ||
                asset.tag.contains(searchQuery, ignoreCase = true)
            catMatch && qMatch
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                label = { Text("Search characters, environments, music, SFX, templates") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("library_search_input"),
            )
        }

        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LibraryCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(cat.label) },
                    )
                }
            }
        }

        // User's own generated characters & scenes summary
        val userChars = (charactersState as? UiState.Success)?.data.orEmpty()
        val userProjects = (projectsState as? UiState.Success)?.data.orEmpty()

        if (selectedCategory == LibraryCategory.ALL && userChars.isNotEmpty()) {
            item {
                Text(
                    text = "Your Generated Characters (${userChars.size})",
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            items(userChars.take(4), key = { "lib_char_${it.id}" }) { char ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(char.name, style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "${char.role} • ${char.voiceStyle} • ${char.language}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                onUseTemplateInStudio(
                                    "Feature character ${char.name} (${char.facialAppearance}, wearing ${char.clothingStyle}).",
                                    StudioFormat.SHORT_FILM,
                                )
                            }
                        ) {
                            Text("Cast")
                        }
                    }
                }
            }
        }

        if (selectedCategory == LibraryCategory.ALL && userProjects.isNotEmpty()) {
            item {
                Text(
                    text = "Your Saved Scenes (${userProjects.sumOf { it.scenes.size }})",
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }

        item {
            Text(
                text = "Curated Production Assets",
                style = MaterialTheme.typography.titleMedium,
            )
        }

        items(filteredAssets, key = { it.id }) { asset ->
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(6.dp),
                        ) {
                            Text(
                                text = asset.tag,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                        Text(asset.title, style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = asset.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Button(
                        onClick = { onUseTemplateInStudio(asset.promptSnippet, asset.suggestedFormat) },
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Use")
                    }
                }
            }
        }
    }
}

@Composable
private fun CommunityMarketplaceTab(
    viewModel: StudioViewModel,
    onUseTemplateInStudio: (String, StudioFormat) -> Unit,
) {
    val moviesState by viewModel.publishedMoviesState.collectAsStateWithLifecycle()
    val creatorsState by viewModel.creatorsState.collectAsStateWithLifecycle()
    val followingState by viewModel.followingState.collectAsStateWithLifecycle()
    val accountState by viewModel.userAccountState.collectAsStateWithLifecycle()
    val comments by viewModel.activeMovieComments.collectAsStateWithLifecycle()

    val account = (accountState as? UiState.Success)?.data
    val followingIds = ((followingState as? UiState.Success)?.data.orEmpty()).map { it.creatorId }.toSet()

    var onlyMarketplace by remember { mutableStateOf(false) }
    var inspectingMovie by remember { mutableStateOf<PublishedMovie?>(null) }
    var reportingMovie by remember { mutableStateOf<PublishedMovie?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = !onlyMarketplace,
                    onClick = { onlyMarketplace = false },
                    label = { Text("All Showcase Films") },
                )
                FilterChip(
                    selected = onlyMarketplace,
                    onClick = { onlyMarketplace = true },
                    label = { Text("Licensed Templates") },
                )
            }
        }

        // Creators to Discover & Follow
        val creators = (creatorsState as? UiState.Success)?.data.orEmpty()
        if (creators.isNotEmpty()) {
            item {
                Text("Discover Filmmakers", style = MaterialTheme.typography.titleMedium)
            }
            items(creators.take(5), key = { "creator_${it.userId}" }) { creator ->
                val isFollowing = creator.userId in followingIds
                val isSelf = creator.userId == viewModel.currentUserId
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(creator.displayName, style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "${creator.specialty} • ${creator.followersCount} followers • ${creator.publishedCount} films",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (!isSelf) {
                            OutlinedButton(
                                onClick = { viewModel.toggleFollow(creator, isFollowing) }
                            ) {
                                Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (isFollowing) "Following" else "Follow")
                            }
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = if (onlyMarketplace) "Marketplace Project Templates" else "Published Community Movies",
                style = MaterialTheme.typography.titleMedium,
            )
        }

        when (val state = moviesState) {
            is UiState.Loading -> {
                item {
                    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
            }
            is UiState.Error -> {
                item {
                    Text(state.message, color = MaterialTheme.colorScheme.error)
                }
            }
            is UiState.Success -> {
                val filtered = state.data.filter { !onlyMarketplace || it.marketplaceTemplate }
                if (filtered.isEmpty()) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "No published movies here yet. Open any project in the Editor and tap Publish to showcase your film or sell a template!",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(18.dp),
                            )
                        }
                    }
                } else {
                    items(filtered, key = { it.id }) { movie ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(movie.title, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            text = "By ${movie.authorName} • ${movie.durationMinutes}m • ${movie.language}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.secondary,
                                        )
                                    }
                                    if (movie.marketplaceTemplate) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.primaryContainer,
                                            shape = RoundedCornerShape(8.dp),
                                        ) {
                                            Text(
                                                text = if (movie.templatePriceUsd > 0) "$${"%.2f".format(movie.templatePriceUsd)}" else "FREE TEMPLATE",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            )
                                        }
                                    }
                                }

                                if (movie.logline.isNotBlank()) {
                                    Text(
                                        text = movie.logline,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Star,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = "${"%.1f".format(movie.averageRating)} (${movie.ratingCount}) • ${movie.commentCount} comments",
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                    Spacer(modifier = Modifier.weight(1f))
                                    IconButton(onClick = { reportingMovie = movie }) {
                                        Icon(
                                            imageVector = Icons.Filled.Flag,
                                            contentDescription = "Report movie",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            inspectingMovie = movie
                                            viewModel.loadCommentsForMovie(movie.id)
                                        }
                                    ) {
                                        Text("Rate & Discuss")
                                    }
                                    if (movie.marketplaceTemplate) {
                                        Button(
                                            onClick = {
                                                onUseTemplateInStudio(
                                                    "Inspired by licensed template '${movie.title}': ${movie.logline}",
                                                    StudioFormat.fromId(movie.format),
                                                )
                                            }
                                        ) {
                                            Text("Remix")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    inspectingMovie?.let { movie ->
        var commentText by remember { mutableStateOf("") }
        var rating by remember { mutableFloatStateOf(5f) }

        AlertDialog(
            onDismissRequest = { inspectingMovie = null },
            title = { Text(movie.title) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "License: ${movie.licenseType}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                    Text("Your Rating: ${rating.toInt()} / 5", style = MaterialTheme.typography.labelLarge)
                    Slider(value = rating, onValueChange = { rating = it }, valueRange = 1f..5f, steps = 3)
                    OutlinedTextField(
                        value = commentText,
                        onValueChange = { commentText = it },
                        label = { Text("Add a review or comment") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("Recent Comments", style = MaterialTheme.typography.labelLarge)
                    comments.take(4).forEach { c ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(8.dp)) {
                                Text("${c.authorName} • ${c.rating}★", style = MaterialTheme.typography.labelSmall)
                                Text(c.text, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.submitComment(
                            movieId = movie.id,
                            authorName = account?.displayName ?: "Viewer",
                            text = commentText,
                            rating = rating.toLong(),
                        )
                        commentText = ""
                    },
                    enabled = commentText.isNotBlank(),
                ) {
                    Text("Post Review")
                }
            },
            dismissButton = {
                TextButton(onClick = { inspectingMovie = null }) { Text("Close") }
            }
        )
    }

    reportingMovie?.let { movie ->
        var reason by remember { mutableStateOf("Copyright or Unauthorized Likeness") }
        var details by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { reportingMovie = null },
            title = { Text("Report Content") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Reporting '${movie.title}'", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it },
                        label = { Text("Reason") },
                    )
                    OutlinedTextField(
                        value = details,
                        onValueChange = { details = it },
                        label = { Text("Additional details") },
                        minLines = 2,
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.submitReport(
                            targetId = movie.id,
                            targetType = "MOVIE",
                            reason = reason,
                            details = details,
                        )
                        reportingMovie = null
                    },
                    enabled = reason.isNotBlank(),
                ) {
                    Text("Submit Report")
                }
            },
            dismissButton = {
                TextButton(onClick = { reportingMovie = null }) { Text("Cancel") }
            }
        )
    }
}
