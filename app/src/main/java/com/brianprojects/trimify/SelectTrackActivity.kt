package com.brianprojects.trimify

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.appbar.MaterialToolbar

class SelectTrackActivity : AppCompatActivity() {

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
            replyIntent.putExtra(EXTRA_REPLY, playbackRange)
            setResult(Activity.RESULT_OK, replyIntent)
            finish()
        }
        recyclerView.adapter = adapter
        recyclerView.layoutManager = LinearLayoutManager(this)

        val playbackRangeDao = AppDatabase.getDatabase(application).playbackRangeDao()
        val allPlaybackRanges = playbackRangeDao.getAll()

        allPlaybackRanges.observe(this, { playbackRanges ->
            // Update the cached copy of the words in the adapter.
            playbackRanges?.let { adapter.setPlaybackRanges(it) }
        })
    }

    companion object {
        const val EXTRA_REPLY = "com.brianprojects.trimify.REPLY"
    }
}