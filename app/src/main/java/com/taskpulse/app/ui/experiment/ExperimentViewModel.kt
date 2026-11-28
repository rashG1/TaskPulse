package com.taskpulse.app.ui.experiment

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.taskpulse.app.core.ExperimentConfig
import com.taskpulse.app.core.SchedulerType
import com.taskpulse.app.data.TaskRepository
import com.taskpulse.app.scheduler.AlarmScheduler
import com.taskpulse.app.scheduler.WorkManagerScheduler
import com.taskpulse.app.scheduler.ForegroundServiceScheduler
import kotlinx.coroutines.launch

class ExperimentViewModel(
    application: Application
) : AndroidViewModel(application) {

    private val repository = TaskRepository.create(application)
    private val alarmScheduler = AlarmScheduler(application)
    private val foregroundServiceScheduler = ForegroundServiceScheduler(application)

    private val workManagerScheduler = WorkManagerScheduler(application)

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
                SchedulerType.ALARM_MANAGER -> {
                    alarmScheduler.schedule(
                        experiment.experimentId,
                        firstTargetIndex,
                        firstTargetTime
                    )
                }
                SchedulerType.FOREGROUND_SERVICE -> {
                    foregroundServiceScheduler.start(
                        experimentId = experiment.experimentId,
                        t0Elapsed = experiment.t0Elapsed,
                        intervalMillis = experiment.intervalMillis,
                        durationMillis = config.durationMinutes * 60_000L
                    )
                }
                SchedulerType.WORK_MANAGER -> {
                        workManagerScheduler.start(
                            experimentId = experiment.experimentId,
                            t0Elapsed = experiment.t0Elapsed,
                            intervalMillis = experiment.intervalMillis,
                            durationMillis = config.durationMinutes * 60_000L
                        )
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
