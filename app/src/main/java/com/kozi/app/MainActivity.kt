package com.kozi.app

import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.kozi.app.data.AppDatabase

class MainActivity : ComponentActivity() {
    private val db by lazy { AppDatabase.getDatabase(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        createProximityChannel()
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    BuddyListScreen(db)
                }
            }
        }
    }

    private fun createProximityChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val channel = NotificationChannel(
            PROXIMITY_CHANNEL_ID,
            "Proximity",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply { description = "Alerts when a paired buddy is roughly nearby" }
        (getSystemService(NOTIFICATION_SERVICE) as NotificationManager)
            .createNotificationChannel(channel)
    }

    companion object {
        const val PROXIMITY_CHANNEL_ID = "kozi_proximity"
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BuddyListScreen(db: AppDatabase) {
    val buddies by db.koziDao().getAllBuddies().collectAsState(initial = emptyList())

    Scaffold(
        topBar = { TopAppBar(title = { Text("Kozi") }) },
        floatingActionButton = {
            FloatingActionButton(onClick = { /* TODO: QR pairing once simplex-go lands */ }) {
                Text("+")
            }
        },
    ) { padding ->
        if (buddies.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center,
            ) {
                Text("No buddies yet. Pair one to get started.")
            }
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize().padding(padding)) {
                items(buddies, key = { it.id }) { buddy ->
                    ListItem(
                        headlineContent = { Text(buddy.name) },
                        supportingContent = {
                            Text(buddy.lastSeenGrid?.let { "Last seen in $it" } ?: "No proximity yet")
                        },
                    )
                    HorizontalDivider()
                }
            }
        }
    }
}
