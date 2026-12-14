package ru.university.YaKalendar

import android.content.Context
import kotlinx.coroutines.flow.Flow

class TaskRepository(
    private val taskDao: TaskDao,
    private val context: Context
) {

    fun getAllTasks(): Flow<List<Task>> = taskDao.getAllTasks()

    suspend fun getTaskById(id: Long): Task? = taskDao.getTaskById(id)

    fun getTasksByDate(date: String): Flow<List<Task>> = taskDao.getTasksByDateFlow(date)

    fun getDatesInMonth(yearMonth: String): Flow<List<String>> = taskDao.getDatesInMonth(yearMonth)

    suspend fun addTask(task: Task) {
        val newId = taskDao.insert(task)
        val savedTask = task.copy(id = newId)
        ReminderScheduler.schedule(context, savedTask)
    }

    suspend fun updateTask(task: Task) {
        taskDao.update(task)
        // При изменении времени/даты или отметке «выполнено» сначала отменяем старое напоминание
        ReminderScheduler.cancel(context, task.id)
        if (!task.isDone) {
            ReminderScheduler.schedule(context, task)
        }
    }

    suspend fun deleteTask(task: Task) {
        taskDao.delete(task)
        // При удалении задачи отменяем напоминание
        ReminderScheduler.cancel(context, task.id)
    }
}