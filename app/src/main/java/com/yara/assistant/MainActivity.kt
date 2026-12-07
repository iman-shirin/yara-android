package com.yara.assistant

import android.os.Bundle
import org.json.JSONObject
import android.os.Build
import android.webkit.WebView
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream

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
            val loadResult = withContext(Dispatchers.IO) { runCatching { store.load() } }
            val saved = loadResult.getOrDefault(emptyList())
            val initialStorageError = loadResult.exceptionOrNull()?.let {
                "تاریخچه خوانده نشد؛ برای حفظ داده‌های قبلی، ذخیرهٔ تاریخچه متوقف شده است."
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
                    var lines by remember { mutableStateOf(saved) }
                    var chatStorageError by remember { mutableStateOf(initialStorageError) }
                    var input by remember { mutableStateOf("") }
                    var busy by remember { mutableStateOf(false) }
                    val context = LocalContext.current
                    val voice = remember { YaraVoice(context) { prefs.remoteSpeechRecognitionAllowed } }
                    val toolHost = remember(context) { YaraToolHost(context) }
                    var listening by remember { mutableStateOf(false) }
                    var speaking by remember { mutableStateOf(false) }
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
                            lifecycleScope.launch {
                                val reminderReply = if (granted || Build.VERSION.SDK_INT < 33) {
                                    runCatching {
                                        val reminder = withContext(Dispatchers.IO) {
                                            val reminderStore = YaraReminderStore(context)
                                            val id = reminderStore.save(pending.first, pending.second)
                                            reminderStore.get(id)
                                        }
                                        reminder?.let { YaraReminderScheduler(context).schedule(it) }
                                        "یادآوری ثبت شد: ${pending.first}"
                                    }.getOrElse { "ثبت یادآوری ناموفق بود: ${it.message}" }
                                } else {
                                    "مجوز اعلان داده نشد؛ یادآوری ثبت نشد. از تنظیمات اندروید مجوز اعلان یارا را فعال کن."
                                }
                                lines = lines + ChatLine("assistant", reminderReply)
                                val historySnapshot = lines
                                runCatching { withContext(Dispatchers.IO) { store.save(historySnapshot) } }
                                    .onFailure { chatStorageError = "ذخیرهٔ تاریخچه متوقف شد تا داده‌های قبلی حفظ شوند." }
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
                            val reminders = withContext(Dispatchers.IO) { YaraReminderStore(context).list() }
                            val scheduler = YaraReminderScheduler(context)
                            reminders.forEach(scheduler::schedule)
                        }
                    }
                    DisposableEffect(voice) {
                        voice.onResult = { recognized -> runOnUiThread { input = recognized; voiceError = null } }
                        voice.onError = { message -> runOnUiThread { voiceError = message } }
                        voice.onStatus = { message -> runOnUiThread { voiceStatus = message } }
                        voice.onListeningChanged = { value -> runOnUiThread { listening = value } }
                        voice.onSpeakingChanged = { value -> runOnUiThread { speaking = value } }
                        onDispose { voice.release() }
                    }
                    var showSettings by remember { mutableStateOf(false) }
                    var showConversation by remember { mutableStateOf(saved.isNotEmpty()) }
                    val listState = rememberLazyListState()

                    LaunchedEffect(lines.size, showConversation) {
                        val visibleCount = minOf(lines.size, 30)
                        if (!showConversation || visibleCount == 0) return@LaunchedEffect
                        val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
                        val totalItems = listState.layoutInfo.totalItemsCount
                        val wasNearBottom = totalItems == 0 || lastVisible >= totalItems - 3
                        if (wasNearBottom) listState.animateScrollToItem(visibleCount - 1)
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
                                Surface(
                                    onClick = { showSettings = true },
                                    shape = RoundedCornerShape(13.dp),
                                    color = Color(0xFF1A2440),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.07f))
                                ) {
                                    Text("⚙  تنظیمات", Modifier.padding(horizontal = 13.dp, vertical = 10.dp), color = Color(0xFFDAE2F5), style = MaterialTheme.typography.labelLarge)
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
                                    YaraAvatar(modifier = Modifier.size(238.dp))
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
                                        lifecycleScope.launch {
                                            val userHistorySnapshot = lines
                                            runCatching { withContext(Dispatchers.IO) { store.save(userHistorySnapshot) } }
                                                .onFailure { chatStorageError = "ذخیرهٔ تاریخچه متوقف شد تا داده‌های قبلی حفظ شوند." }
                                            val memoryStore = YaraMemoryStore(context)
                                            val reply = runCatching {
                                                when (val command = YaraMemoryCommandParser.parse(msg)) {
                                                    is YaraMemoryCommand.Save -> {
                                                        withContext(Dispatchers.IO) { memoryStore.save(command.content) }
                                                        "این مورد در حافظه بلندمدت یارا ذخیره شد."
                                                    }
                                                    is YaraMemoryCommand.Forget -> {
                                                        val removed = withContext(Dispatchers.IO) { memoryStore.deleteMatching(command.content) }
                                                        if (removed > 0) "$removed مورد از حافظه حذف شد."
                                                        else "مورد مطابقی در حافظه پیدا نشد."
                                                    }
                                                    is YaraMemoryCommand.Search -> toolHost.runReadOnly(
                                                        "memory.search",
                                                        JSONObject().put("query", command.query)
                                                    )
                                                    YaraMemoryCommand.List -> toolHost.runReadOnly("memory.list")
                                                    null -> when (val reminderCommand = YaraReminderCommandParser.parse(msg)) {
                                                        is YaraReminderCommand.Create -> {
                                                            if (Build.VERSION.SDK_INT >= 33 &&
                                                                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                                                                pendingReminder = reminderCommand.title to reminderCommand.dueAt
                                                                notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                                                                "برای ثبت یادآوری، مجوز اعلان درخواست شد."
                                                            } else {
                                                                val reminder = withContext(Dispatchers.IO) {
                                                                    val reminderStore = YaraReminderStore(context)
                                                                    val id = reminderStore.save(reminderCommand.title, reminderCommand.dueAt)
                                                                    reminderStore.get(id)
                                                                }
                                                                reminder?.let { YaraReminderScheduler(context).schedule(it) }
                                                                "یادآوری ثبت شد: ${reminderCommand.title}"
                                                            }
                                                        }
                                                        YaraReminderCommand.List -> toolHost.runReadOnly("reminders.list")
                                                        is YaraReminderCommand.Delete -> {
                                                            YaraReminderScheduler(context).cancel(reminderCommand.id)
                                                            val deleted = withContext(Dispatchers.IO) {
                                                                YaraReminderStore(context).delete(reminderCommand.id)
                                                            }
                                                            if (deleted) "یادآوری حذف شد."
                                                            else "یادآوری موردنظر پیدا نشد."
                                                        }
                                                        null -> when (val taskCommand = YaraTaskCommandParser.parse(msg)) {
                                                            is YaraTaskCommand.Add -> {
                                                                val id = withContext(Dispatchers.IO) { YaraTaskStore(context).add(taskCommand.title) }
                                                                "کار جدید با شناسه $id ثبت شد."
                                                            }
                                                            YaraTaskCommand.ListPending -> toolHost.runReadOnly(
                                                                "tasks.list",
                                                                JSONObject().put("completed", false)
                                                            )
                                                            YaraTaskCommand.ListCompleted -> toolHost.runReadOnly(
                                                                "tasks.list",
                                                                JSONObject().put("completed", true)
                                                            )
                                                            is YaraTaskCommand.Complete -> {
                                                                if (withContext(Dispatchers.IO) { YaraTaskStore(context).complete(taskCommand.id) }) "کار به‌عنوان انجام‌شده ثبت شد."
                                                                else "کار باز موردنظر پیدا نشد."
                                                            }
                                                            is YaraTaskCommand.Delete -> {
                                                                if (withContext(Dispatchers.IO) { YaraTaskStore(context).delete(taskCommand.id) }) "کار حذف شد."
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
                                            val assistantHistorySnapshot = lines
                                            runCatching { withContext(Dispatchers.IO) { store.save(assistantHistorySnapshot) } }
                                                .onFailure { chatStorageError = "ذخیرهٔ تاریخچه متوقف شد تا داده‌های قبلی حفظ شوند." }
                                            if (voiceOutput && !reply.startsWith("اتصال به مدل برقرار نشد:")) voice.speak(reply)
                                            busy = false
                                        }
                                    },
                                    shape = CircleShape,
                                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp)
                                ) { Text(if (busy) "…" else "ارسال") }
                            }
                            if (chatStorageError != null) {
                                Text(chatStorageError!!, color = Color(0xFFFFC879), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(bottom = 8.dp))
                            }
                            if (voiceStatus.isNotBlank()) {
                                Text(voiceStatus, color = Color(0xFF70D9D0), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(bottom = 6.dp))
                            }
                            if (voiceError != null) {
                                Text(voiceError!!, color = Color(0xFFFF9C9C), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(bottom = 8.dp))
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("پاسخ صوتی", color = Color(0xFF9BA8C7), style = MaterialTheme.typography.labelMedium)
                                Switch(checked = voiceOutput, onCheckedChange = { voiceOutput = it })
                                if (speaking) {
                                    TextButton(onClick = { voice.stopSpeaking() }) {
                                        Text("توقف صدا", color = Color(0xFFFF9C9C))
                                    }
                                }
                            }
                        }
                    }
                    if (showSettings) SettingsDialog(prefs) { showSettings = false }
                }
            }
        }
    }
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
private fun YaraAvatar(modifier: Modifier = Modifier) {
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
                settings.javaScriptEnabled = false
                settings.domStorageEnabled = false
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                settings.allowFileAccessFromFileURLs = false
                settings.allowUniversalAccessFromFileURLs = false
                settings.blockNetworkLoads = true
                settings.javaScriptCanOpenWindowsAutomatically = false
                settings.setSupportMultipleWindows(false)
                settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                settings.safeBrowsingEnabled = true
                webViewClient = object : WebViewClient() {
                    private fun isLocalAsset(url: android.net.Uri): Boolean =
                        url.scheme == "https" &&
                            url.host == "appassets.androidplatform.net" &&
                            url.path?.startsWith("/assets/") == true

                    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean =
                        !isLocalAsset(request.url)

                    override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
                        if (isLocalAsset(request.url)) {
                            return assetLoader.shouldInterceptRequest(request.url)
                        }
                        return WebResourceResponse(
                            "text/plain",
                            "utf-8",
                            403,
                            "Blocked",
                            emptyMap(),
                            ByteArrayInputStream(ByteArray(0))
                        )
                    }
                }
                webViewRef.value = this
                loadUrl("https://appassets.androidplatform.net/assets/yara_avatar.html")
            }
        }
    )
}

@Composable
private fun SettingsDialog(prefs: YaraPreferences, close: () -> Unit) {
    val initialGroq = prefs.groq
    val initialGemini = prefs.gemini
    val initialOpenai = prefs.openai
    val initialPrivate = prefs.privateLm
    var groqBase by remember { mutableStateOf(initialGroq.baseUrl) }
    var groqModel by remember { mutableStateOf(initialGroq.model) }
    var groqKey by remember { mutableStateOf(initialGroq.apiKey) }
    var geminiBase by remember { mutableStateOf(initialGemini.baseUrl) }
    var geminiModel by remember { mutableStateOf(initialGemini.model) }
    var geminiKey by remember { mutableStateOf(initialGemini.apiKey) }
    var openaiBase by remember { mutableStateOf(initialOpenai.baseUrl) }
    var openaiModel by remember { mutableStateOf(initialOpenai.model) }
    var openaiKey by remember { mutableStateOf(initialOpenai.apiKey) }
    var privateBase by remember { mutableStateOf(initialPrivate.baseUrl) }
    var privateModel by remember { mutableStateOf(initialPrivate.model) }
    var privateKey by remember { mutableStateOf(initialPrivate.apiKey) }
    var privateAllowCloudFallback by remember { mutableStateOf(prefs.privateAllowCloudFallback) }
    var fallback by remember { mutableStateOf(prefs.fallbackEnabled) }
    var shareMemories by remember { mutableStateOf(prefs.shareMemoriesWithProviders) }
    var remoteSpeechRecognition by remember { mutableStateOf(prefs.remoteSpeechRecognitionAllowed) }
    var primaryProviderId by remember { mutableStateOf(prefs.primaryProviderId) }
    var error by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = close,
        title = { Text("اتصال سرویس‌های هوش مصنوعی") },
        text = {
            Column(
                Modifier.heightIn(max = 620.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("انتخاب سرویس اصلی", color = Color(0xFF70D9D0), fontWeight = FontWeight.Bold)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = primaryProviderId == "groq", onClick = { primaryProviderId = "groq" })
                    Text("Groq")
                    Spacer(Modifier.width(18.dp))
                    RadioButton(selected = primaryProviderId == "gemini", onClick = { primaryProviderId = "gemini" })
                    Text("Google Gemini")
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = primaryProviderId == "openai", onClick = { primaryProviderId = "openai" })
                    Text("OpenAI")
                    Spacer(Modifier.width(18.dp))
                    RadioButton(selected = primaryProviderId == "private", onClick = { primaryProviderId = "private" })
                    Text("Private LM")
                }
                Text("تنظیمات Groq", color = Color(0xFF70D9D0), fontWeight = FontWeight.Bold)
                OutlinedTextField(groqBase, { groqBase = it }, label = { Text("نشانی پایه Groq") }, singleLine = true)
                OutlinedTextField(groqModel, { groqModel = it }, label = { Text("مدل Groq") }, singleLine = true)
                OutlinedTextField(groqKey, { groqKey = it }, label = { Text("کلید API Groq") }, singleLine = true, visualTransformation = PasswordVisualTransformation())

                Divider()
                Text("تنظیمات Google Gemini", color = Color(0xFF70D9D0), fontWeight = FontWeight.Bold)
                OutlinedTextField(geminiBase, { geminiBase = it }, label = { Text("نشانی پایه Gemini") }, singleLine = true)
                OutlinedTextField(geminiModel, { geminiModel = it }, label = { Text("مدل Gemini") }, singleLine = true)
                OutlinedTextField(geminiKey, { geminiKey = it }, label = { Text("کلید API Gemini") }, singleLine = true, visualTransformation = PasswordVisualTransformation())

                Divider()
                Text("تنظیمات OpenAI", color = Color(0xFF70D9D0), fontWeight = FontWeight.Bold)
                OutlinedTextField(openaiBase, { openaiBase = it }, label = { Text("نشانی پایه OpenAI") }, singleLine = true)
                OutlinedTextField(openaiModel, { openaiModel = it }, label = { Text("مدل OpenAI") }, singleLine = true)
                OutlinedTextField(openaiKey, { openaiKey = it }, label = { Text("کلید API OpenAI") }, singleLine = true, visualTransformation = PasswordVisualTransformation())

                Divider()
                Text("تنظیمات Private LM (سرور محلی یا خصوصی)", color = Color(0xFF70D9D0), fontWeight = FontWeight.Bold)
                Text("Ollama / LM Studio / llama.cpp / vLLM با API سازگار OpenAI. نمونه: http://192.168.1.20:11434/v1",
                    style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(privateBase, { privateBase = it }, label = { Text("نشانی پایه Private LM") }, singleLine = true)
                Text("در نسخهٔ آزمایشی، HTTP فقط برای localhost و شبکهٔ خصوصی مجاز است؛ نسخهٔ انتشار برای Private LM به HTTPS نیاز دارد.", style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(privateModel, { privateModel = it }, label = { Text("نام مدل محلی") }, singleLine = true)
                OutlinedTextField(privateKey, { privateKey = it }, label = { Text("کلید API (اختیاری)") }, singleLine = true, visualTransformation = PasswordVisualTransformation())

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = fallback, onCheckedChange = { fallback = it })
                    Text("فعال‌سازی fallback برای خطاهای موقت؛ ممکن است داده به ارائه‌دهندهٔ دیگری ارسال شود")
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = privateAllowCloudFallback, onCheckedChange = { privateAllowCloudFallback = it })
                    Text("اجازهٔ ارسال گفتگو از Private LM به سرویس ابری در صورت قطعی (پیش‌فرض خاموش)")
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = shareMemories, onCheckedChange = { shareMemories = it })
                    Text("ارسال حافظهٔ مرتبط به ارائه‌دهندهٔ انتخاب‌شده")
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = remoteSpeechRecognition,
                        onCheckedChange = { remoteSpeechRecognition = it }
                    )
                    Text("اجازهٔ تشخیص گفتار راه‌دور؛ ممکن است صدای ضبط‌شده به سرویس بیرونی ارسال شود")
                }
                Text("تشخیص گفتار روی دستگاه در اولویت است. تشخیص راه‌دور فقط با فعال‌کردن گزینهٔ بالا مجاز می‌شود. انتقال خودکار مدل روی خطاهای احراز هویت، سهمیه یا محدودیت نرخ انجام نمی‌شود. ارسال حافظه خاموش است مگر آنکه آن را روشن کنی. کلیدها در Android Keystore نگهداری می‌شوند.", style = MaterialTheme.typography.bodySmall)
                if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                runCatching {
                    prefs.saveProviders(
                        groqBase, groqModel, groqKey,
                        geminiBase, geminiModel, geminiKey,
                        openaiBase, openaiModel, openaiKey,
                        privateBase, privateModel, privateKey,
                        fallback, primaryProviderId, privateAllowCloudFallback, shareMemories, remoteSpeechRecognition
                    )
                }.onSuccess { close() }
                    .onFailure { error = it.message ?: "ذخیره تنظیمات ناموفق بود." }
            }) { Text("ذخیره") }
        },
        dismissButton = { TextButton(onClick = close) { Text("انصراف") } }
    )
}
