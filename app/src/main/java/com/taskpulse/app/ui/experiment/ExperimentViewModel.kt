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
import com.taskpulse.app.data.TaskRecord
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn


class ExperimentViewModel(
    application: Application
) : AndroidViewModel(application) {

    private val repository = TaskRepository.create(application)
    private val alarmScheduler = AlarmScheduler(application)
    private val foregroundServiceScheduler = ForegroundServiceScheduler(application)

    private val workManagerScheduler = WorkManagerScheduler(application)

    // The running experiment, or null. The screen shows Stop only when this isn't null.
    val runningExperiment: StateFlow<TaskRecord?> = repository.observeRunningExperiment()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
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

    fun stopExperiment() {
        viewModelScope.launch {
            val running = repository.getRunningExperiment() ?: return@launch  // nothing to stop
            val id = running.experimentId

            // 1. Cancel scheduled runs for every mechanism (safe if nothing is scheduled)
            alarmScheduler.cancel(id)
            workManagerScheduler.cancelWork()

            // 2. Write STOPPED once (stopExperiment ignores a second call)
            repository.stopExperiment(id)

            // 3. If the foreground service is running, stop it. It finds STOPPED already written.
            if (running.schedulerType == SchedulerType.FOREGROUND_SERVICE.name) {
                foregroundServiceScheduler.stop(id)
            }
        }
    }
}
