package ru.university.YaKalendar

import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import java.time.LocalDate

data class CalendarDay(
    val date: LocalDate,
    val isCurrentMonth: Boolean,
    val hasTasks: Boolean,
    val isSelected: Boolean
)

class CalendarAdapter(
    private val onDayClick: (LocalDate) -> Unit
) : ListAdapter<CalendarDay, CalendarAdapter.DayViewHolder>(DayDiffCallback()) {

    class DayViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val tvDay: TextView = view.findViewById(R.id.tvDay)
        val viewDot: View = view.findViewById(R.id.viewDot)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): DayViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_calendar_day, parent, false)
        return DayViewHolder(view)
    }

    override fun onBindViewHolder(holder: DayViewHolder, position: Int) {
        val item = getItem(position)

        holder.tvDay.text = item.date.dayOfMonth.toString()

        // Цвет текста: выбранный день — белый на синем круге, текущий месяц — чёрный, соседний — серый
        when {
            item.isSelected -> {
                holder.tvDay.setBackgroundColor(Color.parseColor("#3F51B5")) // индиго
                holder.tvDay.setTextColor(Color.WHITE)
            }
            item.isCurrentMonth -> {
                holder.tvDay.background = null
                holder.tvDay.setTextColor(Color.BLACK)
            }
            else -> {
                holder.tvDay.background = null
                holder.tvDay.setTextColor(Color.parseColor("#BDBDBD")) // светло-серый
            }
        }

        // Точка под числом, если есть задачи
        holder.viewDot.visibility = if (item.hasTasks) View.VISIBLE else View.INVISIBLE

        holder.itemView.setOnClickListener {
            onDayClick(item.date)
        }
    }

    private class DayDiffCallback : DiffUtil.ItemCallback<CalendarDay>() {
        override fun areItemsTheSame(oldItem: CalendarDay, newItem: CalendarDay): Boolean {
            return oldItem.date == newItem.date
        }

        override fun areContentsTheSame(oldItem: CalendarDay, newItem: CalendarDay): Boolean {
            return oldItem == newItem
        }
    }
}