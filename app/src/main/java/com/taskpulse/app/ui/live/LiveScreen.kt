package com.taskpulse.app.ui.live

import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.taskpulse.app.data.TaskRecord
import com.taskpulse.app.ui.experiment.ExperimentViewModel
import com.taskpulse.app.utils.readableTime
import kotlinx.coroutines.delay
import androidx.compose.foundation.layout.navigationBarsPadding
import android.provider.Settings
import androidx.compose.ui.platform.LocalContext
import com.taskpulse.app.utils.conditionLabel
import com.taskpulse.app.utils.schedulerLabel

/**
 * Live tab (issues #7 and #8): a status panel for the latest experiment, running or finished,
 * and its runs as they are recorded, newest first. Read-only: it never writes to the database.
 */
@Composable
fun LiveScreen(viewModel: ExperimentViewModel) {
    val records by viewModel.latestExperimentRecords.collectAsState()

    // Ticks once a second so the countdown stays current while the tab is open
    var nowElapsed by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowElapsed = SystemClock.elapsedRealtime()
            delay(1_000)
        }
    }

    val started = records.firstOrNull { it.eventType == "STARTED" }
    if (started == null) {
        EmptyState()
        return
    }
    val runs = records.filter { it.eventType == "EXECUTED" }
    val stoppedRow = records.firstOrNull { it.eventType == "STOPPED" }

    LazyColumn(
        modifier = Modifier.fillMaxSize().navigationBarsPadding(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item { StatusPanel(started, runs, stoppedRow, nowElapsed) }
        item {
            Text(
                text = "Runs, newest first",
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
        if (runs.isEmpty()) {
            item {
                Text(
                    text = if (stoppedRow != null) "No runs were recorded in this trial."
                    else "No runs yet. The first target is one interval after the start.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        items(runs.reversed(), key = { it.id }) { run -> RunRow(run) }
    }
}

@Composable
private fun StatusPanel(
    started: TaskRecord,
    runs: List<TaskRecord>,
    stoppedRow: TaskRecord?,
    nowElapsed: Long
) {
    val stopped = stoppedRow != null
    val t0 = started.t0Elapsed
    val interval = started.intervalMillis
    val totalTargets = (started.durationMillis / interval).toInt()
    val targetsPassed = ((nowElapsed - t0) / interval).toInt().coerceIn(0, totalTargets)
    val nextIndex = targetsPassed + 1
    val windowEnd = t0 + started.durationMillis + interval
    val lastRun = runs.lastOrNull()
    val context = LocalContext.current
    val currentBoot = remember {
        Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, -1)
    }
    val startBoot = started.deviceState.bootCount
    val interrupted = !stopped && startBoot != null && currentBoot != -1 && startBoot != currentBoot

    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (stopped) MaterialTheme.colorScheme.surfaceVariant
            else MaterialTheme.colorScheme.primaryContainer
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .background(
                            color = when {
                                stopped -> Color.Gray
                                interrupted -> Color(0xFFE65100)
                                else -> Color(0xFF2E7D32)
                            },
                            shape = CircleShape
                        )
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = when {
                        stopped -> "LAST FINISHED"
                        interrupted -> "INTERRUPTED: phone restarted. Press Stop"
                        else -> "RUNNING"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = "${schedulerLabel(started.schedulerType)} · ${conditionLabel(started.condition)} · rep ${started.repetition}",
                style = MaterialTheme.typography.titleMedium
            )
            Text("Started ${started.actualAt ?: "-"}")
            val elapsedMs = if (stoppedRow != null) stoppedRow.createdAt - started.createdAt
            else nowElapsed - t0
            Text("t0 = $t0 ms since boot · elapsed ${formatDuration(elapsedMs.coerceAtLeast(0))}")
            if (stoppedRow != null) {
                Text("Stopped ${stoppedRow.actualAt ?: "-"}")
                Text("Runs: ${runs.size} for $totalTargets targets")
            } else {
                Text("Runs: ${runs.size} · targets passed: $targetsPassed / $totalTargets")
            }

            when {
                stopped -> {}
                interrupted -> Text("The trial can't continue after a restart; its timing is no longer valid.")
                nextIndex <= totalTargets -> {
                    val remaining = (t0 + nextIndex * interval - nowElapsed).coerceAtLeast(0)
                    val nextWall = System.currentTimeMillis() + remaining
                    Text("Next target #$nextIndex at ${clock(nextWall)} (in ${formatDuration(remaining)})")
                }
                nowElapsed < windowEnd -> {
                    val remaining = windowEnd - nowElapsed
                    Text("All targets passed; observation window ends in ${formatDuration(remaining)}")
                }
                else -> Text("Window closed; waiting for the closing run")
            }

            if (lastRun != null) {
                val d = lastRun.deviceState
                Text(
                    text = "Last run ${lastRun.actualAt?.takeLast(8) ?: "-"} · " +
                            "${delayOf(lastRun)?.let { formatDelay(it) } ?: "-"} · " +
                            "idle ${if (d.idleMode) 1 else 0} · screen ${d.screenState}",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}

@Composable
private fun RunRow(run: TaskRecord) {
    val delayMs = delayOf(run)
    val delayColor = when {
        delayMs == null -> MaterialTheme.colorScheme.onSurfaceVariant
        delayMs < 1_000 -> Color(0xFF2E7D32)          // on time
        delayMs < run.intervalMillis -> Color(0xFFE65100) // late, inside its slot
        else -> MaterialTheme.colorScheme.error
    }
    val d = run.deviceState

    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "#${run.targetIndex ?: "-"}",
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.width(40.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = run.actualAt?.takeLast(8) ?: "-",
                    fontFamily = FontFamily.Monospace
                )
                Text(
                    text = "idle ${if (d.idleMode) 1 else 0} · ${d.screenState} · " +
                            "${d.batteryPercentage ?: "-"}% · ${d.standbyBucket ?: "-"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = delayMs?.let { formatDelay(it) } ?: "-",
                color = delayColor,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun EmptyState() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "No experiment yet.\nSchedule one on the Experiment tab.",
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** Delay from the run's own target: actual − (t0 + targetIndex × interval). Raw elapsed times only. */
private fun delayOf(run: TaskRecord): Long? {
    val actual = run.actualExecutionTime ?: return null
    val index = run.targetIndex ?: return null
    return actual - (run.t0Elapsed + index * run.intervalMillis)
}

/** HH:mm:ss of a wall-clock time, using the same formatter as the CSV columns. */
private fun clock(wallMs: Long): String = readableTime(wallMs).takeLast(8)

private fun formatDelay(ms: Long): String {
    val sign = if (ms < 0) "-" else "+"
    val value = kotlin.math.abs(ms)
    return when {
        value < 1_000 -> "$sign$value ms"
        value < 60_000 -> "$sign%.1f s".format(value / 1000.0)
        else -> "$sign${value / 60_000} min ${(value % 60_000) / 1000} s"
    }
}
private fun formatDuration(ms: Long): String {
    val s = ms / 1000
    return when {
        s >= 3600 -> "${s / 3600} h ${(s % 3600) / 60} min"
        s >= 60 -> "${s / 60} min ${s % 60} s"
        else -> "$s s"
    }
}