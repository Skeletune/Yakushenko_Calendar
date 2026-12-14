package ru.university.YaKalendar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale
import kotlinx.coroutines.flow.combine

@OptIn(ExperimentalCoroutinesApi::class)
class TaskViewModel(private val repository: TaskRepository) : ViewModel() {

    private val _currentMonth = MutableStateFlow(YearMonth.now())
    val currentMonth: StateFlow<YearMonth> = _currentMonth

    private val _selectedDate = MutableStateFlow(LocalDate.now())
    val selectedDate: StateFlow<LocalDate> = _selectedDate

    private val _searchQuery = MutableStateFlow("")

    private val _sortOrder = MutableStateFlow(TaskSortOrder.BY_DATE)
    val sortOrder: StateFlow<TaskSortOrder> = _sortOrder

    val taskListState: StateFlow<TaskListUiState> = combine(
        repository.getAllTasks(),
        _selectedDate,
        _searchQuery,
        _sortOrder
    ) { allTasks, selectedDate, query, sortOrder ->
        val trimmed = query.trim()
        val filtered = if (trimmed.isEmpty()) {
            allTasks.filter { it.date == selectedDate.toString() }
        } else {
            allTasks.filter { it.title.contains(trimmed, ignoreCase = true) }
        }
        val sorted = when (sortOrder) {
            TaskSortOrder.BY_DATE -> filtered.sortedWith(
                compareBy<Task> { it.date }.thenBy { it.time }.thenBy { it.title }
            )
            TaskSortOrder.BY_ALPHABET -> filtered.sortedBy { it.title.lowercase() }
            TaskSortOrder.INCOMPLETE_FIRST -> filtered.sortedWith(
                compareBy<Task> { it.isDone }.thenBy { it.date }.thenBy { it.time }
            )
        }
        TaskListUiState(
            tasks = sorted,
            selectedDate = selectedDate,
            searchQuery = trimmed,
            sortOrder = sortOrder
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TaskListUiState()
    )

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setSortOrder(order: TaskSortOrder) {
        _sortOrder.value = order
    }

    val datesWithTasks: StateFlow<List<String>> = _currentMonth
        .flatMapLatest { ym ->
            val yearMonthStr = String.format(Locale.US, "%04d-%02d", ym.year, ym.monthValue)
            repository.getDatesInMonth(yearMonthStr)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    suspend fun getTaskById(id: Long): Task? {
        return repository.getTaskById(id)
    }

    fun selectDate(date: LocalDate) {
        _selectedDate.value = date
        val ym = YearMonth.from(date)
        if (ym != _currentMonth.value) {
            _currentMonth.value = ym
        }
    }

    fun previousMonth() {
        val prev = _currentMonth.value.minusMonths(1)
        _currentMonth.value = prev
        _selectedDate.value = prev.atDay(1)
    }

    fun nextMonth() {
        val next = _currentMonth.value.plusMonths(1)
        _currentMonth.value = next
        _selectedDate.value = next.atDay(1)
    }

    fun addTask(task: Task) {
        viewModelScope.launch { repository.addTask(task) }
    }

    fun updateTask(task: Task) {
        viewModelScope.launch { repository.updateTask(task) }
    }

    fun deleteTask(task: Task) {
        viewModelScope.launch { repository.deleteTask(task) }
    }

    fun addTestTask() {
        viewModelScope.launch {
            val task = Task(
                title = "Тестовая задача #${System.currentTimeMillis() % 1000}",
                description = "Создана по долгому нажатию на FAB",
                date = _selectedDate.value.toString(),
                time = "12:00"
            )
            repository.addTask(task)
        }
    }

    class Factory(private val repository: TaskRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(TaskViewModel::class.java)) {
                return TaskViewModel(repository) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class")
        }
    }
}

enum class TaskSortOrder(val title: String) {
    BY_DATE("По дате и времени"),
    BY_ALPHABET("По алфавиту"),
    INCOMPLETE_FIRST("Сначала невыполненные")
}

data class TaskListUiState(
    val tasks: List<Task> = emptyList(),
    val selectedDate: LocalDate = LocalDate.now(),
    val searchQuery: String = "",
    val sortOrder: TaskSortOrder = TaskSortOrder.BY_DATE
)