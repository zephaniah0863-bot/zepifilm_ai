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
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.ContentReport
import com.example.data.model.SupportedLanguages
import com.example.data.repository.signOutUser
import com.example.ui.viewmodel.StudioViewModel
import com.example.ui.viewmodel.UiState

@Composable
fun AccountAdminScreen(
    viewModel: StudioViewModel,
    onSignedOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedTab by remember { mutableIntStateOf(0) }

    Column(modifier = modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("Account & Safety") },
                modifier = Modifier.testTag("tab_account"),
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("Admin & Infra") },
                modifier = Modifier.testTag("tab_admin"),
            )
        }

        if (selectedTab == 0) {
            AccountSettingsTab(viewModel = viewModel, onSignedOut = onSignedOut)
        } else {
            AdminAndInfrastructureTab(viewModel = viewModel)
        }
    }
}

@Composable
private fun AccountSettingsTab(
    viewModel: StudioViewModel,
    onSignedOut: () -> Unit,
) {
    val accountState by viewModel.userAccountState.collectAsStateWithLifecycle()
    val reportsState by viewModel.myReportsState.collectAsStateWithLifecycle()
    val account = (accountState as? UiState.Success)?.data

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var displayName by remember(account?.displayName) { mutableStateOf(account?.displayName ?: "Director") }
    var preferredLanguage by remember(account?.preferredLanguage) { mutableStateOf(account?.preferredLanguage ?: "English") }
    var lowBandwidth by remember(account?.lowBandwidthMode) { mutableStateOf(account?.lowBandwidthMode == true) }
    var autoSave by remember(account?.autoSaveEnabled) { mutableStateOf(account?.autoSaveEnabled != false) }

    var appealingReport by remember { mutableStateOf<ContentReport?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Profile & Email Verification Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(account?.displayName ?: "ZepiFilm Creator", style = MaterialTheme.typography.titleLarge)
                            Text(
                                text = viewModel.userEmail.ifBlank { account?.email.orEmpty() },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Surface(
                            color = if (viewModel.isEmailVerified) {
                                MaterialTheme.colorScheme.tertiaryContainer
                            } else {
                                MaterialTheme.colorScheme.errorContainer
                            },
                            shape = RoundedCornerShape(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.VerifiedUser,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp),
                                    tint = if (viewModel.isEmailVerified) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error,
                                )
                                Text(
                                    text = if (viewModel.isEmailVerified) "Verified" else "Unverified",
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Text(
                                text = "Plan: ${account?.subscriptionTier ?: "FREE"}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Text(
                                text = "Credits: ${account?.creditsBalance ?: 100L}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
            }
        }

        // Account & Performance Settings
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("Studio Preferences & Performance", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { displayName = it },
                        label = { Text("Creator Display Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text("Default Language", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        SupportedLanguages.all.forEach { (lang, _) ->
                            FilterChip(
                                selected = preferredLanguage == lang,
                                onClick = { preferredLanguage = lang },
                                label = { Text(lang) },
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Low-Bandwidth Mode", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "Defaults exports to 480p and reduces image downloads on slow connections.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(checked = lowBandwidth, onCheckedChange = { lowBandwidth = it })
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Automatic Project Saving & Recovery", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "Saves checkpoints before AI generation so interrupted runs can resume.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(checked = autoSave, onCheckedChange = { autoSave = it })
                    }
                    Button(
                        onClick = {
                            viewModel.updateAccountSettings(
                                displayName = displayName,
                                preferredLanguage = preferredLanguage,
                                lowBandwidthMode = lowBandwidth,
                                autoSaveEnabled = autoSave,
                            )
                        },
                        modifier = Modifier.fillMaxWidth().testTag("save_settings_button"),
                    ) {
                        Text("Save Account Settings")
                    }
                }
            }
        }

        // Security, Licensing & Password Recovery Note
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Filled.Security, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        Text("Security, Ownership & Consent", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        text = "• Authentication: Secured via Google Sign-In & Credential Manager. Account recovery & password resets are managed by your Google Account; Email/Password auth can additionally be enabled in the Firebase Console.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "• Creator Ownership & Likeness Policy: You retain ownership of original scripts and exports you create. Realistic impersonation of real people's faces or voices without documented consent is strictly prohibited and enforced in Firestore security rules.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // My Reports & Appeals
        val myReports = (reportsState as? UiState.Success)?.data.orEmpty()
        if (myReports.isNotEmpty()) {
            item {
                Text("My Moderation Reports & Appeals", style = MaterialTheme.typography.titleMedium)
            }
            items(myReports, key = { it.id }) { report ->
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
                            Text("${report.targetType}: ${report.reason}", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "Status: ${report.status}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary,
                            )
                        }
                        if (report.status == "RESOLVED") {
                            OutlinedButton(onClick = { appealingReport = report }) {
                                Text("Appeal")
                            }
                        }
                    }
                }
            }
        }

        item {
            OutlinedButton(
                onClick = { signOutUser(credentialManager, scope, onSignedOut) },
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("sign_out_button"),
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Sign Out", fontWeight = FontWeight.Bold)
            }
        }
    }

    appealingReport?.let { report ->
        var appealNote by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { appealingReport = null },
            title = { Text("Submit Appeal") },
            text = {
                OutlinedTextField(
                    value = appealNote,
                    onValueChange = { appealNote = it },
                    label = { Text("Explain why this decision should be reviewed") },
                    minLines = 2,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.submitAppeal(report.id, appealNote)
                        appealingReport = null
                    },
                    enabled = appealNote.isNotBlank(),
                ) {
                    Text("Submit Appeal")
                }
            },
            dismissButton = {
                TextButton(onClick = { appealingReport = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun AdminAndInfrastructureTab(viewModel: StudioViewModel) {
    val adminReportsState by viewModel.adminReportsState.collectAsStateWithLifecycle()
    val adminRecordsState by viewModel.adminRecordsState.collectAsStateWithLifecycle()
    val adminMoviesState by viewModel.adminMoviesState.collectAsStateWithLifecycle()

    var targetUid by remember { mutableStateOf(viewModel.currentUserId) }
    var summary by remember { mutableStateOf("") }
    var recordType by remember { mutableStateOf("CREDIT_ADJUSTMENT") }
    var amountStr by remember { mutableStateOf("0.0") }
    var creditsStr by remember { mutableStateOf("100") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Production Infrastructure & Paid Components Transparency Matrix (Always visible)
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Filled.CloudQueue, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Operational Infrastructure & Paid Components", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        text = "ZepiFilm AI runs real AI & cloud systems where provisioned, and transparently identifies external infrastructure required for commercial full-motion rendering:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    InfraRow("Auth, Cloud Sync & Moderation DB", "LIVE (Firebase Auth + Firestore + Rules)")
                    InfraRow("AI Director, Screenplay & Subtitles", "LIVE (Gemini 4 Hydrogen + 3.5 Flash-Lite via App Check)")
                    InfraRow("Storyboard & Character Portrait AI", "GEMINI NANO BANANA 2.1 (Requires Firebase Blaze Plan)")
                    InfraRow("Voice Audition & Dialogue Playback", "LIVE ON-DEVICE (Android Multi-Language TTS)")
                    InfraRow("MP4 Animatic + SRT + JSON Export", "LIVE ON-DEVICE (MediaCodec H.264 + MediaMuxer)")
                    InfraRow("Full-Motion Neural Video & Lip-Sync", "REQUIRES EXTERNAL API (Veo / Runway / Kling + GPU Workers)")
                    InfraRow("Cloud Neural Voice Cloning & Music Gen", "REQUIRES EXTERNAL API (Gemini TTS / Lyria / ElevenLabs)")
                    InfraRow("Cloud Video CDN, Billing & Web/iOS Clients", "REQUIRES INFRA (Cloud Storage + Stripe/Play Billing + KMP/Web)")
                }
            }
        }

        // Administrator Console (Strict verified admin enforcement)
        if (!viewModel.isAdmin) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                            Text("Administrator Dashboard (Restricted)", style = MaterialTheme.typography.titleMedium)
                        }
                        Text(
                            text = "Administrator controls (user/subscription management, credit grants, payment & refund logs, and global content moderation) are restricted to verified administrators in Firestore security rules.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        } else {
            val reports = (adminReportsState as? UiState.Success)?.data.orEmpty()
            val records = (adminRecordsState as? UiState.Success)?.data.orEmpty()
            val movies = (adminMoviesState as? UiState.Success)?.data.orEmpty()

            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text("Admin Telemetry Overview", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "Published Catalog: ${movies.size} • Open/Total Reports: ${reports.count { it.status == "OPEN" }}/${reports.size} • Audit Records: ${records.size}",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }

            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text("Log Subscription, Credit, Payment, Refund or Security Action", style = MaterialTheme.typography.titleSmall)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            listOf("CREDIT_ADJUSTMENT", "SUBSCRIPTION", "PAYMENT", "REFUND", "SECURITY_ALERT").forEach { t ->
                                FilterChip(
                                    selected = recordType == t,
                                    onClick = { recordType = t },
                                    label = { Text(t) },
                                )
                            }
                        }
                        OutlinedTextField(value = targetUid, onValueChange = { targetUid = it }, label = { Text("Target User ID") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = summary, onValueChange = { summary = it }, label = { Text("Action Summary") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = amountStr, onValueChange = { amountStr = it }, label = { Text("Amount USD") }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = creditsStr, onValueChange = { creditsStr = it }, label = { Text("Credits Delta") }, singleLine = true, modifier = Modifier.weight(1f))
                        }
                        Button(
                            onClick = {
                                viewModel.adminCreateRecord(
                                    targetUserId = targetUid,
                                    recordType = recordType,
                                    summary = summary,
                                    amountUsd = amountStr.toDoubleOrNull() ?: 0.0,
                                    creditsDelta = creditsStr.toLongOrNull() ?: 0L,
                                )
                                summary = ""
                            },
                            enabled = summary.isNotBlank(),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Record Admin Action")
                        }
                    }
                }
            }

            if (reports.isNotEmpty()) {
                item { Text("Moderation Reports Queue", style = MaterialTheme.typography.titleMedium) }
                items(reports, key = { "adm_rep_${it.id}" }) { rep ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("${rep.targetType} (${rep.targetId}) • ${rep.status}", style = MaterialTheme.typography.titleSmall)
                            Text("Reason: ${rep.reason}", style = MaterialTheme.typography.bodySmall)
                            if (rep.appealNote.isNotBlank()) {
                                Text("Appeal: ${rep.appealNote}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { viewModel.adminResolveReport(rep.id, "UNDER_REVIEW") }) {
                                    Text("Review")
                                }
                                Button(onClick = { viewModel.adminResolveReport(rep.id, "RESOLVED") }) {
                                    Text("Resolve")
                                }
                            }
                        }
                    }
                }
            }

            if (movies.isNotEmpty()) {
                item { Text("Published Content Moderation", style = MaterialTheme.typography.titleMedium) }
                items(movies, key = { "adm_mov_${it.id}" }) { mov ->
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
                                Text(mov.title, style = MaterialTheme.typography.titleSmall)
                                Text("Status: ${mov.moderationStatus}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(onClick = { viewModel.adminModerateMovie(mov.id, "APPROVED") }) { Text("Approve") }
                                OutlinedButton(onClick = { viewModel.adminModerateMovie(mov.id, "REMOVED") }) { Text("Remove") }
                            }
                        }
                    }
                }
            }

            if (records.isNotEmpty()) {
                item { Text("Recent Admin Audit Records", style = MaterialTheme.typography.titleMedium) }
                items(records.take(10), key = { "adm_rec_${it.id}" }) { rec ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text("${rec.recordType} • ${rec.status}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            Text(rec.summary, style = MaterialTheme.typography.bodySmall)
                            Text(
                                text = "User: ${rec.targetUserId} | USD: ${rec.amountUsd} | Credits: ${rec.creditsDelta}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InfraRow(component: String, status: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = component,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = status,
            style = MaterialTheme.typography.labelSmall,
            color = if (status.startsWith("LIVE")) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
        )
    }
}
