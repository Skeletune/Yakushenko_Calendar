package ru.university.YaKalendar

import android.graphics.drawable.GradientDrawable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.color.MaterialColors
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

        val colorPrimary = MaterialColors.getColor(
            holder.tvDay, com.google.android.material.R.attr.colorPrimary
        )
        val colorOnPrimary = MaterialColors.getColor(
            holder.tvDay, com.google.android.material.R.attr.colorOnPrimary
        )
        val colorOnSurface = MaterialColors.getColor(
            holder.tvDay, com.google.android.material.R.attr.colorOnSurface
        )
        val colorOnSurfaceVariant = MaterialColors.getColor(
            holder.tvDay, com.google.android.material.R.attr.colorOnSurfaceVariant
        )

        when {
            item.isSelected -> {
                val circle = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(colorPrimary)
                }
                holder.tvDay.background = circle
                holder.tvDay.setTextColor(colorOnPrimary)
            }
            item.isCurrentMonth -> {
                holder.tvDay.background = null
                holder.tvDay.setTextColor(colorOnSurface)
            }
            else -> {
                holder.tvDay.background = null
                holder.tvDay.setTextColor(colorOnSurfaceVariant)
            }
        }

        holder.viewDot.visibility = if (item.hasTasks) View.VISIBLE else View.INVISIBLE
        holder.itemView.setOnClickListener { onDayClick(item.date) }
    }

    private class DayDiffCallback : DiffUtil.ItemCallback<CalendarDay>() {
        override fun areItemsTheSame(oldItem: CalendarDay, newItem: CalendarDay): Boolean =
            oldItem.date == newItem.date

        override fun areContentsTheSame(oldItem: CalendarDay, newItem: CalendarDay): Boolean =
            oldItem == newItem
    }
}