package ru.university.YaKalendar

import android.content.Intent
import android.graphics.Canvas
import androidx.core.graphics.drawable.toDrawable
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
import android.view.View
import androidx.appcompat.widget.SearchView
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.enableEdgeToEdge
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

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

        enableEdgeToEdge()

        val rootContainer = findViewById<View>(R.id.rootContainer)
        ViewCompat.setOnApplyWindowInsetsListener(rootContainer) { v, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or
                        WindowInsetsCompat.Type.displayCutout()
            )
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
        ViewCompat.requestApplyInsets(rootContainer)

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

        // Настройки (выбор темы)
        findViewById<MaterialButton>(R.id.btnSettings).setOnClickListener {
            showThemeDialog()
        }

        // Поиск
        val searchView = findViewById<SearchView>(R.id.searchView)
        searchView.queryHint = "Поиск по названию"
        searchView.setOnQueryTextListener(object : SearchView.OnQueryTextListener {
            override fun onQueryTextSubmit(query: String?): Boolean {
                viewModel.setSearchQuery(query.orEmpty())
                searchView.clearFocus()
                return true
            }

            override fun onQueryTextChange(newText: String?): Boolean {
                viewModel.setSearchQuery(newText.orEmpty())
                return true
            }
        })

        // Сортировка
        val btnSort = findViewById<MaterialButton>(R.id.btnSort)
        btnSort.setOnClickListener {
            showSortDialog()
        }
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
                    viewModel.taskListState.collect { state ->
                        adapter.submitList(state.tasks)
                        updateSelectedDateTitle(state)
                        updateSortButton(state.sortOrder)

                        if (state.tasks.isEmpty()) {
                            tvEmpty.visibility = View.VISIBLE
                            tvEmpty.text = if (state.searchQuery.isNotBlank()) {
                                getString(R.string.empty_search, state.searchQuery)
                            } else {
                                getString(R.string.empty_day)
                            }
                        } else {
                            tvEmpty.visibility = View.GONE
                        }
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

    private fun updateSelectedDateTitle(state: TaskListUiState) {
        val formatter = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.forLanguageTag("ru"))
        tvSelectedDate.text = if (state.searchQuery.isNotBlank()) {
            getString(R.string.search_results_title)
        } else {
            getString(R.string.tasks_for_date, state.selectedDate.format(formatter))
        }
    }

    private fun updateSortButton(order: TaskSortOrder) {
        findViewById<MaterialButton>(R.id.btnSort).text =
            getString(R.string.sort_button_prefix, order.title)
    }

    private fun showThemeDialog() {
        val modes = arrayOf(
            "Как в системе" to ThemeManager.MODE_SYSTEM,
            "Светлая тема" to ThemeManager.MODE_LIGHT,
            "Тёмная тема" to ThemeManager.MODE_DARK
        )
        val currentMode = ThemeManager.getThemeMode(this)
        val checkedIndex = modes.indexOfFirst { it.second == currentMode }.coerceAtLeast(0)

        AlertDialog.Builder(this)
            .setTitle("Оформление")
            .setSingleChoiceItems(
                modes.map { it.first }.toTypedArray(),
                checkedIndex
            ) { dialog, which ->
                ThemeManager.setThemeMode(this, modes[which].second)
                dialog.dismiss()
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun showSortDialog() {
        val orders = TaskSortOrder.entries.toTypedArray()
        val labels = orders.map { it.title }.toTypedArray()
        val currentIndex = orders.indexOf(viewModel.sortOrder.value)

        AlertDialog.Builder(this)
            .setTitle("Сортировка задач")
            .setSingleChoiceItems(labels, currentIndex) { dialog, which ->
                viewModel.setSortOrder(orders[which])
                dialog.dismiss()
            }
            .setNegativeButton("Отмена", null)
            .show()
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
        val background = ContextCompat.getColor(this, R.color.yandex_red).toDrawable()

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
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
}