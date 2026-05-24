package com.kozi.app

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationCompat
import androidx.lifecycle.lifecycleScope
import com.kozi.app.crypto.CryptoUtils
import com.kozi.app.data.AppDatabase
import com.kozi.app.data.Conversation
import com.kozi.app.data.Message
import com.kozi.app.location.LocationHelper
import com.kozi.app.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

class MainActivity : ComponentActivity() {

    private val db by lazy { AppDatabase.getDatabase(this) }
    private val CHANNEL_ID = "kozi_proximity_alerts"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        createNotificationChannel()
        seedDatabaseIfEmpty()

        setContent {
            KoziTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    KoziApp(db, ::triggerNotification)
                }
            }
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val name = "Proximity Alerts"
            val descriptionText = "Notifications when a dormant contact is nearby"
            val importance = NotificationManager.IMPORTANCE_HIGH
            val channel = NotificationChannel(CHANNEL_ID, name, importance).apply {
                description = descriptionText
            }
            val notificationManager: NotificationManager =
                getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
        }
    }

    private fun triggerNotification(contactName: String) {
        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("☕ Coffee Opportunity!")
            .setContentText("$contactName might be nearby. Open Kozi to connect.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)

        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.notify(101, builder.build())
    }

    private fun seedDatabaseIfEmpty() {
        lifecycleScope.launch(Dispatchers.IO) {
            val dao = db.koziDao()
            val existing = dao.getAllConversations().first()
            if (existing.isEmpty()) {
                // Seed a dormant link (Alice)
                val aliceSecret = "secret_alice_key_123"
                val aliceId = CryptoUtils.generateSlotId(aliceSecret, "SEED")
                dao.insertConversation(
                    Conversation(
                        id = aliceId,
                        contactName = "Alice",
                        isDormant = true,
                        sharedSecret = aliceSecret,
                        myInboxQueue = "https://simplex.example.com/queue/alice_in",
                        theirInboxQueue = "https://simplex.example.com/queue/alice_out"
                    )
                )

                // Seed an active connection (Bob)
                val bobSecret = "secret_bob_key_456"
                val bobId = CryptoUtils.generateSlotId(bobSecret, "SEED")
                dao.insertConversation(
                    Conversation(
                        id = bobId,
                        contactName = "Bob",
                        isDormant = false,
                        sharedSecret = bobSecret,
                        myInboxQueue = "https://simplex.example.com/queue/bob_in",
                        theirInboxQueue = "https://simplex.example.com/queue/bob_out"
                    )
                )

                // Seed some chat history for Bob
                dao.insertMessage(Message(conversationId = bobId, sender = "them", content = CryptoUtils.encrypt("Hey! Great meeting you yesterday.", bobSecret)))
                dao.insertMessage(Message(conversationId = bobId, sender = "me", content = CryptoUtils.encrypt("Likewise! Let's stay in touch here.", bobSecret)))
            }
        }
    }
}

// App Screens enum
enum class Screen {
    MAIN,
    CHAT,
    CONNECT
}

@Composable
fun KoziApp(db: AppDatabase, triggerNotification: (String) -> Unit) {
    var currentScreen by remember { mutableStateOf(Screen.MAIN) }
    var activeConversationId by remember { mutableStateOf<String?>(null) }
    
    // Proximity Simulation States
    var lat by remember { mutableStateOf(47.3769) } // Zurich center
    var lon by remember { mutableStateOf(8.5417) }
    
    val plusCode = LocationHelper.getPlusCode(lat, lon)
    val plusCodePrefix = LocationHelper.getPrefix(plusCode, 8)

    val scope = rememberCoroutineScope()
    val dao = db.koziDao()
    val conversations by dao.getAllConversations().collectAsState(initial = emptyList())

    when (currentScreen) {
        Screen.MAIN -> {
            MainScreen(
                conversations = conversations,
                plusCode = plusCode,
                plusCodePrefix = plusCodePrefix,
                onNavigateToChat = { id ->
                    activeConversationId = id
                    currentScreen = Screen.CHAT
                },
                onNavigateToConnect = { currentScreen = Screen.CONNECT },
                onSimulateProximityMatch = {
                    scope.launch(Dispatchers.IO) {
                        // Find a dormant conversation to trigger
                        val dormant = conversations.find { it.isDormant }
                        if (dormant != null) {
                            dao.updateProximity(dormant.id, true)
                            withContext(Dispatchers.Main) {
                                triggerNotification(dormant.contactName)
                            }
                        }
                    }
                },
                onSimulateDistanceReset = {
                    scope.launch(Dispatchers.IO) {
                        conversations.forEach {
                            if (it.isNearby) {
                                dao.updateProximity(it.id, false)
                            }
                        }
                    }
                }
            )
        }
        Screen.CHAT -> {
            activeConversationId?.let { id ->
                val convo = conversations.find { it.id == id }
                if (convo != null) {
                    val messagesFlow = remember(id) { dao.getMessagesForConversation(id) }
                    val encryptedMessages by messagesFlow.collectAsState(initial = emptyList())
                    
                    // Decrypt messages locally in Compose
                    val decryptedMessages = remember(encryptedMessages, convo.sharedSecret) {
                        encryptedMessages.map { msg ->
                            msg.copy(content = CryptoUtils.decrypt(msg.content, convo.sharedSecret))
                        }
                    }

                    ChatScreen(
                        conversation = convo,
                        messages = decryptedMessages,
                        onBack = { currentScreen = Screen.MAIN },
                        onSendMessage = { text ->
                            scope.launch(Dispatchers.IO) {
                                val encrypted = CryptoUtils.encrypt(text, convo.sharedSecret)
                                dao.insertMessage(Message(conversationId = convo.id, sender = "me", content = encrypted))
                            }
                        },
                        onGoDormant = {
                            scope.launch(Dispatchers.IO) {
                                dao.updateConversation(convo.copy(isDormant = true, isNearby = false))
                                withContext(Dispatchers.Main) {
                                    currentScreen = Screen.MAIN
                                }
                            }
                        }
                    )
                }
            }
        }
        Screen.CONNECT -> {
            ConnectScreen(
                onBack = { currentScreen = Screen.MAIN },
                onAddMockContact = { name ->
                    scope.launch(Dispatchers.IO) {
                        val secret = UUID.randomUUID().toString()
                        val newId = CryptoUtils.generateSlotId(secret, "SCAN")
                        dao.insertConversation(
                            Conversation(
                                id = newId,
                                contactName = name,
                                isDormant = true,
                                sharedSecret = secret,
                                myInboxQueue = "https://simplex.example.com/queue/${name.lowercase()}_in",
                                theirInboxQueue = "https://simplex.example.com/queue/${name.lowercase()}_out"
                            )
                        )
                        withContext(Dispatchers.Main) {
                            currentScreen = Screen.MAIN
                        }
                    }
                }
            )
        }
    }
}

// MAIN SCREEN
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    conversations: List<Conversation>,
    plusCode: String,
    plusCodePrefix: String,
    onNavigateToChat: (String) -> Unit,
    onNavigateToConnect: (Screen: String) -> Unit,
    onSimulateProximityMatch: () -> Unit,
    onSimulateDistanceReset: () -> Unit
) {
    val activeChats = conversations.filter { !it.isDormant }
    val dormantChats = conversations.filter { it.isDormant }
    val nearbyAlert = conversations.find { it.isDormant && it.isNearby }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Kozi",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Bold,
                                color = NeonCyan
                            )
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "local links",
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.align(Alignment.Bottom)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = DarkBackground
                )
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { onNavigateToConnect("CONNECT") },
                containerColor = NeonCyan,
                contentColor = Color.Black
            ) {
                Icon(Icons.Default.Share, contentDescription = "Add Contact")
            }
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(DarkBackground)
                .padding(paddingValues)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Simulation Control Board
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = DarkSurface)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Simulated Spot (Zurich)", style = MaterialTheme.typography.titleMedium, color = NeonCyan)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("Plus Code: $plusCode", style = MaterialTheme.typography.bodyMedium)
                        Text("Prefix (8 Chars): $plusCodePrefix", style = MaterialTheme.typography.bodyMedium, color = NeonGreen)
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = onSimulateProximityMatch,
                                colors = ButtonDefaults.buttonColors(containerColor = NeonCoffee),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Trigger Match", color = Color.Black)
                            }
                            Button(
                                onClick = onSimulateDistanceReset,
                                colors = ButtonDefaults.buttonColors(containerColor = MutedSlate),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Reset Match")
                            }
                        }
                    }
                }
            }

            // 2. Proximity Match Notification Banner
            if (nearbyAlert != null) {
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onNavigateToChat(nearbyAlert.id) },
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = NeonCoffee.copy(alpha = 0.15f))
                    ) {
                        Row(
                            modifier = Modifier
                                .padding(16.dp)
                                .fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("☕ Proximity Match!", style = MaterialTheme.typography.titleMedium, color = NeonCoffee)
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    "${nearbyAlert.contactName} is within grid $plusCodePrefix. Tap to wake up connection and message them.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextWhite
                                )
                            }
                        }
                    }
                }
            }

            // 3. Active Chats Section
            item {
                Text("Active Chats", style = MaterialTheme.typography.titleMedium, color = NeonGreen)
            }

            if (activeChats.isEmpty()) {
                item {
                    Text("No active chats. Scan a QR code or wake up a link to begin.", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 8.dp))
                }
            } else {
                items(activeChats) { chat ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onNavigateToChat(chat.id) },
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = DarkSurface)
                    ) {
                        Row(
                            modifier = Modifier
                                .padding(16.dp)
                                .fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(NeonCyan.copy(alpha = 0.2f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Person, contentDescription = null, tint = NeonCyan)
                            }
                            Spacer(modifier = Modifier.width(16.dp))
                            Column {
                                Text(chat.contactName, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
                                Text("Tap to view conversation", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }

            // 4. Dormant Links Section
            item {
                Text("Dormant Links (Beacon Scan Active)", style = MaterialTheme.typography.titleMedium, color = MutedSlate)
            }

            if (dormantChats.isEmpty()) {
                item {
                    Text("No dormant links.", style = MaterialTheme.typography.bodyMedium)
                }
            } else {
                items(dormantChats) { chat ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = DarkSurface.copy(alpha = 0.5f))
                    ) {
                        Row(
                            modifier = Modifier
                                .padding(16.dp)
                                .fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(MutedSlate.copy(alpha = 0.2f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Person, contentDescription = null, tint = MutedSlate)
                            }
                            Spacer(modifier = Modifier.width(16.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(chat.contactName, style = MaterialTheme.typography.bodyLarge, color = TextGray)
                                Text("SimpleX dormant queue", style = MaterialTheme.typography.labelSmall)
                            }
                            // Simulated scanning dot
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(if (chat.isNearby) NeonCoffee else MutedSlate)
                            )
                        }
                    }
                }
            }
        }
    }
}

// CHAT SCREEN
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    conversation: Conversation,
    messages: List<Message>,
    onBack: () -> Unit,
    onSendMessage: (String) -> Unit,
    onGoDormant: () -> Unit
) {
    var textInput by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(conversation.contactName) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    Button(
                        onClick = onGoDormant,
                        colors = ButtonDefaults.buttonColors(containerColor = MutedSlate)
                    ) {
                        Text("Go Dormant")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = DarkSurface)
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(DarkBackground)
                .padding(paddingValues)
        ) {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 16.dp),
                reverseLayout = false,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = DarkSurface)
                        ) {
                            Text(
                                "Private E2E Chat Link Enabled\nNo server-side user identities.",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }

                items(messages) { msg ->
                    val isMe = msg.sender == "me"
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (isMe) Arrangement.End else Arrangement.Start
                    ) {
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = if (isMe) NeonCyan.copy(alpha = 0.15f) else DarkSurface
                            ),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(msg.content, color = TextWhite)
                            }
                        }
                    }
                }
            }

            // Input Row
            Surface(
                color = DarkSurface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .padding(12.dp)
                        .navigationBarsPadding(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextField(
                        value = textInput,
                        onValueChange = { textInput = it },
                        modifier = Modifier.weight(1f),
                        placeholder = { Text("Write message...") },
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = DarkBackground,
                            unfocusedContainerColor = DarkBackground,
                            focusedTextColor = TextWhite,
                            unfocusedTextColor = TextWhite
                        )
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    IconButton(
                        onClick = {
                            if (textInput.isNotBlank()) {
                                onSendMessage(textInput)
                                textInput = ""
                            }
                        },
                        colors = IconButtonDefaults.iconButtonColors(contentColor = NeonCyan)
                    ) {
                        Icon(Icons.Default.Send, contentDescription = "Send")
                    }
                }
            }
        }
    }
}

// CONNECT SCREEN
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConnectScreen(
    onBack: () -> Unit,
    onAddMockContact: (String) -> Unit
) {
    var mockNameInput by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Connect In Person") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = DarkSurface)
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(DarkBackground)
                .padding(paddingValues)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            Text(
                "Establish Private Link",
                style = MaterialTheme.typography.titleMedium,
                color = NeonCyan
            )

            // Simulated QR Code Card
            Card(
                modifier = Modifier.size(240.dp),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White)
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    // Simple simulated QR grid
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        repeat(15) {
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                repeat(15) {
                                    val isFilled = (it + it) % 3 == 0 || (it * it) % 5 == 0
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .background(if (isFilled) Color.Black else Color.White)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Text(
                "Scan this QR code with Kozi to connect instantly. Creates localized queues without any public identity.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextGray
            )

            HorizontalDivider(color = MutedSlate)

            // Simulator Scan Entry
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = DarkSurface)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Simulator: Scan QR", style = MaterialTheme.typography.titleMedium, color = NeonCyan)
                    Spacer(modifier = Modifier.height(8.dp))
                    TextField(
                        value = mockNameInput,
                        onValueChange = { mockNameInput = it },
                        placeholder = { Text("Contact Name (e.g. Charlie)") },
                        modifier = Modifier.fillMaxWidth(),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = DarkBackground,
                            unfocusedContainerColor = DarkBackground
                        )
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = {
                            if (mockNameInput.isNotBlank()) {
                                onAddMockContact(mockNameInput)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = NeonCyan),
                        modifier = Modifier.fillMaxWidth(),
                        enabled = mockNameInput.isNotBlank()
                    ) {
                        Text("Simulate Scan Successful", color = Color.Black)
                    }
                }
            }
        }
    }
}
