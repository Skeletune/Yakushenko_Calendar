package ru.university.YaKalendar

import kotlinx.coroutines.flow.Flow

class TaskRepository(private val taskDao: TaskDao) {

    // Возвращаем Flow, чтобы UI мог подписаться на обновления
    fun getAllTasks(): Flow<List<Task>> = taskDao.getAllTasks()

    suspend fun getTaskById(id: Long): Task? = taskDao.getTaskById(id)

    fun getTasksByDate(date: String): Flow<List<Task>> = taskDao.getTasksByDateFlow(date)

    fun getDatesInMonth(yearMonth: String): Flow<List<String>> = taskDao.getDatesInMonth(yearMonth)

    suspend fun addTask(task: Task) {
        taskDao.insert(task)
    }

    suspend fun updateTask(task: Task) {
        taskDao.update(task)
    }

    suspend fun deleteTask(task: Task) {
        taskDao.delete(task)
    }
}