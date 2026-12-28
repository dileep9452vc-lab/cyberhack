package com.aiscreen.assistant.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aiscreen.assistant.data.AnswerHistoryEntity
import com.aiscreen.assistant.domain.AiConfig
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HistoryScreen(
    config: AiConfig,
    items: List<AnswerHistoryEntity>,
    onVerify: (Long, Boolean?) -> Unit,
    onExport: (List<AnswerHistoryEntity>) -> Unit,
    onClear: () -> Unit
) {
    val accent = parseComposeColor(config.overlayColorHex)
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("All") }
    val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())

    val filtered = items.filter { row ->
        val matchesQuery = query.isBlank() ||
            row.question.contains(query, ignoreCase = true) ||
            row.suggestedAnswer.contains(query, ignoreCase = true) ||
            row.explanation.contains(query, ignoreCase = true)
        val matchesFilter = when (filter) {
            "High %" -> row.confidence >= 0.85 && !row.isUncertain
            "Uncertain" -> row.isUncertain
            "Verified" -> row.verified == true
            else -> true
        }
        matchesQuery && matchesFilter
    }

    Surface(modifier = Modifier.fillMaxSize(), color = BgCharcoal) {
        Column(modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("Answer History", color = TextPrimary, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                    Text("${filtered.size} of ${items.size} saved", color = TextMuted, fontSize = 11.5.sp)
                }
                if (items.isNotEmpty()) {
                    Row {
                        IconButton(onClick = { onExport(filtered) }) {
                            Icon(Icons.Rounded.Share, contentDescription = "Export history", tint = accent)
                        }
                        IconButton(onClick = onClear) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Clear history", tint = AccentRed)
                        }
                    }
                }
            }

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search questions or answers…", color = TextMuted, fontSize = 13.sp) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = TextMuted, modifier = Modifier.size(18.dp)) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accent,
                    unfocusedBorderColor = BorderHairline,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("All", "High %", "Uncertain", "Verified").forEach { f ->
                    val active = filter == f
                    Button(
                        onClick = { filter = f },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (active) accent.copy(alpha = 0.22f) else SurfaceElevated,
                            contentColor = if (active) accent else TextMuted
                        ),
                        border = BorderStroke(1.dp, if (active) accent else BorderHairline),
                        modifier = Modifier.weight(1f)
                    ) { Text(f, fontSize = 10.5.sp, maxLines = 1) }
                }
            }

            if (filtered.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(if (items.isEmpty()) "No saved answers yet." else "No matching entries.", color = TextMuted, fontSize = 14.sp)
                }
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    items(filtered, key = { it.id }) { row ->
                        val rowAccent = if (row.isUncertain) AccentAmber else accent
                        Surface(
                            color = SurfaceGraphite,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, BorderHairline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(13.dp),
                                horizontalArrangement = Arrangement.spacedBy(11.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(rowAccent.copy(alpha = 0.18f))
                                ) {
                                    Text(
                                        if (row.isUncertain) "?" else row.suggestedAnswer.take(2),
                                        color = rowAccent,
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(row.question, color = TextPrimary, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        "${(row.confidence * 100).toInt()}% · ${row.latencyMs}ms · ${timeFormat.format(Date(row.createdAt))}",
                                        color = TextMuted,
                                        fontSize = 11.sp
                                    )
                                }
                                Row {
                                    IconButton(onClick = { onVerify(row.id, if (row.verified == true) null else true) }, modifier = Modifier.size(32.dp)) {
                                        Icon(Icons.Rounded.Check, contentDescription = "Correct", tint = if (row.verified == true) AccentEmerald else TextMuted, modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = { onVerify(row.id, if (row.verified == false) null else false) }, modifier = Modifier.size(32.dp)) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Wrong", tint = if (row.verified == false) AccentRed else TextMuted, modifier = Modifier.size(18.dp))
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