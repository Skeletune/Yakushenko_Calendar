package ru.university.YaKalendar

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.os.Bundle
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Locale

class AddEditTaskActivity : AppCompatActivity() {

    private val viewModel: TaskViewModel by viewModels {
        val db = AppDatabase.getInstance(applicationContext)
        val repository = TaskRepository(db.taskDao(), applicationContext)
        TaskViewModel.Factory(repository)
    }

    private lateinit var tilTitle: TextInputLayout
    private lateinit var etTitle: TextInputEditText
    private lateinit var etDescription: TextInputEditText
    private lateinit var etDate: TextInputEditText
    private lateinit var etTime: TextInputEditText

    private var taskId: Long = -1L
    private var existingTask: Task? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_add_edit_task)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or
                        WindowInsetsCompat.Type.displayCutout()
            )
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        taskId = intent.getLongExtra("task_id", -1L)

        val tvScreenTitle = findViewById<android.widget.TextView>(R.id.tvScreenTitle)
        tvScreenTitle.text = if (taskId != -1L) {
            getString(R.string.screen_title_edit)
        } else {
            getString(R.string.screen_title_add)
        }

        tilTitle = findViewById(R.id.tilTitle)
        etTitle = findViewById(R.id.etTitle)
        etDescription = findViewById(R.id.etDescription)
        etDate = findViewById(R.id.etDate)
        etTime = findViewById(R.id.etTime)

        etDate.setOnClickListener { showDatePicker() }
        etTime.setOnClickListener { showTimePicker() }

        if (savedInstanceState != null) {
            // Восстанавливаем введённые пользователем значения после поворота
            etTitle.setText(savedInstanceState.getString(KEY_TITLE, ""))
            etDescription.setText(savedInstanceState.getString(KEY_DESC, ""))
            etDate.setText(savedInstanceState.getString(KEY_DATE, ""))
            etTime.setText(savedInstanceState.getString(KEY_TIME, ""))

            // Если это редактирование — просто догружаем объект для updateTask,
            // но НЕ перезаписываем поля формы
            if (taskId != -1L) {
                lifecycleScope.launch {
                    existingTask = viewModel.getTaskById(taskId)
                }
            }
        } else {
            if (taskId != -1L) {
                lifecycleScope.launch {
                    existingTask = viewModel.getTaskById(taskId)
                    existingTask?.let { task ->
                        etTitle.setText(task.title)
                        etDescription.setText(task.description)
                        etDate.setText(task.date)
                        etTime.setText(task.time)
                    }
                }
            } else {
                val presetDate = intent.getStringExtra("preset_date")
                if (!presetDate.isNullOrEmpty()) {
                    etDate.setText(presetDate)
                }
            }
        }

        findViewById<MaterialButton>(R.id.btnSave).setOnClickListener {
            saveTask()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(KEY_TITLE, etTitle.text?.toString().orEmpty())
        outState.putString(KEY_DESC, etDescription.text?.toString().orEmpty())
        outState.putString(KEY_DATE, etDate.text?.toString().orEmpty())
        outState.putString(KEY_TIME, etTime.text?.toString().orEmpty())
    }

    private fun showDatePicker() {
        val calendar = Calendar.getInstance()
        val currentDate = etDate.text.toString()
        if (currentDate.isNotEmpty()) {
            try {
                val parts = currentDate.split("-")
                if (parts.size == 3) {
                    calendar.set(parts[0].toInt(), parts[1].toInt() - 1, parts[2].toInt())
                }
            } catch (_: Exception) { }
        }

        DatePickerDialog(
            this,
            { _, year, month, dayOfMonth ->
                val formattedDate = String.format(Locale.US, "%04d-%02d-%02d", year, month + 1, dayOfMonth)
                etDate.setText(formattedDate)
            },
            calendar.get(Calendar.YEAR),
            calendar.get(Calendar.MONTH),
            calendar.get(Calendar.DAY_OF_MONTH)
        ).show()
    }

    private fun showTimePicker() {
        val calendar = Calendar.getInstance()
        val currentTime = etTime.text.toString()
        if (currentTime.isNotEmpty()) {
            try {
                val parts = currentTime.split(":")
                if (parts.size == 2) {
                    calendar.set(Calendar.HOUR_OF_DAY, parts[0].toInt())
                    calendar.set(Calendar.MINUTE, parts[1].toInt())
                }
            } catch (_: Exception) { }
        }

        TimePickerDialog(
            this,
            { _, hourOfDay, minute ->
                val formattedTime = String.format(Locale.US, "%02d:%02d", hourOfDay, minute)
                etTime.setText(formattedTime)
            },
            calendar.get(Calendar.HOUR_OF_DAY),
            calendar.get(Calendar.MINUTE),
            true
        ).show()
    }

    private fun saveTask() {
        val title = etTitle.text.toString().trim()
        if (title.isEmpty()) {
            tilTitle.error = "Название не может быть пустым"
            return
        }
        tilTitle.error = null

        val description = etDescription.text.toString().trim()
        val date = etDate.text.toString().trim()
        val time = etTime.text.toString().trim()

        val finalDate = date.ifEmpty {
            val today = Calendar.getInstance()
            String.format(
                Locale.US,
                "%04d-%02d-%02d",
                today.get(Calendar.YEAR),
                today.get(Calendar.MONTH) + 1,
                today.get(Calendar.DAY_OF_MONTH)
            )
        }

        if (taskId != -1L && existingTask != null) {
            val updatedTask = existingTask!!.copy(
                title = title,
                description = description,
                date = finalDate,
                time = time
            )
            viewModel.updateTask(updatedTask)
            Toast.makeText(this, "Задача обновлена", Toast.LENGTH_SHORT).show()
        } else {
            val newTask = Task(
                title = title,
                description = description,
                date = finalDate,
                time = time,
                isDone = false
            )
            viewModel.addTask(newTask)
            Toast.makeText(this, "Задача добавлена", Toast.LENGTH_SHORT).show()
        }

        finish()
    }

    companion object {
        private const val KEY_TITLE = "state_title"
        private const val KEY_DESC = "state_description"
        private const val KEY_DATE = "state_date"
        private const val KEY_TIME = "state_time"
    }
}