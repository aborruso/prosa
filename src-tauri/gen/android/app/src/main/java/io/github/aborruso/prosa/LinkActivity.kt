package io.github.aborruso.prosa

import android.app.Activity
import android.content.Intent
import android.os.Bundle

/**
 * Receives links from other apps in a task of its own and hands them to MainActivity.
 * Callers may send FLAG_ACTIVITY_CLEAR_TASK: here it clears only this empty task, so
 * MainActivity is never destroyed and recreated in the same process, which crashes Tauri.
 */
class LinkActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        startActivity(Intent(intent).setClass(this, MainActivity::class.java).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        finish()
    }
}
