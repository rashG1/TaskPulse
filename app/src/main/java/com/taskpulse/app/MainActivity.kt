package com.taskpulse.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.taskpulse.app.ui.common.AppHeader
import com.taskpulse.app.ui.experiment.ExperimentScreen
import com.taskpulse.app.ui.experiment.ExperimentViewModel
import com.taskpulse.app.ui.live.LiveScreen

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            MaterialTheme {
                TaskPulseApp()
            }
        }
    }
}

/** One header, two tabs (Experiment, Live). Both tabs share the same ViewModel. */
@Composable
private fun TaskPulseApp() {
    val viewModel: ExperimentViewModel = viewModel()
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(modifier = Modifier.fillMaxSize()) {
            AppHeader()
            TabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Experiment") }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Live") }
                )
            }
            Box(modifier = Modifier.weight(1f)) {
                when (selectedTab) {
                    0 -> ExperimentScreen(viewModel = viewModel)
                    else -> LiveScreen(viewModel = viewModel)
                }
            }
        }
    }
}
