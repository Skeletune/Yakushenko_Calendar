package ru.university.YaKalendar

import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.widget.TextView
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.google.android.material.floatingactionbutton.FloatingActionButton
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var rvCalendar: RecyclerView
    private lateinit var calendarAdapter: CalendarAdapter
    private lateinit var recyclerView: RecyclerView
    private lateinit var adapter: TaskAdapter
    private lateinit var tvMonthTitle: TextView
    private lateinit var tvSelectedDate: TextView
    private lateinit var tvEmpty: TextView


    private val viewModel: TaskViewModel by viewModels {
        val db = AppDatabase.getInstance(applicationContext)
        val repository = TaskRepository(db.taskDao(), applicationContext)
        TaskViewModel.Factory(repository)
    }

    private var currentMonthValue: YearMonth = YearMonth.now()
    private var selectedDateValue: LocalDate = LocalDate.now()
    private var datesWithTasksValue: Set<String> = emptySet()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        ReminderScheduler.createNotificationChannel(this)
        requestNotificationPermissionIfNeeded()

        tvMonthTitle = findViewById(R.id.tvMonthTitle)
        tvSelectedDate = findViewById(R.id.tvSelectedDate)
        tvEmpty = findViewById(R.id.tvEmpty)
        rvCalendar = findViewById(R.id.rvCalendar)
        recyclerView = findViewById(R.id.recyclerView)

        // Календарь: 7 колонок
        rvCalendar.layoutManager = GridLayoutManager(this, 7)
        calendarAdapter = CalendarAdapter { date ->
            viewModel.selectDate(date)
        }
        rvCalendar.adapter = calendarAdapter

        // Список задач выбранного дня
        recyclerView.layoutManager = LinearLayoutManager(this)
        adapter = TaskAdapter(
            onItemClick = { task ->
                val intent = Intent(this@MainActivity, AddEditTaskActivity::class.java)
                intent.putExtra("task_id", task.id)
                startActivity(intent)
            },
            onDoneToggle = { task ->
                viewModel.updateTask(task.copy(isDone = !task.isDone))
            }
        )
        recyclerView.adapter = adapter

        // Стрелки переключения месяца
        findViewById<MaterialButton>(R.id.btnPrevMonth).setOnClickListener {
            viewModel.previousMonth()
        }
        findViewById<MaterialButton>(R.id.btnNextMonth).setOnClickListener {
            viewModel.nextMonth()
        }

        // FAB: создание задачи на выбранную дату
        val fab = findViewById<FloatingActionButton>(R.id.fabAdd)
        fab.setOnClickListener {
            val intent = Intent(this, AddEditTaskActivity::class.java)
            intent.putExtra("preset_date", selectedDateValue.toString())
            startActivity(intent)
        }
        fab.setOnLongClickListener {
            viewModel.addTestTask()
            Toast.makeText(this, "Тестовая задача добавлена", Toast.LENGTH_SHORT).show()
            true
        }

        setupSwipeToDelete()
        observeViewModel()
    }

    private fun observeViewModel() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.currentMonth.collect { ym ->
                        currentMonthValue = ym
                        updateMonthTitle()
                        rebuildCalendar()
                    }
                }
                launch {
                    viewModel.selectedDate.collect { date ->
                        selectedDateValue = date
                        updateSelectedDateTitle()
                        rebuildCalendar()
                    }
                }
                launch {
                    viewModel.datesWithTasks.collect { dates ->
                        datesWithTasksValue = dates.toSet()
                        rebuildCalendar()
                    }
                }
                launch {
                    viewModel.tasksForSelectedDate.collect { tasks ->
                        adapter.submitList(tasks)
                        tvEmpty.visibility = if (tasks.isEmpty()) android.view.View.VISIBLE else android.view.View.GONE
                    }
                }
            }
        }
    }

    private fun updateMonthTitle() {
        val formatter = DateTimeFormatter.ofPattern("LLLL yyyy", Locale.forLanguageTag("ru"))
        val title = currentMonthValue.format(formatter)
        tvMonthTitle.text = title.replaceFirstChar { it.uppercase() }
    }

    private fun updateSelectedDateTitle() {
        val formatter = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.forLanguageTag("ru"))
        tvSelectedDate.text = "Задачи на ${selectedDateValue.format(formatter)}"
    }

    private fun rebuildCalendar() {
        val yearMonth = currentMonthValue
        val firstDay = yearMonth.atDay(1)
        // Понедельник = 1, воскресенье = 7. Сдвиг для понедельника как первого дня: value - 1
        val offset = firstDay.dayOfWeek.value - 1
        val daysInMonth = yearMonth.lengthOfMonth()

        // Сколько всего ячеек нужно (кратно 7)
        val totalCells = ((offset + daysInMonth + 6) / 7) * 7

        val list = mutableListOf<CalendarDay>()
        val startDate = firstDay.minusDays(offset.toLong())

        for (i in 0 until totalCells) {
            val date = startDate.plusDays(i.toLong())
            list.add(
                CalendarDay(
                    date = date,
                    isCurrentMonth = date.month == yearMonth.month && date.year == yearMonth.year,
                    hasTasks = datesWithTasksValue.contains(date.toString()),
                    isSelected = date == selectedDateValue
                )
            )
        }
        calendarAdapter.submitList(list)
    }

    private fun setupSwipeToDelete() {
        val deleteIcon = ContextCompat.getDrawable(this, android.R.drawable.ic_menu_delete)
        val background = ColorDrawable(Color.parseColor("#F44336"))

        val swipeCallback = object : ItemTouchHelper.SimpleCallback(
            0, ItemTouchHelper.LEFT or ItemTouchHelper.RIGHT
        ) {
            override fun onMove(
                recyclerView: RecyclerView,
                viewHolder: RecyclerView.ViewHolder,
                target: RecyclerView.ViewHolder
            ): Boolean = false

            override fun onChildDraw(
                c: Canvas,
                recyclerView: RecyclerView,
                viewHolder: RecyclerView.ViewHolder,
                dX: Float,
                dY: Float,
                actionState: Int,
                isCurrentlyActive: Boolean
            ) {
                val itemView = viewHolder.itemView
                val itemHeight = itemView.bottom - itemView.top

                background.setBounds(itemView.left, itemView.top, itemView.right, itemView.bottom)
                background.draw(c)

                val iconMargin = (itemHeight - deleteIcon!!.intrinsicHeight) / 2
                val iconTop = itemView.top + iconMargin
                val iconBottom = iconTop + deleteIcon.intrinsicHeight

                if (dX > 0) {
                    val iconLeft = itemView.left + iconMargin
                    val iconRight = iconLeft + deleteIcon.intrinsicWidth
                    deleteIcon.setBounds(iconLeft, iconTop, iconRight, iconBottom)
                } else {
                    val iconRight = itemView.right - iconMargin
                    val iconLeft = iconRight - deleteIcon.intrinsicWidth
                    deleteIcon.setBounds(iconLeft, iconTop, iconRight, iconBottom)
                }
                deleteIcon.draw(c)

                super.onChildDraw(c, recyclerView, viewHolder, dX, dY, actionState, isCurrentlyActive)
            }

            override fun onSwiped(viewHolder: RecyclerView.ViewHolder, direction: Int) {
                val position = viewHolder.bindingAdapterPosition
                if (position == RecyclerView.NO_POSITION) return
                val task = adapter.getTaskAt(position)

                AlertDialog.Builder(this@MainActivity)
                    .setTitle("Удалить задачу?")
                    .setMessage("«${task.title}» будет удалена безвозвратно.")
                    .setPositiveButton("Удалить") { _, _ ->
                        viewModel.deleteTask(task)
                        Toast.makeText(this@MainActivity, "Задача удалена", Toast.LENGTH_SHORT).show()
                    }
                    .setNegativeButton("Отмена") { dialog, _ ->
                        adapter.notifyItemChanged(position)
                        dialog.dismiss()
                    }
                    .setOnCancelListener {
                        adapter.notifyItemChanged(position)
                    }
                    .show()
            }
        }

        ItemTouchHelper(swipeCallback).attachToRecyclerView(recyclerView)
    }
    private val notificationPermissionLauncher =
        registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { isGranted ->
            if (!isGranted) {
                Toast.makeText(
                    this,
                    "Без разрешения уведомления о задачах не будут показываться",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    private fun requestNotificationPermissionIfNeeded() {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            if (androidx.core.content.ContextCompat.checkSelfPermission(
                    this,
                    android.Manifest.permission.POST_NOTIFICATIONS
                ) != android.content.pm.PackageManager.PERMISSION_GRANTED
            ) {
                notificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
}