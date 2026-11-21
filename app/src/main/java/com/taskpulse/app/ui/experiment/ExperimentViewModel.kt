package com.taskpulse.app.ui.experiment

import androidx.lifecycle.ViewModel
import android.util.Log
import com.taskpulse.app.core.ExperimentConfig

class ExperimentViewModel :ViewModel(){
    fun scheduleTask(config: ExperimentConfig){
        Log.d("TaskPulse","Task Type: ${config.taskName}")
        Log.d("TaskPulse","TaskPulse ScheduleType: ${config.schedulerType}")
    }
}

