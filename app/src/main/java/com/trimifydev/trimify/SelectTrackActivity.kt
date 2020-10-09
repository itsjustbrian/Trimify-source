package com.trimifydev.trimify

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.appbar.MaterialToolbar
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class SelectTrackActivity : AppCompatActivity() {

    private val viewModel: PlaybackRangesViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_select_track)

        val topAppBar = findViewById<View>(R.id.topAppBar) as MaterialToolbar
        topAppBar.setNavigationOnClickListener {
            super.onBackPressed()
        }

        val recyclerView = findViewById<RecyclerView>(R.id.recyclerview)
        val adapter = PlaybackRangeListAdapter(this) { playbackRange ->
            val replyIntent = Intent()
            replyIntent.putExtra(EXTRA_REPLY, playbackRange.trackUID)
            setResult(Activity.RESULT_OK, replyIntent)
            finish()
        }
        recyclerView.adapter = adapter
        recyclerView.layoutManager = LinearLayoutManager(this)

        viewModel.allPlaybackRanges.observe(this) {
            adapter.setPlaybackRanges(it)
        }
    }

    companion object {
        const val EXTRA_REPLY = "com.brianprojects.trimify.REPLY"
    }
}