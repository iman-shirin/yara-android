package com.yara.assistant

import android.os.Bundle
import android.os.Build
import android.webkit.WebView
import android.webkit.WebResourceRequest
import android.webkit.WebViewClient
import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.setContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.webkit.WebViewAssetLoader
import androidx.core.content.ContextCompat
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

class MainActivity : ComponentActivity() {
    private val prefs by lazy { YaraPreferences(this) }
    private val store by lazy { ChatStore(this) }

    override fun onResume() {
        super.onResume()
        if (Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) {
            lifecycleScope.launch {
                runCatching {
                    val scheduler = YaraReminderScheduler(this@MainActivity)
                    YaraReminderStore(this@MainActivity).list().forEach(scheduler::schedule)
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        lifecycleScope.launch {
            val conversationLoad = runCatching { store.loadConversations() }
            val savedConversations = conversationLoad.getOrDefault(emptyList())
            val savedActiveId = runCatching { store.loadActiveConversationId() }.getOrNull()
            val initialConversation = savedConversations.firstOrNull { it.id == savedActiveId }
                ?: savedConversations.maxByOrNull { it.updatedAt }
                ?: store.newConversation()
            var initialStorageError = conversationLoad.exceptionOrNull()?.let {
                "خواندن تاریخچه ممکن نشد؛ فایل قبلی حفظ شده و ذخیره‌سازی متوقف است."
            }
            if (conversationLoad.isSuccess) {
                runCatching {
                    store.saveActiveConversationId(initialConversation.id)
                    store.saveConversation(initialConversation)
                }.onFailure {
                    initialStorageError = "ذخیره تاریخچه ممکن نشد؛ اطلاعات قبلی حفظ شده است."
                }
            }
            setContent {
                MaterialTheme(
                    colorScheme = darkColorScheme(
                        primary = Color(0xFFB7A0FF),
                        secondary = Color(0xFF70D9D0),
                        background = Color(0xFF0C1020),
                        surface = Color(0xFF171D32)
                    )
                ) {
                    var conversations by remember { mutableStateOf(savedConversations) }
                    var activeConversationId by remember { mutableStateOf(initialConversation.id) }
                    var lines by remember { mutableStateOf(initialConversation.messages) }
                    var storageError by remember { mutableStateOf(initialStorageError) }

                    fun persistConversation(conversation: ChatConversation): Boolean {
                        val saved = runCatching {
                            store.saveConversation(conversation)
                            store.loadConversations()
                        }
                        return saved.fold(
                            onSuccess = { updated ->
                                conversations = updated
                                true
                            },
                            onFailure = {
                                storageError = "ذخیره تاریخچه ممکن نشد؛ فایل قبلی حفظ شده و پیام ذخیره‌نشده است."
                                false
                            }
                        )
                    }

                    if (storageError != null) {
                        AlertDialog(
                            onDismissRequest = { storageError = null },
                            title = { Text("مشکل در ذخیره تاریخچه") },
                            text = { Text(storageError ?: "") },
                            confirmButton = {
                                TextButton(onClick = { storageError = null }) { Text("متوجه شدم") }
                            }
                        )
                    }
                    var input by remember { mutableStateOf("") }
                    var busy by remember { mutableStateOf(false) }
                    val context = LocalContext.current
                    val voice = remember { YaraVoice(context) }
                    var listening by remember { mutableStateOf(false) }
                    var speaking by remember { mutableStateOf(false) }
                    var mouthLevel by remember { mutableStateOf(0f) }
                    var voiceError by remember { mutableStateOf<String?>(null) }
                    var voiceStatus by remember { mutableStateOf("") }
                    var voiceOutput by remember { mutableStateOf(true) }
                    var pendingReminder by remember { mutableStateOf<Pair<String, Long>?>(null) }
                    val notificationPermission = rememberLauncherForActivityResult(
                        ActivityResultContracts.RequestPermission()
                    ) { granted ->
                        val pending = pendingReminder
                        pendingReminder = null
                        if (pending != null) {
                            val reminderReply = if (granted || Build.VERSION.SDK_INT < 33) {
                                runCatching {
                                    val reminderStore = YaraReminderStore(context)
                                    val id = reminderStore.save(pending.first, pending.second)
                                    reminderStore.get(id)?.let { YaraReminderScheduler(context).schedule(it) }
                                    "یادآوری ثبت شد: ${pending.first}"
                                }.getOrElse { "ثبت یادآوری ناموفق بود: ${it.message}" }
                            } else {
                                "مجوز اعلان داده نشد؛ یادآوری ثبت نشد. از تنظیمات اندروید مجوز اعلان یارا را فعال کن."
                            }
                            lines = lines + ChatLine("assistant", reminderReply)
                            lifecycleScope.launch {
                                persistConversation(
                                    ChatConversation(activeConversationId, "گفتگوی جدید", System.currentTimeMillis(), lines)
                                )
                            }
                        }
                    }
                    val microphonePermission = rememberLauncherForActivityResult(
                        ActivityResultContracts.RequestPermission()
                    ) { granted ->
                        if (granted) voice.startListening()
                        else voiceError = "برای ورود صوتی، اجازه میکروفون لازم است."
                    }
                    LaunchedEffect(Unit) {
                        if (Build.VERSION.SDK_INT < 33 ||
                            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) {
                            val scheduler = YaraReminderScheduler(context)
                            YaraReminderStore(context).list().forEach(scheduler::schedule)
                        }
                    }
                    DisposableEffect(voice) {
                        voice.onResult = { recognized -> runOnUiThread { input = recognized; voiceError = null } }
                        voice.onError = { message -> runOnUiThread { voiceError = message } }
                        voice.onStatus = { message -> runOnUiThread { voiceStatus = message } }
                        voice.onListeningChanged = { value -> runOnUiThread { listening = value } }
                        voice.onSpeakingChanged = { value -> runOnUiThread { speaking = value } }
                        voice.onMouthLevel = { level -> runOnUiThread { mouthLevel = level } }
                        onDispose { voice.release() }
                    }
                    var showSettings by remember { mutableStateOf(false) }
                    var showConversation by remember { mutableStateOf(initialConversation.messages.isNotEmpty()) }
                    var showHistory by remember { mutableStateOf(false) }
                    val listState = rememberLazyListState()

                    // Keep the newest chat item visible after sending, receiving, or restoring messages.
                    LaunchedEffect(activeConversationId, lines.size, showConversation) {
                        val visibleCount = minOf(lines.size, 30)
                        if (showConversation && visibleCount > 0) {
                            listState.animateScrollToItem(visibleCount - 1)
                        }
                    }

                    Scaffold(
                        containerColor = Color(0xFF0C1020),
                        topBar = {
                            Row(
                                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Surface(
                                        modifier = Modifier.size(42.dp),
                                        shape = RoundedCornerShape(14.dp),
                                        color = Color(0xFF282448),
                                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFB7A0FF).copy(alpha = 0.35f))
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text("Y", color = Color(0xFFB7A0FF), fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleLarge)
                                        }
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Column {
                                        Text("یارا", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Color.White)
                                        Text("دستیار هوش مصنوعی", style = MaterialTheme.typography.labelSmall, color = Color(0xFF9BA8C7))
                                    }
                                }
                                Row(
                                    Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        onClick = { if (!busy) showHistory = true },
                                        shape = RoundedCornerShape(13.dp),
                                        color = Color(0xFF1A2440),
                                        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.07f))
                                    ) {
                                        Text("☷ گفتگوها", Modifier.padding(horizontal = 12.dp, vertical = 10.dp), color = Color(0xFFDAE2F5), style = MaterialTheme.typography.labelLarge)
                                    }
                                    Surface(
                                        onClick = { showSettings = true },
                                        shape = RoundedCornerShape(13.dp),
                                        color = Color(0xFF1A2440),
                                        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.07f))
                                    ) {
                                        Text("⚙  تنظیمات", Modifier.padding(horizontal = 11.dp, vertical = 10.dp), color = Color(0xFFDAE2F5), style = MaterialTheme.typography.labelLarge)
                                    }
                                }
                            }
                        }
                    ) { pad ->
                        Column(
                            Modifier.fillMaxSize().padding(pad).background(Brush.verticalGradient(listOf(Color(0xFF111A31), Color(0xFF080D1B), Color(0xFF090E1C)))).padding(horizontal = 18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Spacer(Modifier.height(8.dp))
                            Box(
                                Modifier.fillMaxWidth().weight(if (showConversation) 0.85f else 1.25f),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    YaraAvatar(isSpeaking = speaking, mouthLevel = mouthLevel, hasConversation = showConversation, modifier = Modifier.size(238.dp))
                                    Spacer(Modifier.height(12.dp))
                                    Text(
                                        when { busy -> "در حال فکر کردن…" ; showConversation -> "من اینجا هستم" ; else -> "سلام، من یارا هستم" },
                                        color = Color.White,
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        "دستیار هوشمند شخصی",
                                        color = Color(0xFF9BA8C7),
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    Spacer(Modifier.height(11.dp))
                                    StatusPill(active = !busy, label = if (busy) "در حال پردازش" else "آماده گفتگو")
                                    if (!showConversation) {
                                        Spacer(Modifier.height(22.dp))
                                        QuickPrompts(onSelect = { input = it }, modifier = Modifier.fillMaxWidth())
                                    }
                                }
                            }

                            if (showConversation && lines.isNotEmpty()) {
                                LazyColumn(
                                    Modifier.fillMaxWidth().weight(1f),
                                    state = listState,
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    contentPadding = PaddingValues(vertical = 8.dp)
                                ) {
                                    items(lines.takeLast(30)) { line ->
                                        val user = line.role == "user"
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = if (user) Arrangement.End else Arrangement.Start) {
                                            Surface(
                                                color = if (user) Color(0xFF34304F) else Color(0xFF1A2940),
                                                shape = RoundedCornerShape(18.dp),
                                                modifier = Modifier.widthIn(max = 310.dp)
                                            ) {
                                                Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                                                    Text(if (user) "شما" else "یارا", color = Color(0xFFB7A0FF), style = MaterialTheme.typography.labelSmall)
                                                    Spacer(Modifier.height(3.dp))
                                                    Text(line.content, color = Color(0xFFF2F4FC), style = MaterialTheme.typography.bodyMedium)
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            Row(
                                Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedTextField(
                                    value = input,
                                    onValueChange = { input = it },
                                    modifier = Modifier.weight(1f),
                                    placeholder = { Text("با یارا صحبت کن…") },
                                    enabled = !busy,
                                    shape = RoundedCornerShape(22.dp),
                                    maxLines = 4
                                )
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    FilledTonalButton(
                                        enabled = !busy && !listening,
                                        onClick = {
                                            voiceError = null
                                            if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                                                voice.startListening()
                                            } else {
                                                microphonePermission.launch(Manifest.permission.RECORD_AUDIO)
                                            }
                                        },
                                        shape = CircleShape,
                                        contentPadding = PaddingValues(12.dp)
                                    ) { Text(if (listening) "…" else "🎙") }
                                    Text(if (listening) "گوش می‌دهم" else "صوت", style = MaterialTheme.typography.labelSmall, color = Color(0xFF9BA8C7))
                                }
                                Button(
                                    enabled = input.isNotBlank() && !busy,
                                    onClick = {
                                        val msg = input.trim()
                                        input = ""
                                        val previous = lines
                                        lines = previous + ChatLine("user", msg)
                                        showConversation = true
                                        busy = true
                                        if (!persistConversation(ChatConversation(activeConversationId, "گفتگوی جدید", System.currentTimeMillis(), lines))) {
                                            busy = false
                                            return@Button
                                        }
                                        store.saveActiveConversationId(activeConversationId)
                                        lifecycleScope.launch {
                                            val memoryStore = YaraMemoryStore(context)
                                            val reply = runCatching {
                                                when (val command = YaraMemoryCommandParser.parse(msg)) {
                                                    is YaraMemoryCommand.Save -> {
                                                        memoryStore.save(command.content)
                                                        "این مورد در حافظه بلندمدت یارا ذخیره شد."
                                                    }
                                                    is YaraMemoryCommand.Forget -> {
                                                        val removed = memoryStore.deleteMatching(command.content)
                                                        if (removed > 0) "$removed مورد از حافظه حذف شد."
                                                        else "مورد مطابقی در حافظه پیدا نشد."
                                                    }
                                                    YaraMemoryCommand.List -> {
                                                        val saved = memoryStore.list(limit = 50)
                                                        if (saved.isEmpty()) "هنوز موردی در حافظه بلندمدت ثبت نشده است."
                                                        else saved.joinToString("\n") { "${it.id}. [${it.project}] ${it.content}" }
                                                    }
                                                    null -> when (val reminderCommand = YaraReminderCommandParser.parse(msg)) {
                                                        is YaraReminderCommand.Create -> {
                                                            if (Build.VERSION.SDK_INT >= 33 &&
                                                                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                                                                pendingReminder = reminderCommand.title to reminderCommand.dueAt
                                                                notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                                                                "برای ثبت یادآوری، مجوز اعلان درخواست شد."
                                                            } else {
                                                                val reminderStore = YaraReminderStore(context)
                                                                val id = reminderStore.save(reminderCommand.title, reminderCommand.dueAt)
                                                                reminderStore.get(id)?.let { YaraReminderScheduler(context).schedule(it) }
                                                                "یادآوری ثبت شد: ${reminderCommand.title}"
                                                            }
                                                        }
                                                        YaraReminderCommand.List -> {
                                                            val reminders = YaraReminderStore(context).list()
                                                            if (reminders.isEmpty()) "یادآوری فعالی ثبت نشده است."
                                                            else reminders.joinToString("\n") {
                                                                val whenText = java.text.SimpleDateFormat("yyyy/MM/dd HH:mm", java.util.Locale("fa")).format(java.util.Date(it.dueAt))
                                                                "${it.id}: ${it.title} — $whenText"
                                                            }
                                                        }
                                                        is YaraReminderCommand.Delete -> {
                                                            YaraReminderScheduler(context).cancel(reminderCommand.id)
                                                            if (YaraReminderStore(context).delete(reminderCommand.id)) "یادآوری حذف شد."
                                                            else "یادآوری موردنظر پیدا نشد."
                                                        }
                                                        null -> when (val taskCommand = YaraTaskCommandParser.parse(msg)) {
                                                            is YaraTaskCommand.Add -> {
                                                                val id = YaraTaskStore(context).add(taskCommand.title)
                                                                "کار جدید با شناسه $id ثبت شد."
                                                            }
                                                            YaraTaskCommand.ListPending -> {
                                                                val tasks = YaraTaskStore(context).list(completed = false)
                                                                if (tasks.isEmpty()) "کار باز و ناتمامی ثبت نشده است."
                                                                else tasks.joinToString("\n") { "${it.id}. ${it.title}" }
                                                            }
                                                            YaraTaskCommand.ListCompleted -> {
                                                                val tasks = YaraTaskStore(context).list(completed = true)
                                                                if (tasks.isEmpty()) "هنوز کاری تکمیل‌شده ثبت نشده است."
                                                                else tasks.joinToString("\n") { "${it.id}. ${it.title}" }
                                                            }
                                                            is YaraTaskCommand.Complete -> {
                                                                if (YaraTaskStore(context).complete(taskCommand.id)) "کار به‌عنوان انجام‌شده ثبت شد."
                                                                else "کار باز موردنظر پیدا نشد."
                                                            }
                                                            is YaraTaskCommand.Delete -> {
                                                                if (YaraTaskStore(context).delete(taskCommand.id)) "کار حذف شد."
                                                                else "کار موردنظر پیدا نشد."
                                                            }
                                                            null -> when {
                                                                msg.startsWith("یادآوری") -> "قالب یادآوری: یادآوری فردا ساعت 09:30 | متن یادآوری یا یادآوری 2026-11-13 09:30 | متن یادآوری"
                                                                msg.startsWith("حذف یادآوری") -> "برای حذف، شناسه را بنویس: حذف یادآوری 123"
                                                                msg.startsWith("کار جدید") || msg.startsWith("وظیفه جدید") -> "قالب ثبت کار: کار جدید: عنوان کار"
                                                                msg.startsWith("انجام شد") || msg.startsWith("حذف کار") -> "شناسه کار را هم وارد کن؛ برای نمونه: انجام شد 123"
                                                                else -> when (val webCommand = YaraWebSearchCommandParser.parse(msg)) {
                                                                    is YaraWebSearchCommand.Search -> {
                                                                        val search = YaraWebSearch()
                                                                        val results = search.search(webCommand.query)
                                                                        if (results.isEmpty()) "برای این عبارت نتیجه قابل‌نمایشی پیدا نشد."
                                                                        else YaraProvider(prefs).reply(
                                                                            previous, msg, memoryStore.relevant(msg), search.asModelContext(results)
                                                                        )
                                                                    }
                                                                    null -> if (msg.startsWith("جستجو") || msg.startsWith("در اینترنت جستجو")) {
                                                                        "قالب جستجو: جستجو: عبارت موردنظر"
                                                                    } else {
                                                                        YaraProvider(prefs).reply(previous, msg, memoryStore.relevant(msg))
                                                                    }
                                                                }
                                                            }
                                                        }
                                                    }
                                                }

                                            }.getOrElse { "انجام درخواست ناموفق بود: ${it.message}" }
                                            lines = lines + ChatLine("assistant", reply)
                                            persistConversation(
                                                ChatConversation(activeConversationId, "گفتگوی جدید", System.currentTimeMillis(), lines)
                                            )
                                            if (voiceOutput && !reply.startsWith("اتصال به مدل برقرار نشد:")) voice.speak(reply)
                                            busy = false
                                        }
                                    },
                                    shape = CircleShape,
                                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp)
                                ) { Text(if (busy) "…" else "ارسال") }
                            }
                            if (voiceStatus.isNotBlank()) {
                                Text(voiceStatus, color = Color(0xFF70D9D0), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(bottom = 6.dp))
                            }
                            if (voiceError != null) {
                                Text(voiceError!!, color = Color(0xFFFF9C9C), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(bottom = 8.dp))
                            }
                            if (speaking) {
                                TextButton(onClick = { voice.stopSpeaking() }) {
                                    Text("توقف پاسخ صوتی", color = Color(0xFFFF9C9C))
                                }
                            }
                        }
                    }
                    if (showSettings) SettingsScreen(prefs, voiceOutput, { voiceOutput = it }) { showSettings = false }
                    if (showHistory) {
                        ChatHistoryDialog(
                            conversations = conversations,
                            activeConversationId = activeConversationId,
                            onSelect = { conversation ->
                                if (!busy) {
                                    activeConversationId = conversation.id
                                    store.saveActiveConversationId(conversation.id)
                                    lines = conversation.messages
                                    showConversation = lines.isNotEmpty()
                                    input = ""
                                    showHistory = false
                                }
                            },
                            onNewConversation = {
                                if (!busy) {
                                    val fresh = store.newConversation()
                                    if (persistConversation(fresh)) {
                                        activeConversationId = fresh.id
                                        store.saveActiveConversationId(fresh.id)
                                        lines = emptyList()
                                        input = ""
                                        showConversation = false
                                        showHistory = false
                                    }
                                }
                            },
                            close = { showHistory = false }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatHistoryDialog(
    conversations: List<ChatConversation>,
    activeConversationId: String,
    onSelect: (ChatConversation) -> Unit,
    onNewConversation: () -> Unit,
    close: () -> Unit
) {
    val history = conversations
        .filter { it.messages.isNotEmpty() }
        .sortedByDescending { it.updatedAt }

    AlertDialog(
        onDismissRequest = close,
        title = { Text("سوابق گفتگوها") },
        text = {
            if (history.isEmpty()) {
                Text("هنوز گفتگویی ذخیره نشده است.")
            } else {
                LazyColumn(
                    Modifier.heightIn(max = 460.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(history, key = { it.id }) { conversation ->
                        Surface(
                            onClick = { onSelect(conversation) },
                            shape = RoundedCornerShape(12.dp),
                            color = if (conversation.id == activeConversationId) Color(0xFF34304F) else Color(0xFF1A2940),
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                if (conversation.id == activeConversationId) Color(0xFFB7A0FF) else Color.White.copy(alpha = 0.07f)
                            )
                        ) {
                            Column(Modifier.fillMaxWidth().padding(12.dp)) {
                                Text(
                                    conversation.title,
                                    color = Color.White,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 2
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "${conversation.messages.size} پیام · " +
                                        java.text.SimpleDateFormat("yyyy/MM/dd HH:mm", java.util.Locale("fa"))
                                            .format(java.util.Date(conversation.updatedAt)),
                                    color = Color(0xFF9BA8C7),
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onNewConversation) { Text("＋ چت جدید") }
                TextButton(onClick = close) { Text("بستن") }
            }
        }
    )
}

@Composable
private fun StatusPill(active: Boolean, label: String) {
    Surface(
        color = Color(0xFF17263A),
        shape = CircleShape,
        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF70D9D0).copy(alpha = 0.18f))
    ) {
        Row(Modifier.padding(horizontal = 13.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(7.dp).background(if (active) Color(0xFF70D9D0) else Color(0xFFB7A0FF), CircleShape))
            Spacer(Modifier.width(8.dp))
            Text(label, color = Color(0xFFD4E5E8), style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun QuickPrompts(onSelect: (String) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text("از کجا شروع کنیم؟", color = Color(0xFFDDE3F4), fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                "حافظه بلندمدت" to "فهرست حافظه",
                "کارهای من" to "کارها",
                "یادآوری‌ها" to "یادآوری‌ها",
                "جستجوی اینترنت" to "جستجو: ",
                "بررسی موضوع" to "یک موضوع را بررسی کن",
                "برنامه‌ریزی" to "برایم برنامه‌ریزی کن"
            ).forEach { (label, command) ->
                AssistChip(
                    onClick = { onSelect(command) },
                    label = { Text(label, maxLines = 1) },
                    colors = AssistChipDefaults.assistChipColors(containerColor = Color(0xFF17223A), labelColor = Color(0xFFD9DDF0)),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.08f))
                )
            }
        }
    }
}

@Composable
private fun YaraAvatar(isSpeaking: Boolean, mouthLevel: Float, hasConversation: Boolean, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val webViewRef = remember { mutableStateOf<WebView?>(null) }
    DisposableEffect(Unit) {
        onDispose {
            webViewRef.value?.stopLoading()
            webViewRef.value?.destroy()
            webViewRef.value = null
        }
    }
    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            val assetLoader = WebViewAssetLoader.Builder()
                .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(ctx))
                .build()
            WebView(ctx).apply {
                setBackgroundColor(android.graphics.Color.TRANSPARENT)
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.allowFileAccess = false
                settings.allowContentAccess = true
                settings.mediaPlaybackRequiresUserGesture = false
                webViewClient = object : WebViewClient() {
                    override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest) =
                        assetLoader.shouldInterceptRequest(request.url)
                }
                webViewRef.value = this
                loadUrl("https://appassets.androidplatform.net/assets/yara_avatar.html")
            }
        },
        update = { view ->
            view.evaluateJavascript(
                "window.yaraSetState && window.yaraSetState($isSpeaking, $hasConversation, ${mouthLevel.coerceIn(0f, 1f)})",
                null
            )
        }
    )
}

@Composable
private fun SettingsScreen(
    prefs: YaraPreferences,
    voiceOutput: Boolean,
    onVoiceOutputChange: (Boolean) -> Unit,
    close: () -> Unit
) {
    val sections = listOf("هوش مصنوعی", "افزونه‌ها", "صدا", "اعلان‌ها", "امنیت", "بروزرسانی")
    var selectedSection by remember { mutableStateOf("هوش مصنوعی") }
    val initialGroq = prefs.groq
    val initialGemini = prefs.gemini
    var groqBase by remember { mutableStateOf(initialGroq.baseUrl) }
    var groqModel by remember { mutableStateOf(initialGroq.model) }
    var groqKey by remember { mutableStateOf(initialGroq.apiKey) }
    var geminiBase by remember { mutableStateOf(initialGemini.baseUrl) }
    var geminiModel by remember { mutableStateOf(initialGemini.model) }
    var geminiKey by remember { mutableStateOf(initialGemini.apiKey) }
    var fallback by remember { mutableStateOf(prefs.fallbackEnabled) }
    var shareMemories by remember { mutableStateOf(prefs.shareMemoriesWithProviders) }
    var primaryProviderId by remember { mutableStateOf(prefs.primaryProviderId) }
    var error by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = close,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("تنظیمات یارا")
                Text("تنظیمات در بخش‌های جداگانه", color = Color(0xFF9BA8C7), style = MaterialTheme.typography.labelSmall)
            }
        },
        text = {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 590.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    sections.forEach { section ->
                        FilterChip(
                            selected = selectedSection == section,
                            onClick = { selectedSection = section },
                            label = { Text(section) }
                        )
                    }
                }
                Divider(color = Color.White.copy(alpha = 0.08f))
                Column(
                    Modifier.fillMaxWidth().weight(1f, fill = false).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    when (selectedSection) {
                        "هوش مصنوعی" -> {
                            Text("مدیریت مدل‌ها و اتصال‌ها", color = Color(0xFF70D9D0), fontWeight = FontWeight.Bold)
                            Text("سرویس اصلی", color = Color.White, fontWeight = FontWeight.SemiBold)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                RadioButton(selected = primaryProviderId == "groq", onClick = { primaryProviderId = "groq" })
                                Text("Groq")
                                Spacer(Modifier.width(12.dp))
                                RadioButton(selected = primaryProviderId == "gemini", onClick = { primaryProviderId = "gemini" })
                                Text("Google Gemini")
                            }
                            Text("Groq", color = Color(0xFF70D9D0), fontWeight = FontWeight.SemiBold)
                            OutlinedTextField(groqBase, { groqBase = it }, modifier = Modifier.fillMaxWidth(), label = { Text("نشانی پایه Groq") }, singleLine = true)
                            OutlinedTextField(groqModel, { groqModel = it }, modifier = Modifier.fillMaxWidth(), label = { Text("مدل Groq") }, singleLine = true)
                            OutlinedTextField(groqKey, { groqKey = it }, modifier = Modifier.fillMaxWidth(), label = { Text("کلید API Groq") }, singleLine = true, visualTransformation = PasswordVisualTransformation())
                            Divider()
                            Text("Google Gemini", color = Color(0xFF70D9D0), fontWeight = FontWeight.SemiBold)
                            OutlinedTextField(geminiBase, { geminiBase = it }, modifier = Modifier.fillMaxWidth(), label = { Text("نشانی پایه Gemini") }, singleLine = true)
                            OutlinedTextField(geminiModel, { geminiModel = it }, modifier = Modifier.fillMaxWidth(), label = { Text("مدل Gemini") }, singleLine = true)
                            OutlinedTextField(geminiKey, { geminiKey = it }, modifier = Modifier.fillMaxWidth(), label = { Text("کلید API Gemini") }, singleLine = true, visualTransformation = PasswordVisualTransformation())
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = fallback, onCheckedChange = { fallback = it })
                                Text("استفاده از مدل جایگزین هنگام اختلال")
                            }
                            Text("کلیدها در فضای امن محلی برنامه نگهداری می‌شوند؛ آن‌ها را در چت یا مخزن کد وارد نکن.", style = MaterialTheme.typography.bodySmall, color = Color(0xFF9BA8C7))
                        }
                        "افزونه‌ها" -> {
                            Text("افزونه‌ها و قابلیت‌های یارا", color = Color(0xFF70D9D0), fontWeight = FontWeight.Bold)
                            Text("این بخش محل مدیریت افزونه‌ها خواهد بود. قابلیت‌های زیر اکنون در برنامه موجودند؛ هنوز سامانه نصب/حذف افزونه‌های مستقل به نسخه Android متصل نشده است.", color = Color(0xFF9BA8C7), style = MaterialTheme.typography.bodySmall)
                            listOf(
                                "حافظه بلندمدت" to "ماژول داخلی",
                                "یادآوری‌ها و اعلان‌ها" to "ماژول داخلی",
                                "مدیریت کارها" to "ماژول داخلی",
                                "جستجوی اینترنت" to "ماژول داخلی",
                                "ورودی و خروجی صوتی" to "ماژول داخلی"
                            ).forEach { (name, status) ->
                                Surface(
                                    color = Color(0xFF1A2940),
                                    shape = RoundedCornerShape(12.dp),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.07f))
                                ) {
                                    Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text(name, color = Color.White, style = MaterialTheme.typography.bodyMedium)
                                        Text(status, color = Color(0xFF70D9D0), style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                            Text("اتصال فروشگاه افزونه‌ها، فعال/غیرفعال‌سازی و نصب مستقل در مرحله بعدی توسعه اضافه می‌شود؛ در این نسخه هیچ قابلیت فعالی حذف نشده است.", color = Color(0xFFFFD28A), style = MaterialTheme.typography.bodySmall)
                        }
                        "صدا" -> {
                            Text("تنظیمات گفتار", color = Color(0xFF70D9D0), fontWeight = FontWeight.Bold)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("پاسخ صوتی یارا", color = Color.White)
                                    Text("خواندن پاسخ‌ها با صدای بلند", color = Color(0xFF9BA8C7), style = MaterialTheme.typography.bodySmall)
                                }
                                Switch(checked = voiceOutput, onCheckedChange = onVoiceOutputChange)
                            }
                            Text("برای ورودی صوتی، از دکمه میکروفون در صفحه گفتگو استفاده کن.", color = Color(0xFF9BA8C7), style = MaterialTheme.typography.bodySmall)
                        }
                        "اعلان‌ها" -> {
                            Text("یادآوری‌ها و اعلان‌ها", color = Color(0xFF70D9D0), fontWeight = FontWeight.Bold)
                            Text("زمان‌بندی یادآوری‌ها در حال حاضر از طریق گفت‌وگو انجام می‌شود. مجوز اعلان را می‌توانی از تنظیمات Android برای برنامه یارا مدیریت کنی.", color = Color.White)
                            Text("مدیریت کامل یادآوری‌ها و انتخاب صدای اعلان در پنل تنظیمات آینده اضافه خواهد شد.", color = Color(0xFF9BA8C7), style = MaterialTheme.typography.bodySmall)
                        }
                        "امنیت" -> {
                            Text("حریم خصوصی و امنیت", color = Color(0xFF70D9D0), fontWeight = FontWeight.Bold)
                            Text("کلیدهای اتصال مدل‌ها باید فقط در فضای امن محلی برنامه ذخیره شوند. هیچ کلید محرمانه‌ای نباید در گزارش‌ها، گفتگوها یا مخزن عمومی قرار گیرد.", color = Color.White)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = shareMemories, onCheckedChange = { shareMemories = it })
                                Text("اجازه ارسال حافظه‌های مرتبط به Provider ابری")
                            }
                            Text("این گزینه پیش‌فرض خاموش است. با روشن‌کردن آن، حافظه‌های مرتبط با پرسش همراه درخواست برای Provider انتخاب‌شده ارسال می‌شوند.", color = Color(0xFFFFD28A), style = MaterialTheme.typography.bodySmall)
                            Text("مدیریت مجوزها، پشتیبان‌گیری رمزنگاری‌شده و کنترل نشست‌ها در نسخه‌های بعدی تکمیل می‌شود.", color = Color(0xFF9BA8C7), style = MaterialTheme.typography.bodySmall)
                        }
                        "بروزرسانی" -> {
                            Text("بروزرسانی یارا", color = Color(0xFF70D9D0), fontWeight = FontWeight.Bold)
                            Text("هدف این بخش دریافت نسخه جدید، اعتبارسنجی امضا و نصب به‌روزرسانی بدون حذف برنامه یا پاک شدن تنظیمات است.", color = Color.White)
                            Text("سامانه به‌روزرسانی هنوز فعال نشده است؛ تا زمان تکمیل امضای پایدار و انتشار امن، نصب نسخه‌های آزمایشی به‌صورت دستی انجام می‌شود.", color = Color(0xFFFFD28A), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                runCatching {
                    prefs.saveProviders(
                    groqBase, groqModel, groqKey, geminiBase, geminiModel, geminiKey,
                    fallback, primaryProviderId, shareMemories = shareMemories
                )
                }.onSuccess { close() }
                    .onFailure { error = it.message ?: "ذخیره تنظیمات ناموفق بود." }
            }) { Text("ذخیره تغییرات") }
        },
        dismissButton = { TextButton(onClick = close) { Text("بستن") } }
    )
}
