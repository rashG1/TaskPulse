
package com.taskpulse.app.ui.experiment

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExperimentScreen() {

    var taskName by remember { mutableStateOf("") }
    var selectedScheduler by remember {
        mutableStateOf("AlarmManager")
    }
    var expanded by remember { mutableStateOf(false) }

    val schedulers = listOf(
        "AlarmManager",
        "WorkManager",
        "Foreground Service"
    )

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

                    ExposedDropdownMenuBox(
                        expanded = expanded,
                        onExpandedChange = {
                            expanded = !expanded
                        }
                    ) {

                        OutlinedTextField(
                            value = selectedScheduler,
                            onValueChange = {},
                            readOnly = true,
                            label = {
                                Text("Scheduling Mechanism")
                            },
                            trailingIcon = {
                                ExposedDropdownMenuDefaults
                                    .TrailingIcon(expanded)
                            },
                            modifier = Modifier
                                .menuAnchor()
                                .fillMaxWidth()
                        )

                        ExposedDropdownMenu(
                            expanded = expanded,
                            onDismissRequest = {
                                expanded = false
                            }
                        ) {

                            schedulers.forEach { scheduler ->

                                DropdownMenuItem(
                                    text = {
                                        Text(scheduler)
                                    },
                                    onClick = {
                                        selectedScheduler = scheduler
                                        expanded = false
                                    }
                                )
                            }
                        }
                    }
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
                    // Backend connection will be added later.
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
