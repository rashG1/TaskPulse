
package com.taskpulse.app.ui.experiment

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.taskpulse.app.core.ExperimentConfig
import com.taskpulse.app.core.SchedulerType
import com.taskpulse.app.data.TaskRepository
import com.taskpulse.app.scheduler.AlarmScheduler
import kotlinx.coroutines.launch

class ExperimentViewModel(
    application: Application
) : AndroidViewModel(application) {

    private val repository = TaskRepository.create(application)
    private val alarmScheduler = AlarmScheduler(application)

    fun startExperiment(config: ExperimentConfig) {

        if (config.schedulerType == SchedulerType.ALARM_MANAGER &&
            !alarmScheduler.hasExactAlarmPermission()
        ) {
            alarmScheduler.requestExactAlarmPermission()
            return
        }

        viewModelScope.launch {
            val experiment = repository.startExperiment(config)
            val firstTargetIndex = 1
            val firstTargetTime = experiment.t0Elapsed + experiment.intervalMillis

            when (config.schedulerType) {
                com.taskpulse.app.core.SchedulerType.ALARM_MANAGER -> {
                    alarmScheduler.schedule(
                        experiment.experimentId,
                        firstTargetIndex,
                        firstTargetTime
                    )
                }

                else -> {
                    // Need to implemnt here
                }
            }
        }
    }

//    fun stopExperiment(experimentId: String) {
//        viewModelScope.launch {
//            alarmScheduler.cancel(experimentId)
//            repository.stopExperiment(experimentId)
//        }
//    }
}
