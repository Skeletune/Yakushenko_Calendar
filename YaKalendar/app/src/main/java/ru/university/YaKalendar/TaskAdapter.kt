package ru.university.YaKalendar

import android.graphics.Paint
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView

class TaskAdapter(
    private val onItemClick: (Task) -> Unit,
    private val onDoneToggle: (Task) -> Unit
) : ListAdapter<Task, TaskAdapter.TaskViewHolder>(TaskDiffCallback()) {

    class TaskViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val cbDone: CheckBox = view.findViewById(R.id.cbDone)
        val tvTitle: TextView = view.findViewById(R.id.tvTitle)
        val tvDate: TextView = view.findViewById(R.id.tvDate)
        val tvStatus: TextView = view.findViewById(R.id.tvStatus)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): TaskViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_task, parent, false)
        return TaskViewHolder(view)
    }

    override fun onBindViewHolder(holder: TaskViewHolder, position: Int) {
        val task = getItem(position)

        holder.tvTitle.text = task.title
        holder.tvDate.text = task.date
        holder.tvStatus.text = if (task.isDone) "Выполнена" else "Не выполнена"

        val statusColor = if (task.isDone) {
            ContextCompat.getColor(holder.itemView.context, android.R.color.darker_gray)
        } else {
            ContextCompat.getColor(holder.itemView.context, android.R.color.holo_green_dark)
        }
        holder.tvStatus.setTextColor(statusColor)

        // Зачёркиваем заголовок у выполненной задачи
        holder.tvTitle.paintFlags = if (task.isDone) {
            holder.tvTitle.paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
        } else {
            holder.tvTitle.paintFlags and Paint.STRIKE_THRU_TEXT_FLAG.inv()
        }

        // Сначала снимаем старый слушатель при переиспользовании ViewHolder
        holder.cbDone.setOnCheckedChangeListener(null)
        holder.cbDone.isChecked = task.isDone
        holder.cbDone.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked != task.isDone) {
                onDoneToggle(task)
            }
        }

        holder.itemView.setOnClickListener {
            onItemClick(task)
        }
    }

    // 👇 ВОТ ЭТОТ МЕТОД НУЖЕН ДЛЯ СВАЙП-УДАЛЕНИЯ В MAINACTIVITY
    fun getTaskAt(position: Int): Task {
        return getItem(position)
    }

    private class TaskDiffCallback : DiffUtil.ItemCallback<Task>() {
        override fun areItemsTheSame(oldItem: Task, newItem: Task): Boolean {
            return oldItem.id == newItem.id
        }

        override fun areContentsTheSame(oldItem: Task, newItem: Task): Boolean {
            return oldItem == newItem
        }
    }
}