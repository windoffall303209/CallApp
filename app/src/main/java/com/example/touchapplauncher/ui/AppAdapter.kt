package com.example.touchapplauncher.ui

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.touchapplauncher.R
import com.example.touchapplauncher.data.AppEntity
import com.example.touchapplauncher.databinding.ItemAppBinding
import java.text.Normalizer

class AppAdapter(
    private val onClick: (AppEntity) -> Unit,
    private val onMicClick: (AppEntity) -> Unit
) : ListAdapter<AppEntity, AppAdapter.AppViewHolder>(DiffCallback) {

    object DiffCallback : DiffUtil.ItemCallback<AppEntity>() {
        override fun areItemsTheSame(oldItem: AppEntity, newItem: AppEntity): Boolean {
            return oldItem.packageName == newItem.packageName
        }

        override fun areContentsTheSame(oldItem: AppEntity, newItem: AppEntity): Boolean {
            return oldItem == newItem
        }
    }

    inner class AppViewHolder(
        private val binding: ItemAppBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(item: AppEntity) {
            binding.appNameText.text = item.appName
            binding.letterIcon.setImageResource(getLetterIconRes(item.appName))

            binding.root.setOnClickListener {
                onClick(item)
            }
            binding.micButton.setOnClickListener {
                onMicClick(item)
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): AppViewHolder {
        val binding = ItemAppBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return AppViewHolder(binding)
    }

    override fun onBindViewHolder(holder: AppViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    private fun getLetterIconRes(appName: String): Int {
        val normalized = Normalizer
            .normalize(appName.trim(), Normalizer.Form.NFD)
            .replace("\\p{Mn}+".toRegex(), "")

        return when (normalized.firstOrNull { it.isLetter() }?.uppercaseChar()) {
            'A' -> R.drawable.icon_a
            'B' -> R.drawable.icon_b
            'C' -> R.drawable.icon_c
            'D' -> R.drawable.icon_d
            'E' -> R.drawable.icon_e
            'F' -> R.drawable.icon_f
            'G' -> R.drawable.icon_g
            'H' -> R.drawable.icon_h
            'I' -> R.drawable.icon_i
            'J' -> R.drawable.icon_j
            'K' -> R.drawable.icon_k
            'L' -> R.drawable.icon_l
            'M' -> R.drawable.icon_m
            'N' -> R.drawable.icon_n
            'O' -> R.drawable.icon_o
            'P' -> R.drawable.icon_p
            'Q' -> R.drawable.icon_q
            'R' -> R.drawable.icon_r
            'S' -> R.drawable.icon_s
            'T' -> R.drawable.icon_t
            'U' -> R.drawable.icon_u
            'V' -> R.drawable.icon_v
            'W' -> R.drawable.icon_w
            'X' -> R.drawable.icon_x
            'Y' -> R.drawable.icon_y
            'Z' -> R.drawable.icon_z
            else -> R.drawable.icon_a
        }
    }
}
