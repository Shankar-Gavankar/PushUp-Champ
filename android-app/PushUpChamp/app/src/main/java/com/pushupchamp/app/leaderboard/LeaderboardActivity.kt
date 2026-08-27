package com.pushupchamp.app.leaderboard

import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.firebase.auth.FirebaseAuth
import com.pushupchamp.app.data.UserStatsRepository
import com.pushupchamp.app.databinding.ActivityLeaderboardBinding
import kotlinx.coroutines.launch

/**
 * "New screen" showing the global top-50 daily leaderboard, backed by a
 * Firestore collection-group query and rendered with a plain
 * RecyclerView + ListAdapter for efficient scrolling, per the request.
 */
class LeaderboardActivity : AppCompatActivity() {

    private lateinit var binding: ActivityLeaderboardBinding
    private val repository = UserStatsRepository()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityLeaderboardBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val currentUid = FirebaseAuth.getInstance().currentUser?.uid
        val adapter = LeaderboardAdapter(currentUid)

        binding.leaderboardList.layoutManager = LinearLayoutManager(this)
        binding.leaderboardList.adapter = adapter

        binding.swipeRefresh.setOnRefreshListener { loadLeaderboard(adapter) }
        binding.toolbar.setNavigationOnClickListener { finish() }

        loadLeaderboard(adapter)
    }

    private fun loadLeaderboard(adapter: LeaderboardAdapter) {
        binding.swipeRefresh.isRefreshing = true
        lifecycleScope.launch {
            try {
                val entries = repository.getTodayLeaderboard(limit = 50)
                adapter.submitList(entries)
                binding.emptyState.visibility =
                    if (entries.isEmpty()) android.view.View.VISIBLE else android.view.View.GONE
            } catch (e: Exception) {
                Toast.makeText(
                    this@LeaderboardActivity,
                    "Couldn't load leaderboard: ${e.message}",
                    Toast.LENGTH_LONG
                ).show()
            } finally {
                binding.swipeRefresh.isRefreshing = false
            }
        }
    }
}
