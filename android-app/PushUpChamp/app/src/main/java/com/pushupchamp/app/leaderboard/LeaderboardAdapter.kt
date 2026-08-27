package com.pushupchamp.app.leaderboard

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.bumptech.glide.load.resource.bitmap.CircleCrop
import com.pushupchamp.app.R
import com.pushupchamp.app.data.LeaderboardEntry
import com.pushupchamp.app.databinding.ItemLeaderboardEntryBinding

/**
 * Efficient scrolling leaderboard list. Uses [ListAdapter] + [DiffUtil] so
 * that refreshes (pull-to-refresh, live updates) only re-bind rows that
 * actually changed rank/count instead of redrawing the whole list.
 */
class LeaderboardAdapter(
    private val currentUid: String?
) : ListAdapter<LeaderboardEntry, LeaderboardAdapter.ViewHolder>(DiffCallback) {

    inner class ViewHolder(val binding: ItemLeaderboardEntryBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        val binding = ItemLeaderboardEntryBinding.inflate(inflater, parent, false)
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val entry = getItem(position)
        val ctx = holder.itemView.context

        holder.binding.rankText.text = when (entry.rank) {
            1 -> "🥇"
            2 -> "🥈"
            3 -> "🥉"
            else -> "#${entry.rank}"
        }
        holder.binding.nameText.text = entry.displayName
        holder.binding.countText.text = ctx.getString(R.string.leaderboard_reps_format, entry.count)

        if (entry.photoUrl.isNotBlank()) {
            Glide.with(ctx)
                .load(entry.photoUrl)
                .transform(CircleCrop())
                .placeholder(R.drawable.ic_launcher_foreground)
                .into(holder.binding.avatarImage)
        } else {
            holder.binding.avatarImage.setImageResource(R.drawable.ic_launcher_foreground)
        }

        // Highlight the signed-in user's own row.
        val isMe = entry.uid == currentUid
        holder.binding.root.setBackgroundResource(
            if (isMe) R.drawable.bg_leaderboard_row_highlighted else R.drawable.bg_leaderboard_row
        )
    }

    private object DiffCallback : DiffUtil.ItemCallback<LeaderboardEntry>() {
        override fun areItemsTheSame(oldItem: LeaderboardEntry, newItem: LeaderboardEntry) =
            oldItem.uid == newItem.uid

        override fun areContentsTheSame(oldItem: LeaderboardEntry, newItem: LeaderboardEntry) =
            oldItem == newItem
    }
}
