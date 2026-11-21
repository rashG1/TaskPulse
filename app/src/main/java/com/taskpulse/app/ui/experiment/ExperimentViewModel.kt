package com.taskpulse.app.ui.experiment

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.taskpulse.app.core.ExperimentConfig
import com.taskpulse.app.data.TaskRepository
import kotlinx.coroutines.launch

class ExperimentViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = TaskRepository.create(application)

    val tasks = repository.getAllExperiments()

    fun scheduleTask(config: ExperimentConfig) {
        viewModelScope.launch {
            val id = repository.createExperiment(config)
            Log.d("TaskPulse", "Saved task $id (${config.schedulerType})")
        }
    }


}