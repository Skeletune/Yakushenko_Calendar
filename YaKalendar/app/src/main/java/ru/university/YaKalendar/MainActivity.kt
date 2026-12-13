package ru.university.YaKalendar

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.floatingactionbutton.FloatingActionButton
import kotlinx.coroutines.launch
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.drawable.ColorDrawable
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private lateinit var recyclerView: RecyclerView
    private lateinit var adapter: TaskAdapter
    private var seedConfirmed = false

    private val viewModel: TaskViewModel by viewModels {
        val db = AppDatabase.getInstance(applicationContext)
        val repository = TaskRepository(db.taskDao())
        TaskViewModel.Factory(repository)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        recyclerView = findViewById(R.id.recyclerView)
        recyclerView.layoutManager = LinearLayoutManager(this)

        adapter = TaskAdapter { task ->
            // Открываем экран редактирования, передавая id задачи
            val intent = Intent(this@MainActivity, AddEditTaskActivity::class.java)
            intent.putExtra("task_id", task.id)
            startActivity(intent)
        }
        recyclerView.adapter = adapter

        // Подписка на StateFlow
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.tasks.collect { tasks ->
                    adapter.submitList(tasks)
                    if (!seedConfirmed && tasks.isNotEmpty()) {
                        Toast.makeText(
                            this@MainActivity,
                            "База загружена: ${tasks.size} задач(и)",
                            Toast.LENGTH_SHORT
                        ).show()
                        seedConfirmed = true
                    }
                }
            }
        }

        // FAB — создание новой задачи (без task_id)
        val fab = findViewById<FloatingActionButton>(R.id.fabAdd)
        fab.setOnClickListener {
            startActivity(Intent(this, AddEditTaskActivity::class.java))
        }

        // Удаление свайпом с подтверждением
        setupSwipeToDelete()
    }

    private fun setupSwipeToDelete() {
        // Иконка и цвет для фона при свайпе
        val deleteIcon = ContextCompat.getDrawable(this, android.R.drawable.ic_menu_delete)
        val background = ColorDrawable(Color.parseColor("#F44336")) // Красный цвет

        val swipeCallback = object : ItemTouchHelper.SimpleCallback(
            0, ItemTouchHelper.LEFT or ItemTouchHelper.RIGHT
        ) {
            override fun onMove(
                recyclerView: RecyclerView,
                viewHolder: RecyclerView.ViewHolder,
                target: RecyclerView.ViewHolder
            ): Boolean = false

            // 👇 ЭТОТ МЕТОД РИСУЕТ ФОН И ИКОНКУ ПРИ СВАЙПЕ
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

                // Рисуем красный фон
                background.setBounds(
                    itemView.left,
                    itemView.top,
                    itemView.right,
                    itemView.bottom
                )
                background.draw(c)

                // Вычисляем позицию для иконки корзины
                val iconMargin = (itemHeight - deleteIcon!!.intrinsicHeight) / 2
                val iconTop = itemView.top + iconMargin
                val iconBottom = iconTop + deleteIcon.intrinsicHeight

                if (dX > 0) { // Свайп вправо
                    val iconLeft = itemView.left + iconMargin
                    val iconRight = iconLeft + deleteIcon.intrinsicWidth
                    deleteIcon.setBounds(iconLeft, iconTop, iconRight, iconBottom)
                } else { // Свайп влево
                    val iconRight = itemView.right - iconMargin
                    val iconLeft = iconRight - deleteIcon.intrinsicWidth
                    deleteIcon.setBounds(iconLeft, iconTop, iconRight, iconBottom)
                }
                deleteIcon.draw(c)

                // Ограничиваем сдвиг карточки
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
                        Toast.makeText(
                            this@MainActivity,
                            "Задача удалена",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                    .setNegativeButton("Отмена") { dialog, _ ->
                        // Возвращаем элемент на место (отменяем свайп)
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
}