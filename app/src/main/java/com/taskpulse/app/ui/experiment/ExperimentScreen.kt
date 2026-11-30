
package com.taskpulse.app.ui.experiment

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import com.taskpulse.app.ui.components.GenericDropdown
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.taskpulse.app.core.SchedulerType
import androidx.lifecycle.viewmodel.compose.viewModel
import com.taskpulse.app.core.ExperimentConfig
import com.taskpulse.app.core.DeviceCondition
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.OutlinedButton
import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import com.taskpulse.app.utils.needsNotificationPermission
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import com.taskpulse.app.utils.conditionLabel
import com.taskpulse.app.utils.schedulerLabel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExperimentScreen( viewModel: ExperimentViewModel = viewModel()) {

    var selectedScheduler by remember {
        mutableStateOf(SchedulerType.ALARM_MANAGER)
    }

    var intervalMinutes by remember { mutableStateOf("15") }
    var durationMinutes by remember {mutableStateOf("30")  }
    var condition by remember { mutableStateOf(DeviceCondition.S1_ACTIVE) }
    var repetition by remember { mutableStateOf(1) }
    val interval = intervalMinutes.toLongOrNull() ?: 0
    val duration = durationMinutes.toLongOrNull() ?: 0

    val snackbarHostState = remember { SnackbarHostState() }
    val message by viewModel.message.collectAsState()
    val context = LocalContext.current
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ ->
        // Start either way: the service runs without the permission, only its notification is hidden
        viewModel.takePendingExperiment()?.let { viewModel.startExperiment(it) }
    }
    LaunchedEffect(message) {
        message?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessage()
        }
    }



    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        contentWindowInsets = WindowInsets.navigationBars
    ) { paddingValues ->

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),

            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Configure your background task experiment."
            )

            Card(
                modifier = Modifier.fillMaxWidth(),
                elevation = CardDefaults.cardElevation(
                    defaultElevation = 2.dp
                )
            ) {

                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {

                    Text("Task Configuration")

                    OutlinedTextField(
                        value = intervalMinutes,
                        onValueChange = {
                            intervalMinutes = it
                        },
                        label = {
                            Text("Schedule Time(Minutes)")
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number
                        ),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = durationMinutes,
                        onValueChange = {
                            durationMinutes = it
                        },
                        label = {
                            Text("Experiment Time(Minutes)")
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number
                        ),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    GenericDropdown(
                        items = SchedulerType.entries,
                        selectedItem = selectedScheduler,
                        onItemSelected = { selectedScheduler = it },
                        itemLabel = { schedulerLabel(it.name)},
                        label = "Scheduling Mechanism",
                        modifier = Modifier.fillMaxWidth()
                    )
                    GenericDropdown(
                        items = DeviceCondition.entries,
                        selectedItem = condition,
                        onItemSelected = { condition = it },
                        itemLabel = { conditionLabel(it.name) },
                        label = "Device State",
                        modifier = Modifier.fillMaxWidth()
                    )
                    GenericDropdown(
                        items = listOf(1, 2, 3),
                        selectedItem = repetition,
                        onItemSelected = { repetition = it },
                        itemLabel = { it.toString() },
                        label = "Repetition",
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // ---- Running experiment + Stop (issue #4) ----
            val running by viewModel.runningExperiment.collectAsState()
            var showStopDialog by remember { mutableStateOf(false) }

            running?.let { exp ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Experiment running", fontSize = 18.sp)
                        Text("${schedulerLabel(exp.schedulerType)} · ${conditionLabel(exp.condition)} · rep ${exp.repetition}")
                        Text("Started ${exp.actualAt}")
                        Button(
                            onClick = { showStopDialog = true },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error
                            )
                        ) {
                            Text("Stop Experiment")
                        }
                    }
                }
            }

            if (showStopDialog) {
                AlertDialog(
                    onDismissRequest = { showStopDialog = false },
                    title = { Text("Stop experiment?") },
                    text = { Text("This cancels all scheduled runs and ends the trial. It can't be resumed.") },
                    confirmButton = {
                        TextButton(onClick = {
                            viewModel.stopExperiment()
                            showStopDialog = false
                        }) { Text("Stop") }
                    },
                    dismissButton = {
                        TextButton(onClick = { showStopDialog = false }) { Text("Cancel") }
                    }
                )
            }

//            Card(
//                modifier = Modifier.fillMaxWidth(),
//                elevation = CardDefaults.cardElevation(
//                    defaultElevation = 2.dp
//                )
//            ) {
//
////                Column(
////                    modifier = Modifier.padding(16.dp),
////                    verticalArrangement = Arrangement.spacedBy(12.dp)
////                ) {
////
////                    Text("Device Conditions")
////
////                    Text("Screen State: Screen Off")
////
////                    Text("Battery State: Unplugged")
////
////                    Text(
////                        text = "These are initial UI placeholders."
////                    )
////                }
//            }

            Button(
                onClick = {
                 val config = ExperimentConfig(
                     schedulerType = selectedScheduler,
                     condition = condition,
                     repetition = repetition,
                     intervalMinutes = interval,
                     durationMinutes = duration
                 )
                    if (config.schedulerType == SchedulerType.FOREGROUND_SERVICE && needsNotificationPermission(context)) {
                        viewModel.savePendingExperiment(config)
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        viewModel.startExperiment(config)
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = interval >= 1 && duration >= interval && running == null
            ) {

                Text("Schedule Experiment")
            }

            OutlinedButton(
                onClick = { viewModel.exportCsv() },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Export CSV")
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
