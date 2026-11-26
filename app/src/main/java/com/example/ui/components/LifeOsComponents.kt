package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.provider.CalendarContract
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.*
import com.example.domain.LifeOsAnalyticsEngine
import com.example.ui.theme.*
import com.example.viewmodel.LifeOsUiState
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max

@Composable
fun TelemetryCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    contentPadding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(18.dp)
    Surface(
        modifier = modifier
            .then(if (onClick != null) Modifier.clip(shape).clickable(onClick = onClick) else Modifier),
        shape = shape,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
    ) {
        Column(modifier = Modifier.padding(contentPadding), content = content)
    }
}

@Composable
fun SectionHeader(
    title: String,
    subtitle: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (actionLabel != null && onAction != null) {
            TextButton(onClick = onAction) {
                Text(actionLabel, style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.width(4.dp))
                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
fun StatusPill(
    text: String,
    color: Color = MaterialTheme.colorScheme.primary
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = color.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.35f))
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun EmptyModuleCard(
    icon: ImageVector,
    title: String,
    description: String,
    actionLabel: String,
    onAction: () -> Unit,
    testTag: String = "empty_action_button"
) {
    TelemetryCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
            }
            Spacer(Modifier.height(12.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(4.dp))
            Text(
                description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = onAction,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag(testTag)
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(actionLabel)
            }
        }
    }
}

@Composable
fun PerformanceGauge(
    score: Int?,
    modifier: Modifier = Modifier,
    sizeDp: Dp = 112.dp
) {
    val primary = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
    val accent = when {
        score == null -> MaterialTheme.colorScheme.onSurfaceVariant
        score >= 75 -> StatusPositive
        score >= 50 -> StatusWarning
        else -> StatusDanger
    }
    Box(modifier = modifier.size(sizeDp), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeWidth = size.minDimension * 0.11f
            val inset = strokeWidth / 2f
            val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
            drawArc(
                color = track,
                startAngle = 140f,
                sweepAngle = 260f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
            if (score != null) {
                val sweep = (score.coerceIn(0, 100) / 100f) * 260f
                drawArc(
                    brush = Brush.sweepGradient(listOf(primary, accent, primary)),
                    startAngle = 140f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = score?.toString() ?: "—",
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 26.sp,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = if (score != null) "/ 100" else "NO DATA",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun BarSeriesChart(
    values: List<Pair<String, Float>>,
    barColor: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier.fillMaxWidth().height(120.dp)
) {
    if (values.isEmpty()) return
    val maxVal = max(1f, values.maxOf { it.second })
    Column(modifier = modifier) {
        Canvas(modifier = Modifier.fillMaxWidth().weight(1f)) {
            val count = values.size
            val gap = size.width * 0.04f
            val barWidth = (size.width - gap * (count + 1)) / count
            values.forEachIndexed { idx, (_, v) ->
                val ratio = (v / maxVal).coerceIn(0f, 1f)
                val barHeight = size.height * ratio
                val left = gap + idx * (barWidth + gap)
                val top = size.height - barHeight
                drawRoundRect(
                    color = barColor.copy(alpha = 0.85f),
                    topLeft = Offset(left, top),
                    size = Size(barWidth.coerceAtLeast(4f), barHeight.coerceAtLeast(4f)),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(8f, 8f)
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
            values.forEach { (label, _) ->
                Text(
                    text = label.take(6),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun ActivityHeatmapGrid(
    intensities: List<Int>, // 28 days, 0..3
    modifier: Modifier = Modifier
) {
    val base = MaterialTheme.colorScheme.primary
    val empty = MaterialTheme.colorScheme.surfaceVariant
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        intensities.chunked(7).forEach { week ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                week.forEach { level ->
                    val cellColor = when (level) {
                        0 -> empty
                        1 -> base.copy(alpha = 0.30f)
                        2 -> base.copy(alpha = 0.62f)
                        else -> base
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(22.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(cellColor)
                    )
                }
            }
        }
    }
}

@Composable
fun ChoiceChipRow(
    options: List<String>,
    selected: String,
    onSelect: (String) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        options.forEach { opt ->
            val isSelected = opt == selected
            FilterChip(
                selected = isSelected,
                onClick = { onSelect(opt) },
                label = {
                    Text(
                        opt.replace("_", " "),
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1
                    )
                }
            )
        }
    }
}

@Composable
fun GlobalSearchDialog(
    state: LifeOsUiState,
    onDismiss: () -> Unit,
    onNavigate: (LifeModule) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val q = query.trim().lowercase()

    val results = remember(q, state) {
        if (q.isEmpty()) emptyList()
        else buildList {
            state.tasks.filter { it.title.lowercase().contains(q) || it.category.lowercase().contains(q) }
                .forEach { add(Triple("Task", it.title, LifeModule.DAILY_TASKS)) }
            state.careerGoals.filter { it.title.lowercase().contains(q) || it.targetRole.lowercase().contains(q) }
                .forEach { add(Triple("Career Goal", it.title, LifeModule.CAREER_DEVELOPMENT)) }
            state.courses.filter { it.title.lowercase().contains(q) }
                .forEach { add(Triple("Course", it.title, LifeModule.EDUCATION)) }
            state.lifeGoals.filter { it.title.lowercase().contains(q) }
                .forEach { add(Triple("Life Goal", it.title, LifeModule.LIFE_GOALS)) }
            state.transactions.filter { it.title.lowercase().contains(q) || it.category.lowercase().contains(q) }
                .forEach { add(Triple("Finance", "${it.title} (${it.amount} ${it.currency})", LifeModule.FINANCES)) }
            state.investments.filter { it.companyName.lowercase().contains(q) || it.ticker.lowercase().contains(q) }
                .forEach { add(Triple("Investment", "${it.companyName} (${it.ticker})", LifeModule.INVESTMENTS)) }
            state.jobApplications.filter { it.jobTitle.lowercase().contains(q) || it.company.lowercase().contains(q) }
                .forEach { add(Triple("Job", "${it.jobTitle} @ ${it.company}", LifeModule.JOB_APPLICATIONS)) }
            state.travelPlans.filter { it.destination.lowercase().contains(q) }
                .forEach { add(Triple("Travel", it.destination, LifeModule.TRAVEL)) }
            state.shoppingItems.filter { it.name.lowercase().contains(q) }
                .forEach { add(Triple("Shopping", it.name, LifeModule.SHOPPING)) }
            LifeModule.entries.filter { it.title.lowercase().contains(q) }
                .forEach { add(Triple("Module", it.title, it)) }
        }.take(20)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Global LifeOS Search") },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search tasks, stocks, jobs, goals, modules...") },
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    modifier = Modifier.fillMaxWidth().testTag("global_search_input")
                )
                Spacer(Modifier.height(12.dp))
                if (q.isEmpty()) {
                    Text(
                        "Type to search across all 21 LifeOS modules and your live Firestore records.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else if (results.isEmpty()) {
                    Text("No matches found for \"$query\".", style = MaterialTheme.typography.bodyMedium)
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 280.dp)) {
                        items(results) { (tag, label, module) ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onNavigate(module)
                                        onDismiss()
                                    }
                                    .padding(vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(label, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(tag, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                }
                                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

fun launchGoogleCalendarEvent(
    context: Context,
    title: String,
    description: String,
    startTimeMs: Long
) {
    val start = if (startTimeMs > 0L) startTimeMs else System.currentTimeMillis() + 3_600_000L
    val intent = Intent(Intent.ACTION_INSERT).apply {
        data = CalendarContract.Events.CONTENT_URI
        putExtra(CalendarContract.Events.TITLE, title)
        putExtra(CalendarContract.Events.DESCRIPTION, description)
        putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, start)
        putExtra(CalendarContract.EXTRA_EVENT_END_TIME, start + 3_600_000L)
    }
    try {
        context.startActivity(intent)
    } catch (_: Exception) {
        // Fallback if no calendar app installed on minimal emulator
    }
}

fun openExternalUrl(context: Context, url: String) {
    val safeUrl = if (url.startsWith("http://") || url.startsWith("https://")) url else "https://$url"
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)))
    } catch (_: Exception) { }
}

fun shareTextReport(context: Context, subject: String, body: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, subject)
        putExtra(Intent.EXTRA_TEXT, body)
    }
    try {
        context.startActivity(Intent.createChooser(intent, "Export LifeOS Report"))
    } catch (_: Exception) { }
}

fun generateLocalPdfReport(context: Context, title: String, lines: List<String>): File? {
    return try {
        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas = page.canvas
        val titlePaint = Paint().apply { textSize = 18f; isFakeBoldText = true }
        val bodyPaint = Paint().apply { textSize = 11f }
        canvas.drawText(title, 40f, 52f, titlePaint)
        var y = 84f
        lines.take(45).forEach { line ->
            canvas.drawText(line.take(88), 40f, y, bodyPaint)
            y += 16f
        }
        doc.finishPage(page)
        val outFile = File(context.cacheDir, "LifeOS_Report_${System.currentTimeMillis()}.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        outFile
    } catch (_: Exception) {
        null
    }
}
