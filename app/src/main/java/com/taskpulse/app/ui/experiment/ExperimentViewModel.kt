package com.taskpulse.app.ui.experiment

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.taskpulse.app.core.ExperimentConfig
import com.taskpulse.app.core.SchedulerType
import com.taskpulse.app.core.DeviceCondition
import com.taskpulse.app.data.TaskRepository
import com.taskpulse.app.scheduler.AlarmScheduler
import com.taskpulse.app.scheduler.WorkManagerScheduler
import com.taskpulse.app.scheduler.ForegroundServiceScheduler
import kotlinx.coroutines.launch
import com.taskpulse.app.data.TaskRecord
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import com.taskpulse.app.utils.CsvExporter
import com.taskpulse.app.utils.conditionLabel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.taskpulse.app.utils.needsNotificationPermission
import com.taskpulse.app.utils.schedulerLabel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf

class ExperimentViewModel(
    application: Application,
    private val savedStateHandle: SavedStateHandle
) : AndroidViewModel(application) {

    private val repository = TaskRepository.create(application)
    private val alarmScheduler = AlarmScheduler(application)
    private val foregroundServiceScheduler = ForegroundServiceScheduler(application)

    private val workManagerScheduler = WorkManagerScheduler(application)

    // The running experiment, or null. The screen shows Stop only when this isn't null.
    val runningExperiment: StateFlow<TaskRecord?> = repository.observeRunningExperiment()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    // All rows of the latest experiment (running or finished), for the Live tab
    @OptIn(ExperimentalCoroutinesApi::class)
    val latestExperimentRecords: StateFlow<List<TaskRecord>> = repository.observeLatestExperimentId()
        .flatMapLatest { id -> if (id == null) flowOf(emptyList()) else repository.observeRecordsFor(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // One-off message for the screen (confirmation or error), shown as a snackbar
    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()
    fun clearMessage() { _message.value = null }

    fun savePendingExperiment(config: ExperimentConfig) {
        savedStateHandle[KEY_PENDING_SCHEDULER] = config.schedulerType.name
        savedStateHandle[KEY_PENDING_CONDITION] = config.condition.name
        savedStateHandle[KEY_PENDING_REPETITION] = config.repetition
        savedStateHandle[KEY_PENDING_INTERVAL] = config.intervalMinutes
        savedStateHandle[KEY_PENDING_DURATION] = config.durationMinutes
    }

    fun takePendingExperiment(): ExperimentConfig? {
        val schedulerName = savedStateHandle.get<String>(KEY_PENDING_SCHEDULER)
        val conditionName = savedStateHandle.get<String>(KEY_PENDING_CONDITION)
        val repetition = savedStateHandle.get<Int>(KEY_PENDING_REPETITION)
        val intervalMinutes = savedStateHandle.get<Long>(KEY_PENDING_INTERVAL)
        val durationMinutes = savedStateHandle.get<Long>(KEY_PENDING_DURATION)

        clearPendingExperiment()

        val scheduler = SchedulerType.entries.firstOrNull { it.name == schedulerName } ?: return null
        val condition = DeviceCondition.entries.firstOrNull { it.name == conditionName } ?: return null
        return if (repetition != null && intervalMinutes != null && durationMinutes != null) {
            ExperimentConfig(scheduler, condition, repetition, intervalMinutes, durationMinutes)
        } else {
            null
        }
    }

    private fun clearPendingExperiment() {
        savedStateHandle.remove<String>(KEY_PENDING_SCHEDULER)
        savedStateHandle.remove<String>(KEY_PENDING_CONDITION)
        savedStateHandle.remove<Int>(KEY_PENDING_REPETITION)
        savedStateHandle.remove<Long>(KEY_PENDING_INTERVAL)
        savedStateHandle.remove<Long>(KEY_PENDING_DURATION)
    }

    fun startExperiment(config: ExperimentConfig) {
        if (config.schedulerType == SchedulerType.ALARM_MANAGER &&
            !alarmScheduler.hasExactAlarmPermission()
        ) {
            _message.value = "Allow \"Alarms & reminders\" for TaskPulse, then press Schedule again."
            alarmScheduler.requestExactAlarmPermission()
            return
        }
        viewModelScope.launch {
            // Block a second experiment (checked here too, not only by the disabled button)
            if (repository.getRunningExperiment() != null) {
                _message.value = "An experiment is already running. Stop it first."
                return@launch
            }
            var startedId: String? = null
            try {
                val experiment = repository.startExperiment(config)
                startedId = experiment.experimentId
                val firstTargetIndex = 1
                val firstTargetTime = experiment.t0Elapsed + experiment.intervalMillis
                when (config.schedulerType) {
                    SchedulerType.ALARM_MANAGER -> {
                        alarmScheduler.schedule(experiment.experimentId, firstTargetIndex, firstTargetTime)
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
                val hiddenNote = if (config.schedulerType == SchedulerType.FOREGROUND_SERVICE &&
                    needsNotificationPermission(getApplication<Application>())
                ) " (notification hidden: permission off)" else ""
                _message.value = "✓ Experiment scheduled: ${schedulerLabel(config.schedulerType.name)}, " +
                        "${conditionLabel(config.condition.name)}, rep ${config.repetition}$hiddenNote"
            } catch (e: Exception) {
                startedId?.let { repository.stopExperiment(it) }   // don't leave an orphan behind
                _message.value = "Couldn't schedule the experiment: ${e.message}"
            }
        }
    }

    fun stopExperiment() {
        viewModelScope.launch {
            val running = repository.getRunningExperiment() ?: run {
                _message.value = "No experiment is running."
                return@launch
            }  // nothing to stop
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

            _message.value = "Experiment stopped."   // last line inside launch
        }
    }

    fun exportCsv() {
        viewModelScope.launch {
            try {
                val records = repository.getAllRecords()
                val location = withContext(Dispatchers.IO) {
                    CsvExporter.export(getApplication<Application>(), records)
                }
                _message.value = "Exported ${records.size} rows to $location"
            } catch (e: Exception) {
                _message.value = "Export failed: ${e.message}"
            }
        }
    }

    private companion object {
        const val KEY_PENDING_SCHEDULER = "pending_experiment_scheduler"
        const val KEY_PENDING_CONDITION = "pending_experiment_condition"
        const val KEY_PENDING_REPETITION = "pending_experiment_repetition"
        const val KEY_PENDING_INTERVAL = "pending_experiment_interval"
        const val KEY_PENDING_DURATION = "pending_experiment_duration"
    }
}
