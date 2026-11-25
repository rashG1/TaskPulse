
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
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.taskpulse.app.core.SchedulerType
import androidx.lifecycle.viewmodel.compose.viewModel
import com.taskpulse.app.core.ExperimentConfig
import kotlin.Long

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExperimentScreen( viewModel: ExperimentViewModel = viewModel()) {

    var taskName by remember { mutableStateOf("") }
    var selectedScheduler by remember {
        mutableStateOf(SchedulerType.ALARM_MANAGER)
    }

    var intervalMinutes by remember { mutableStateOf("15") }
    var durationMinutes by remember {mutableStateOf("30")  }
    var expanded by remember { mutableStateOf(false) }



    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text("TaskPulse - Experiment")
                }
            )
        }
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
                text = "Background Task Experiment",
                fontSize = 24.sp
            )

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
                        value = taskName,
                        onValueChange = {
                            taskName = it
                        },
                        label = {
                            Text("Task Name")
                        },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )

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
//add here
                    GenericDropdown(
                        items = SchedulerType.entries,
                        selectedItem = selectedScheduler,
                        onItemSelected = { selectedScheduler = it },
                        itemLabel = { it.name },
                        label = "Scheduling Mechanism",
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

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

                    Text("Device Conditions")

                    Text("Screen State: Screen Off")

                    Text("Battery State: Unplugged")

                    Text(
                        text = "These are initial UI placeholders."
                    )
                }
            }

            Button(
                onClick = {
                 val config = ExperimentConfig(
                     taskName = taskName,
                     schedulerType = selectedScheduler,
                     intervalMinutes=intervalMinutes.toLong(),
                     durationMinutes=durationMinutes.toLong()
                 )
                    viewModel.startExperiment(config);
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = taskName.isNotBlank()
            ) {

                Text("Schedule Experiment")
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
