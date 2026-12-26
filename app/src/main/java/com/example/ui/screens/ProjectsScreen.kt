package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.DubbingProjectEntity
import com.example.data.MediaType
import com.example.ui.BouncyGlassButton
import com.example.ui.FormatUtils
import com.example.ui.GlassCard
import com.example.ui.StatusPill
import com.example.ui.theme.GlassSurfaceStrong
import com.example.ui.theme.RoseError
import com.example.ui.theme.SkyBlueDeep
import com.example.ui.theme.SkyBlueSoft
import com.example.ui.theme.SoftLavenderDeep
import com.example.ui.theme.SoftLavenderSoft
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.io.File

@Composable
fun ProjectsScreen(
    projects: List<DubbingProjectEntity>,
    onOpenProject: (Long) -> Unit,
    onRenameProject: (DubbingProjectEntity, String) -> Unit,
    onDeleteProject: (DubbingProjectEntity) -> Unit,
    onGoToCreate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var pendingDelete by remember { mutableStateOf<DubbingProjectEntity?>(null) }
    var pendingRename by remember { mutableStateOf<DubbingProjectEntity?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
    ) {
        Text(
            text = stringResource(R.string.projects_title),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = TextPrimary,
            modifier = Modifier.padding(top = 18.dp, bottom = 14.dp),
        )

        if (projects.isEmpty()) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = 72.dp),
            ) {
                GlassCard(
                    cornerRadius = 32.dp,
                    shadowElevation = 6.dp,
                    modifier = Modifier.size(96.dp),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxSize()
                            .background(SkyBlueSoft),
                    ) {
                        Icon(
                            Icons.Rounded.VideoLibrary,
                            contentDescription = stringResource(R.string.cd_empty_projects),
                            tint = SkyBlueDeep,
                            modifier = Modifier.size(40.dp),
                        )
                    }
                }
                Spacer(Modifier.height(20.dp))
                Text(
                    text = stringResource(R.string.projects_empty_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.projects_empty_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(22.dp))
                BouncyGlassButton(
                    onClick = onGoToCreate,
                    cornerRadius = 18.dp,
                    modifier = Modifier
                        .height(50.dp)
                        .testTag("empty_go_create_button"),
                ) {
                    Text(
                        text = stringResource(R.string.projects_start_now),
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 24.dp),
                    )
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(projects, key = { it.id }) { proj ->
                    val isImage = proj.mediaType == MediaType.IMAGE.name
                    GlassCard(
                        cornerRadius = 22.dp,
                        shadowElevation = 5.dp,
                        onClick = { onOpenProject(proj.id) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("project_card_${proj.id}"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 82.dp, height = 68.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(if (isImage) SoftLavenderSoft else SkyBlueSoft)
                            ) {
                                val thumb = proj.thumbnailPath?.let { File(it) }
                                if (thumb != null && thumb.exists()) {
                                    AsyncImage(
                                        model = thumb,
                                        contentDescription = proj.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                } else {
                                    Icon(
                                        imageVector = if (isImage) Icons.Rounded.Image else Icons.Rounded.Videocam,
                                        contentDescription = null,
                                        tint = if (isImage) SoftLavenderDeep else SkyBlueDeep,
                                        modifier = Modifier
                                            .size(24.dp)
                                            .align(Alignment.Center),
                                    )
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = proj.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = "${if (isImage) "รูปภาพ" else "วิดีโอ"} • ${FormatUtils.formatMs(proj.durationMs)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                )
                                Spacer(Modifier.height(6.dp))
                                StatusPill(
                                    label = FormatUtils.statusLabel(proj.status),
                                    color = FormatUtils.statusColor(proj.status),
                                )
                            }
                            IconButton(
                                onClick = { pendingRename = proj },
                                modifier = Modifier.testTag("rename_project_${proj.id}"),
                            ) {
                                Icon(
                                    Icons.Rounded.Edit,
                                    contentDescription = "เปลี่ยนชื่อโปรเจกต์",
                                    tint = TextMuted,
                                )
                            }
                            IconButton(
                                onClick = { pendingDelete = proj },
                                modifier = Modifier.testTag("delete_project_${proj.id}"),
                            ) {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    contentDescription = stringResource(R.string.action_delete),
                                    tint = TextMuted,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = GlassSurfaceStrong,
            shape = RoundedCornerShape(26.dp),
            title = { Text("ลบผลงานนี้?", color = TextPrimary) },
            text = {
                Text(
                    "ไฟล์เสียงพากย์และบทสนทนาของ \"${target.title}\" จะถูกลบออกจากเครื่อง",
                    color = TextSecondary,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteProject(target)
                        pendingDelete = null
                    }
                ) {
                    Text("ลบ", color = RoseError, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text("ยกเลิก", color = TextSecondary)
                }
            },
        )
    }

    pendingRename?.let { target ->
        var draftTitle by remember(target.id) { mutableStateOf(target.title) }
        AlertDialog(
            onDismissRequest = { pendingRename = null },
            containerColor = GlassSurfaceStrong,
            shape = RoundedCornerShape(26.dp),
            title = { Text("เปลี่ยนชื่อโปรเจกต์", color = TextPrimary) },
            text = {
                OutlinedTextField(
                    value = draftTitle,
                    onValueChange = { draftTitle = it },
                    singleLine = true,
                    label = { Text("ชื่อโปรเจกต์") },
                    modifier = Modifier.testTag("rename_project_input"),
                )
            },
            confirmButton = {
                TextButton(
                    enabled = draftTitle.isNotBlank(),
                    onClick = {
                        onRenameProject(target, draftTitle)
                        pendingRename = null
                    },
                    modifier = Modifier.testTag("rename_project_confirm"),
                ) {
                    Text("บันทึก", color = SkyBlueDeep, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingRename = null }) {
                    Text("ยกเลิก", color = TextSecondary)
                }
            },
        )
    }
}
