package ru.university.YaKalendar

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskDao {
    @Insert
    suspend fun insert(task: Task): Long

    @Update
    suspend fun update(task: Task)

    @Delete
    suspend fun delete(task: Task)

    @Query("SELECT * FROM tasks")
    fun getAllTasks(): Flow<List<Task>>

    @Query("SELECT * FROM tasks WHERE date = :date")
    suspend fun getTasksByDate(date: String): List<Task>

    // 👇 Новое 1: задачи по дате как Flow (для списка под календарём)
    @Query("SELECT * FROM tasks WHERE date = :date ORDER BY time ASC")
    fun getTasksByDateFlow(date: String): Flow<List<Task>>

    // 👇 Новое 2: все даты месяца, где есть задачи (для точек в календаре)
    // date хранится в формате "yyyy-MM-dd", поэтому LIKE '2025-01%' найдёт весь месяц
    @Query("SELECT DISTINCT date FROM tasks WHERE date LIKE :yearMonth || '%'")
    fun getDatesInMonth(yearMonth: String): Flow<List<String>>

    @Query("SELECT * FROM tasks WHERE id = :id")
    suspend fun getTaskById(id: Long): Task?

    @Query("SELECT * FROM tasks WHERE isDone = 0")
    suspend fun getPendingTasks(): List<Task>
}