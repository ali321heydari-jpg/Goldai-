package com.goldai.analyst

import com.goldai.analyst.analysis.Candle
import com.goldai.analyst.analysis.IndicatorEngine
import com.goldai.analyst.analysis.CandleCsvParser
import com.goldai.analyst.analysis.CandleDatasetDiagnostics
import com.goldai.analyst.analysis.CandleDatasetDiagnosticsEngine
import com.goldai.analyst.analysis.HistoricalCsvAnalysisPipeline
import com.goldai.analyst.analysis.HistoricalDatasetAnalysis
import com.goldai.analyst.analysis.HistoricalDatasetMetadata
import com.goldai.analyst.analysis.OfflineTechnicalAnalysisEngine
import com.goldai.analyst.analysis.OfflineDirectionalBias
import com.goldai.analyst.analysis.DatasetVolumeMeaning
import com.goldai.analyst.analysis.DatasetTimestampBasis
import com.goldai.analyst.market.Instrument
import com.goldai.analyst.market.BiquoteXauUsdRestAdapter
import com.goldai.analyst.market.HivaExMazanehRestAdapter
import com.goldai.analyst.market.HivaExAuthException
import com.goldai.analyst.analysis.AiConsensusSignal
import com.goldai.analyst.analysis.AiProviderMode
import com.goldai.analyst.analysis.toProviderMode
import com.goldai.analyst.analysis.AiResearchCoordinator
import com.goldai.analyst.analysis.AiResearchRequestFactory
import com.goldai.analyst.analysis.AiResearchRun
import com.goldai.analyst.analysis.AiSignalIntegrator
import com.goldai.analyst.analysis.GatewaySessionResult
import com.goldai.analyst.analysis.IdentitySessionClient
import com.goldai.analyst.analysis.PadraAiGatewayClient
import com.goldai.analyst.market.Quote
import com.goldai.analyst.market.QuoteFeedContext
import com.goldai.analyst.market.PriceUnit
import com.goldai.analyst.market.MarketSessionState
import com.goldai.analyst.market.MarketDataQualityGate
import com.goldai.analyst.market.MarketDataQualityStatus
import com.goldai.analyst.market.MarketDatasetKey
import com.goldai.analyst.market.MarketDatasetRegistry
import com.goldai.analyst.market.MarketDatasetSnapshot
import com.goldai.analyst.market.Timeframe as MarketTimeframe
import com.goldai.analyst.signal.AlertDecision
import com.goldai.analyst.signal.AlertDeduplicator
import com.goldai.analyst.signal.AlertEvent
import com.goldai.analyst.signal.InMemorySignalJournalStore
import com.goldai.analyst.signal.RoomSignalJournalStore
import com.goldai.analyst.signal.SelfImprovementEngine
import com.goldai.analyst.signal.SignalAvailability
import com.goldai.analyst.signal.SignalJournalContracts
import com.goldai.analyst.signal.SignalJournalEntry
import com.goldai.analyst.signal.SignalJournalManager
import com.goldai.analyst.signal.SignalReport
import com.goldai.analyst.signal.SignalReportFactory
import com.goldai.analyst.media.FrameTimestamp
import com.goldai.analyst.media.ImagePayloadPreparer
import com.goldai.analyst.media.MediaAsset
import com.goldai.analyst.media.MediaAnalysisRequest
import com.goldai.analyst.media.MediaKind
import com.goldai.analyst.media.MediaSignalSynthesizer
import com.goldai.analyst.media.PadraImageAssessmentFormatter
import com.goldai.analyst.media.PadraImageAnalysisGatewayClient
import com.goldai.analyst.media.PadraImageGatewayResult
import com.goldai.analyst.media.PadraImageInput
import org.json.JSONObject
import com.goldai.analyst.market.Timeframe

import android.os.Bundle
import android.content.Intent
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import java.util.Locale
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import android.net.Uri
import android.provider.OpenableColumns
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.foundation.Image
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import android.webkit.WebView
import android.webkit.WebViewClient
import android.webkit.WebResourceRequest
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.max

/**
 * Decode chart previews at a bounded resolution. Decoding the original full-size
 * gallery image can allocate hundreds of MB and crash low-memory phones.
 */
private fun decodePreviewBitmap(context: Context, uri: Uri, maxDimension: Int = 1600): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    val boundsStream = context.contentResolver.openInputStream(uri) ?: return null
    boundsStream.use { BitmapFactory.decodeStream(it, null, bounds) }
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0 || maxDimension <= 0) return null

    var sampleSize = 1
    while (bounds.outWidth / sampleSize > maxDimension ||
        bounds.outHeight / sampleSize > maxDimension) {
        sampleSize *= 2
    }
    val options = BitmapFactory.Options().apply {
        inSampleSize = sampleSize
        inPreferredConfig = Bitmap.Config.ARGB_8888
    }
    return context.contentResolver.openInputStream(uri)?.use {
        BitmapFactory.decodeStream(it, null, options)
    }
}

private val demoCloses = listOf(2320.0,2324.0,2318.0,2327.0,2331.0,2328.0,2336.0,2332.0,2340.0,2344.0,2339.0,2347.0,2351.0,2348.0,2355.0,2352.0,2360.0,2357.0,2364.0,2368.0,2362.0,2370.0,2374.0,2371.0,2378.0,2375.0,2382.0,2386.0,2380.0,2389.0)
private val demoCandles = demoCloses.mapIndexed { index, close ->
    val previous = demoCloses.getOrNull(index - 1) ?: close
    Candle(
        timestampMillis = index * 60_000L,
        open = previous,
        high = maxOf(previous, close) + 1.0,
        low = minOf(previous, close) - 1.0,
        close = close
    )
}
private val demoIndicators = IndicatorEngine.analyze(demoCandles)

private fun marketSessionLabel(session: MarketSessionState): String = when (session) {
    MarketSessionState.OPEN -> "باز (طبق اعلام منبع)"
    MarketSessionState.CLOSED -> "بسته (طبق اعلام منبع)"
    MarketSessionState.UNKNOWN -> "نامشخص"
}

private fun formatAiPrice(instrument: Instrument, value: Double): String = when (instrument) {
    Instrument.XAU_USD -> "%.2f دلار/اونس".format(value)
    Instrument.MELTED_GOLD_IRAN -> "%.0f تومان/گرم".format(value)
    else -> "%.0f ریال/گرم".format(value)
}

/**
 * HivaEx session refresh, contract verified from the live dashboard bundle
 * (2026-12-26): POST https://hivaex.ir/api/user/api/auth/token/refresh/ with
 * {"refresh": ...} returns {"access", "refresh"}. This is session MAINTENANCE
 * only — the strict read-only rule (handoff §20.2) is untouched: no order,
 * portfolio or trading endpoint is ever called, and the mazaneh bars adapter
 * still issues GET requests only.
 */
private fun refreshHivaexSession(refreshToken: String): Pair<String, String>? {
    if (refreshToken.isBlank()) return null
    return runCatching {
        val connection = java.net.URL("https://hivaex.ir/api/user/api/auth/token/refresh/")
            .openConnection() as java.net.HttpURLConnection
        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = 8_000
            connection.readTimeout = 12_000
            connection.instanceFollowRedirects = false
            connection.useCaches = false
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            connection.setRequestProperty("Accept", "application/json")
            val payload = org.json.JSONObject().put("refresh", refreshToken).toString()
            connection.setFixedLengthStreamingMode(payload.toByteArray(Charsets.UTF_8).size)
            connection.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
            if (connection.responseCode !in 200..299) return null
            val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val json = org.json.JSONObject(body)
            val access = json.optString("access").takeIf { it.isNotBlank() } ?: return null
            val refresh = json.optString("refresh").takeIf { it.isNotBlank() } ?: refreshToken
            access to refresh
        } finally {
            connection.disconnect()
        }
    }.getOrNull()
}

private fun liveXauAcceptedStatus(
    quote: Quote?,
    feed: QuoteFeedContext,
    snapshot: MarketDatasetSnapshot,
    receivedAtMillis: Long
): String {
    val clock = java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.getDefault())
    val quotePart = if (quote != null) "قیمت لحظه‌ای معتبر" else "قیمت لحظه‌ای معتبر نیست و نمایش داده نمی‌شود"
    val agePart = feed.quoteAgeSeconds?.let { " • سن اعلامی قیمت: $it ثانیه" } ?: ""
    return "داده پذیرفته شد • منبع: ${snapshot.source} • ${marketSessionLabel(feed.sessionState)} • $quotePart$agePart • آخرین دریافت: ${clock.format(java.util.Date(receivedAtMillis))}"
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); setContent {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            MaterialTheme(colorScheme=darkColorScheme()) { GoldDashboard() }
        }
    } }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable private fun GoldDashboard() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var liveXauQuote by remember { mutableStateOf<Quote?>(null) }
    var liveXauCandles by remember { mutableStateOf<List<Candle>>(emptyList()) }
    var liveXauStatus by remember { mutableStateOf("در حال آماده‌سازی اتصال دادهٔ اونس…") }
    var liveXauSession by remember { mutableStateOf(MarketSessionState.UNKNOWN) }
    var liveXauPollDelaySeconds by remember { mutableStateOf(30L) }
    // --- Connection settings (device-local only; nothing is committed to the repo or APK) ---
    val connectionPrefs = remember { context.getSharedPreferences("padra_connection_settings", Context.MODE_PRIVATE) }
    var hivaexAccessTokenDraft by remember { mutableStateOf(connectionPrefs.getString("hivaex_access_token", "") ?: "") }
    var hivaexRefreshTokenDraft by remember { mutableStateOf(connectionPrefs.getString("hivaex_refresh_token", "") ?: "") }
    var identityEndpointDraft by remember { mutableStateOf(connectionPrefs.getString("identity_endpoint", "") ?: "") }
    var gatewayEndpointDraft by remember { mutableStateOf(connectionPrefs.getString("gateway_endpoint", "") ?: "") }
    var identityDeviceKeyDraft by remember { mutableStateOf(connectionPrefs.getString("identity_device_key", "") ?: "") }
    var connectionSettingsSavedAt by remember { mutableStateOf(0L) }
    var connectionSettingsStatus by remember { mutableStateOf("تنظیمات اتصال هنوز ذخیره نشده است.") }
    // --- Live HivaEx mazaneh candles (strictly read-only bars endpoints) ---
    var liveMazanehCandles by remember { mutableStateOf<List<Candle>>(emptyList()) }
    var liveMazanehQuote by remember { mutableStateOf<Quote?>(null) }
    var liveMazanehStatus by remember { mutableStateOf("برای کندل زندهٔ مظنه، توکن نشست HivaEx را در «تنظیمات اتصال» ذخیره کن و بازار «مظنه آب‌شده» را انتخاب کن.") }
    var liveMazanehPollDelaySeconds by remember { mutableStateOf(30L) }
    // --- Three-AI coordinated analysis (local engine + OpenAI + Gemini via own gateway) ---
    var aiSignal by remember { mutableStateOf<AiConsensusSignal?>(null) }
    var aiStatus by remember { mutableStateOf("تحلیل چندمدلی هنوز اجرا نشده است.") }
    var aiRunning by remember { mutableStateOf(false) }
    var mediaAiRunning by remember { mutableStateOf(false) }
    var mediaAiStatus by remember { mutableStateOf("تحلیل هوشمند تصاویر هنوز اجرا نشده است.") }
    var mediaAiReports by remember { mutableStateOf<List<String>>(emptyList()) }
    var learningLines by remember { mutableStateOf<List<String>>(emptyList()) }
    val marketRegistry = remember { MarketDatasetRegistry() }
    val alertDeduplicator = remember { AlertDeduplicator() }
    var lastSignalReport by remember { mutableStateOf<SignalReport?>(null) }
    var lastAlertEvent by remember { mutableStateOf<AlertEvent?>(null) }
    var market by remember { mutableStateOf("اونس جهانی XAU/USD") }
    var timeframe by remember { mutableStateOf("۵ دقیقه") }
    var tab by remember { mutableStateOf("نمودار") }
    var chatDraft by remember { mutableStateOf("") }
    val chatGreeting = "سلام. من دستیار محلی PADRA هستم. می‌توانم راهنمای برنامه و خلاصهٔ گزارش CSV را ارائه کنم. اتصال گفت‌وگوی هوش مصنوعی آنلاین هنوز فعال نیست."
    val chatPreferences = remember { context.getSharedPreferences("padra_local_chat", Context.MODE_PRIVATE) }
    // --- Self-improvement ledger (user requirement 2026-12-29): every signal recorded, later
    // --- resolved against closed candles, lessons tighten the agreement gate. Read-only.
    // Storage: Room SQLite (approved decision C, §32) with a one-time import of the legacy
    // JSON snapshot; the JSON copy in prefs is kept updated as a portable export/backup, and
    // an in-memory fallback keeps the app functional if Room ever fails to open.
    val journalPrefs = remember { context.getSharedPreferences("padra_signal_journal", Context.MODE_PRIVATE) }
    val signalJournal = remember {
        val store = runCatching { RoomSignalJournalStore(context) }.getOrElse { InMemorySignalJournalStore() }
        val manager = SignalJournalManager(store, { System.currentTimeMillis() })
        if (store is RoomSignalJournalStore && store.isEmpty()) {
            manager.restoreFrom(journalPrefs.getString("journal_rows", "") ?: "")
        }
        manager
    }
    val persistJournal: () -> Unit = {
        journalPrefs.edit().putString("journal_rows", signalJournal.toJson()).apply()
    }
    val restoredChat = remember {
        runCatching {
            val raw = chatPreferences.getString("history", null)
            if (raw.isNullOrBlank()) emptyList() else {
                val array = org.json.JSONArray(raw)
                (0 until array.length()).mapNotNull { index ->
                    val item = array.optJSONObject(index) ?: return@mapNotNull null
                    val speaker = item.optString("speaker")
                    val message = item.optString("message")
                    if (speaker.isNotBlank() && message.isNotBlank()) speaker to message else null
                }.takeLast(100)
            }
        }.getOrDefault(emptyList())
    }
    var chatMessages by remember { mutableStateOf(restoredChat.ifEmpty { listOf("PADRA" to chatGreeting) }) }
    LaunchedEffect(chatMessages) {
        val history = org.json.JSONArray()
        chatMessages.takeLast(100).forEach { (speaker, message) ->
            history.put(org.json.JSONObject().put("speaker", speaker).put("message", message))
        }
        chatPreferences.edit().putString("history", history.toString()).apply()
    }
    var selectedMediaUris by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var selectedMediaTypes by remember { mutableStateOf<Map<Uri, String>>(emptyMap()) }
    var selectedAudio by remember { mutableStateOf<Uri?>(null) }
    var analysisNote by remember { mutableStateOf("") }
    var voiceTranscript by remember { mutableStateOf("") }
    var voiceStatus by remember { mutableStateOf("ورودی صوتی آماده نیست.") }
    var speechEngine by remember { mutableStateOf<TextToSpeech?>(null) }
    var previewBitmaps by remember { mutableStateOf<List<Bitmap>>(emptyList()) }
    var videoFrames by remember { mutableStateOf<List<Bitmap>>(emptyList()) }
    var mediaStatus by remember { mutableStateOf("هنوز رسانه‌ای پردازش نشده است.") }
    var requestStatus by remember { mutableStateOf("برای آماده‌سازی درخواست، عکس یا ویدئو و توضیحات را اضافه کن.") }
    var csvStatus by remember { mutableStateOf("هنوز فایل کندل تاریخی وارد نشده است.") }
    var importedCandleCount by remember { mutableIntStateOf(0) }
    var importedLatestAt by remember { mutableStateOf<Long?>(null) }
    var csvDiagnostics by remember { mutableStateOf<CandleDatasetDiagnostics?>(null) }
    var csvAnalysis by remember { mutableStateOf<HistoricalDatasetAnalysis?>(null) }
    var csvImportedCandles by remember { mutableStateOf<List<Candle>?>(null) }
    var csvDatasetsByMarket by remember { mutableStateOf<Map<String, List<Candle>>>(emptyMap()) }
    var csvCandlesConfirmedClosed by remember { mutableStateOf(false) }
    var csvMetadataEnabled by remember { mutableStateOf(false) }
    var csvSourceLabel by remember { mutableStateOf("") }
    var csvVolumeMeaning by remember { mutableStateOf("نامشخص") }
    var csvTimestampBasis by remember { mutableStateOf("نامشخص") }
    val csvPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            csvStatus = "در حال خواندن و اعتبارسنجی CSV…"
            scope.launch {
                val parsed = withContext(Dispatchers.IO) {
                    try {
                        var declaredSize = -1L
                        context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                            if (cursor.moveToFirst()) {
                                val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                                if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) declaredSize = cursor.getLong(sizeIndex)
                            }
                        }
                        if (declaredSize > 25_000_000L) {
                            null
                        } else {
                            val csv = context.contentResolver.openInputStream(uri)?.use { input ->
                                val output = java.io.ByteArrayOutputStream()
                                val buffer = ByteArray(8 * 1024)
                                var total = 0
                                while (true) {
                                    val count = input.read(buffer)
                                    if (count < 0) break
                                    total += count
                                    if (total > 25_000_000) throw IllegalArgumentException("CSV exceeds 25 MB")
                                    output.write(buffer, 0, count)
                                }
                                output.toString(Charsets.UTF_8.name())
                            }
                            csv?.let { CandleCsvParser.parse(it) }
                        }
                    } catch (_: Exception) { null }
                }
                if (parsed == null) {
                    importedCandleCount = 0
                    importedLatestAt = null
                    csvDiagnostics = null
                    csvAnalysis = null
                    csvImportedCandles = null
                    csvDatasetsByMarket = csvDatasetsByMarket - market
                    csvStatus = "خواندن فایل ناموفق بود یا حجم آن بیش از حد مجاز است."
                } else if (parsed.isSuccess) {
                    importedCandleCount = parsed.candles.size
                    importedLatestAt = parsed.candles.last().timestampMillis
                    csvDiagnostics = CandleDatasetDiagnosticsEngine.inspect(parsed.candles)
                    csvImportedCandles = parsed.candles
                    csvDatasetsByMarket = csvDatasetsByMarket + (market to parsed.candles)
                    csvStatus = if (csvCandlesConfirmedClosed) "فایل بارگذاری شد؛ گزارش با تنظیمات فعلی بازسازی می‌شود…" else "فایل بررسی شد؛ برای تحلیل، تأیید کن که تمام کندل‌های CSV بسته‌شده‌اند."

                } else {
                    importedCandleCount = 0
                    importedLatestAt = null
                    csvDiagnostics = null
                    csvAnalysis = null
                    csvImportedCandles = null
                    csvDatasetsByMarket = csvDatasetsByMarket - market
                    csvStatus = "فایل رد شد: " + parsed.errors.take(3).joinToString(" ")
                }
            }
        }
    }
    LaunchedEffect(csvImportedCandles, market, timeframe, csvCandlesConfirmedClosed, csvMetadataEnabled, csvSourceLabel, csvVolumeMeaning, csvTimestampBasis) {
        val candles = csvImportedCandles ?: return@LaunchedEffect
        if (!csvCandlesConfirmedClosed) {
            csvAnalysis = null
            csvStatus = "فایل آماده است؛ برای ساخت گزارش، بسته بودن تمام کندل‌ها را تأیید کن."
            return@LaunchedEffect
        }
        val selectedInstrument = when (market) {
            "طلای ۱۸ عیار" -> Instrument.GOLD_18K_IRAN
            "مظنه آب‌شده" -> Instrument.MELTED_GOLD_IRAN
            else -> Instrument.XAU_USD
        }
        val selectedTimeframe = when (timeframe) {
            "۱ دقیقه" -> MarketTimeframe.M1
            "۵ دقیقه" -> MarketTimeframe.M5
            "۱۰ دقیقه" -> MarketTimeframe.M10
            "۱۵ دقیقه" -> MarketTimeframe.M15
            "۳۰ دقیقه" -> MarketTimeframe.M30
            "۱ ساعت" -> MarketTimeframe.H1
            "۲ ساعت" -> MarketTimeframe.H2
            else -> MarketTimeframe.M5
        }
        val declaredUnit = when (selectedInstrument) {
            Instrument.GOLD_18K_IRAN -> PriceUnit.IRR_PER_GRAM
            Instrument.MELTED_GOLD_IRAN -> PriceUnit.IRR_PER_MITHQAL
            Instrument.XAU_USD -> PriceUnit.USD_PER_TROY_OUNCE
            Instrument.USD_IRR -> PriceUnit.IRR_PER_USD
        }
        val declaredMetadata = if (csvMetadataEnabled && csvSourceLabel.isNotBlank()) {
            HistoricalDatasetMetadata(
                instrument = selectedInstrument,
                timeframe = selectedTimeframe,
                priceUnit = declaredUnit,
                volumeMeaning = when (csvVolumeMeaning) {
                    "واحد معامله‌شده" -> DatasetVolumeMeaning.TRADED_UNITS
                    "قرارداد" -> DatasetVolumeMeaning.CONTRACTS
                    "تعداد تیک" -> DatasetVolumeMeaning.TICK_COUNT
                    else -> DatasetVolumeMeaning.UNKNOWN
                },
                timestampBasis = when (csvTimestampBasis) {
                    "UTC" -> DatasetTimestampBasis.UTC
                    "دارای آفست صریح" -> DatasetTimestampBasis.EXPLICIT_OFFSET
                    "زمان محلی بازار" -> DatasetTimestampBasis.EXCHANGE_LOCAL
                    else -> DatasetTimestampBasis.UNKNOWN
                },
                sourceLabel = csvSourceLabel.trim()
            )
        } else null
        csvStatus = "در حال بازسازی گزارش با نماد، تایم‌فریم و فرادادهٔ فعلی…"
        csvAnalysis = withContext(Dispatchers.Default) {
            HistoricalCsvAnalysisPipeline.analyze(
                candles = candles,
                instrument = selectedInstrument,
                timeframe = selectedTimeframe,
                generatedAtMillis = System.currentTimeMillis(),
                allCandlesConfirmedClosed = true,
                metadata = declaredMetadata
            )
        }
        csvStatus = if (csvAnalysis != null) {
            "گزارش تاریخی محلی با تنظیمات فعلی بازسازی شد؛ داده زنده نیست و فراداده فقط اعلام کاربر است."
        } else {
            "گزارش ساخته نشد؛ سازگاری نماد، تایم‌فریم، واحد قیمت و کیفیت داده را بررسی کن."
        }
    }

    LaunchedEffect(market, timeframe) {
        if (market != "اونس جهانی XAU/USD") {
            liveXauStatus = "برای مظنه، نمودار زندهٔ HivaEx در پنل پایین نمایش داده می‌شود."
            return@LaunchedEffect
        }
        val providerTimeframe = when (timeframe) {
            "۱ دقیقه" -> MarketTimeframe.M1
            "۵ دقیقه" -> MarketTimeframe.M5
            "۱۰ دقیقه" -> MarketTimeframe.M10
            "۱۵ دقیقه" -> MarketTimeframe.M15
            "۳۰ دقیقه" -> MarketTimeframe.M30
            "۱ ساعت" -> MarketTimeframe.H1
            "۲ ساعت" -> MarketTimeframe.H2
            else -> null
        }
        if (providerTimeframe == null) {
            liveXauStatus = "این تایم‌فریم در منبع فعلی اونس پشتیبانی نمی‌شود؛ ۱، ۵، ۱۰، ۱۵، ۳۰ دقیقه یا ۱ و ۲ ساعت را انتخاب کن."
            liveXauCandles = emptyList()
            return@LaunchedEffect
        }
        val repository = BiquoteXauUsdRestAdapter()
        val datasetKey = MarketDatasetKey(Instrument.XAU_USD, providerTimeframe)
        val successDelayMillis = 30_000L
        val closedMarketDelayMillis = 120_000L
        val backoffCeilingMillis = 480_000L
        var pollDelayMillis = successDelayMillis
        while (true) {
            liveXauStatus = "در حال دریافت قیمت و کندل‌های بسته‌شدهٔ XAU/USD…"
            try {
                val quote = repository.latestQuote(Instrument.XAU_USD)
                val candles = repository.candles(Instrument.XAU_USD, providerTimeframe, 180)
                val feed = repository.lastQuoteFeedContext
                liveXauSession = feed.sessionState
                if (candles.isNotEmpty()) {
                    val receivedAt = System.currentTimeMillis()
                    val write = marketRegistry.replace(
                        key = datasetKey,
                        candles = candles,
                        source = quote?.source ?: "biquote",
                        observedAtMillis = candles.last().timestampMillis,
                        receivedAtMillis = receivedAt,
                        nowMillis = receivedAt,
                        allCandlesClosed = true
                    )
                    if (write.accepted && write.snapshot != null) {
                        val newlyResolved = signalJournal.resolveWith(write.snapshot.candles, datasetKey.instrument.name)
                        if (newlyResolved.isNotEmpty()) persistJournal()
                        liveXauQuote = quote
                        liveXauCandles = write.snapshot.candles
                        pollDelayMillis =
                            if (feed.sessionState == MarketSessionState.CLOSED) closedMarketDelayMillis
                            else successDelayMillis
                        liveXauStatus = liveXauAcceptedStatus(quote, feed, write.snapshot, receivedAt)
                    } else {
                        liveXauQuote = null
                        pollDelayMillis = minOf(pollDelayMillis * 2, backoffCeilingMillis)
                        liveXauStatus = "پاسخ منبع اعتبارسنجی نشد (${write.status.name})؛ آخرین دادهٔ پذیرفته‌شده حفظ می‌شود و کهنه بودن آن در وضعیت داده مشخص است."
                    }
                } else {
                    liveXauQuote = null
                    pollDelayMillis = minOf(pollDelayMillis * 2, backoffCeilingMillis)
                    liveXauStatus = "منبع پاسخ داد اما کندل بسته‌شدهٔ معتبر برنگرداند؛ آخرین دادهٔ پذیرفته‌شده حفظ می‌شود."
                }
            } catch (error: Exception) {
                liveXauQuote = null
                liveXauSession = MarketSessionState.UNKNOWN
                pollDelayMillis = minOf(pollDelayMillis * 2, backoffCeilingMillis)
                liveXauStatus = "اتصال اونس ناموفق بود؛ آخرین دادهٔ پذیرفته‌شده حفظ می‌شود و در وضعیت داده به‌صورت کهنه برچسب می‌خورد: ${error.message ?: "خطای شبکه"}"
            }
            liveXauPollDelaySeconds = pollDelayMillis / 1_000L
            kotlinx.coroutines.delay(pollDelayMillis)
        }
    }

    // Live HivaEx mazaneh feed: strictly read-only bars polling with the user's own
    // session token (never any order/portfolio/trading endpoint — standing rule §20.2).
    val hivaexTokenConfigured = (connectionPrefs.getString("hivaex_access_token", "") ?: "").isNotBlank() || (connectionPrefs.getString("hivaex_refresh_token", "") ?: "").isNotBlank()
    LaunchedEffect(hivaexTokenConfigured, connectionSettingsSavedAt, market, timeframe) {
        if (!hivaexTokenConfigured) return@LaunchedEffect
        if (market != "مظنه آب‌شده") return@LaunchedEffect
        // Restore the access session from a saved refresh token after app restart.
        // The existing HivaEx read-only candle adapter and polling remain unchanged.
        val currentAccessToken = (connectionPrefs.getString("hivaex_access_token", "") ?: "").trim()
        if (currentAccessToken.isBlank()) {
            val refreshToken = (connectionPrefs.getString("hivaex_refresh_token", "") ?: "").trim()
            val renewed = withContext(Dispatchers.IO) { refreshHivaexSession(refreshToken) }
            if (renewed == null) {
                liveMazanehStatus = "نشست HivaEx ذخیره‌شده قابل تازه‌سازی نیست؛ توکن نشست را در تنظیمات اتصال دوباره ذخیره کن."
                return@LaunchedEffect
            }
            connectionPrefs.edit().putString("hivaex_access_token", renewed.first).putString("hivaex_refresh_token", renewed.second).apply()
        }
        val providerTimeframe = when (timeframe) {
            "۱ دقیقه" -> MarketTimeframe.M1
            "۵ دقیقه" -> MarketTimeframe.M5
            "۱۰ دقیقه" -> MarketTimeframe.M10
            "۱۵ دقیقه" -> MarketTimeframe.M15
            "۳۰ دقیقه" -> MarketTimeframe.M30
            "۱ ساعت" -> MarketTimeframe.H1
            "۲ ساعت" -> MarketTimeframe.H2
            else -> null
        }
        if (providerTimeframe == null) {
            liveMazanehStatus = "این تایم‌فریم برای مظنه پشتیبانی نمی‌شود؛ ۱ تا ۳۰ دقیقه یا ۱ و ۲ ساعت را انتخاب کن."
            return@LaunchedEffect
        }
        val adapter = HivaExMazanehRestAdapter(
            accessTokenProvider = { connectionPrefs.getString("hivaex_access_token", null) },
            onSessionExpired = {
                val renewed = refreshHivaexSession(connectionPrefs.getString("hivaex_refresh_token", "") ?: "")
                if (renewed != null) {
                    connectionPrefs.edit()
                        .putString("hivaex_access_token", renewed.first)
                        .putString("hivaex_refresh_token", renewed.second)
                        .apply()
                    renewed.first
                } else null
            }
        )
        val datasetKey = MarketDatasetKey(Instrument.MELTED_GOLD_IRAN, providerTimeframe)
        val successDelayMillis = 30_000L
        var pollDelayMillis = successDelayMillis
        while (true) {
            liveMazanehStatus = "در حال دریافت کندل‌های بسته‌شدهٔ مظنه از HivaEx (فقط‌خواندنی)…"
            try {
                val quote = adapter.latestQuote(Instrument.MELTED_GOLD_IRAN)
                val candles = adapter.candles(Instrument.MELTED_GOLD_IRAN, providerTimeframe, 180)
                if (candles.isNotEmpty()) {
                    val receivedAt = System.currentTimeMillis()
                    val write = marketRegistry.replace(
                        key = datasetKey,
                        candles = candles,
                        source = "hivaex",
                        observedAtMillis = candles.last().timestampMillis,
                        receivedAtMillis = receivedAt,
                        nowMillis = receivedAt,
                        allCandlesClosed = true
                    )
                    if (write.accepted && write.snapshot != null) {
                        val newlyResolved = signalJournal.resolveWith(write.snapshot.candles, datasetKey.instrument.name)
                        if (newlyResolved.isNotEmpty()) persistJournal()
                        liveMazanehQuote = quote
                        liveMazanehCandles = write.snapshot.candles
                        pollDelayMillis = successDelayMillis
                        liveMazanehStatus = "کندل زندهٔ مظنه از HivaEx دریافت شد: " + write.snapshot.candles.size +
                            " کندل بستهٔ " + providerTimeframe.displayName + " • آخرین قیمت: " +
                            (quote?.value?.let { "%.0f تومان/گرم".format(it) } ?: "—") +
                            " • دریافت بعدی هر " + (pollDelayMillis / 1_000L) + " ثانیه"
                    } else {
                        pollDelayMillis = minOf(pollDelayMillis * 2, 480_000L)
                        liveMazanehStatus = "پاسخ HivaEx اعتبارسنجی نشد (" + write.status.name + ")؛ آخرین دادهٔ معتبر حفظ می‌شود."
                    }
                } else {
                    pollDelayMillis = minOf(pollDelayMillis * 2, 480_000L)
                    liveMazanehStatus = "HivaEx پاسخ داد اما کندل بستهٔ معتبر برنگرداند؛ آخرین دادهٔ معتبر حفظ می‌شود."
                }
            } catch (error: HivaExAuthException) {
                pollDelayMillis = minOf(pollDelayMillis * 2, 480_000L)
                liveMazanehStatus = "نشست HivaEx منقضی یا نامعتبر است و تازه‌سازی هم ناموفق بود؛ توکن‌های تازه را از Kiwi DevTools در «تنظیمات اتصال» ذخیره کن."
            } catch (error: IllegalStateException) {
                pollDelayMillis = minOf(pollDelayMillis * 2, 480_000L)
                liveMazanehStatus = "توکن نشست HivaEx تنظیم نشده است؛ «تنظیمات اتصال» را کامل کن. (${error.message ?: ""})"
            } catch (error: Exception) {
                pollDelayMillis = minOf(pollDelayMillis * 2, 480_000L)
                liveMazanehStatus = "دریافت مظنه ناموفق بود؛ تلاش بعدی با فاصلهٔ بیشتر: ${error.message ?: "خطای شبکه"}"
            }
            liveMazanehPollDelaySeconds = pollDelayMillis / 1_000L
            kotlinx.coroutines.delay(pollDelayMillis)
        }
    }

    val mediaPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) {
            val chosen = uris.take(12)
            selectedMediaUris = chosen
            selectedMediaTypes = chosen.associateWith { uri ->
                val mime = context.contentResolver.getType(uri).orEmpty().lowercase()
                if (mime.startsWith("image/")) "تصویر" else if (mime.startsWith("video/")) "ویدئو" else "نامشخص"
            }
        }
    }
    val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri -> if (uri != null) selectedAudio = uri }
    val speechLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull().orEmpty()
            if (spoken.isNotBlank()) {
                voiceTranscript = spoken
                if (tab == "مکالمه") chatDraft = listOf(chatDraft, spoken).filter { it.isNotBlank() }.joinToString(" ") else analysisNote = listOf(analysisNote, spoken).filter { it.isNotBlank() }.joinToString("\n")
                voiceStatus = if (tab == "مکالمه") "گفتار به متن تبدیل شد؛ متن را بررسی و ارسال کن." else "گفتار به متن تبدیل شد؛ متن به توضیحات درخواست افزوده شد."
            } else voiceStatus = "متنی از گفتار دریافت نشد."
        } else voiceStatus = "ورودی صوتی لغو شد یا سرویس تشخیص گفتار در دسترس نبود."
    }
    val microphonePermission = rememberLauncherForActivityResult(RequestPermission()) { granted ->
        if (granted) {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "fa-IR")
                putExtra(RecognizerIntent.EXTRA_PROMPT, "توضیحات تحلیل را بیان کن")
            }
            try { speechLauncher.launch(intent) } catch (_: Exception) {
                voiceStatus = "سرویس تشخیص گفتار روی این دستگاه نصب یا فعال نیست."
            }
        } else voiceStatus = "برای ضبط گفتار، مجوز میکروفون لازم است."
    }
    DisposableEffect(context) {
        val engine = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) speechEngine?.language = Locale("fa", "IR")
        }
        speechEngine = engine
        onDispose {
            engine.stop()
            engine.shutdown()
            speechEngine = null
        }
    }
    
    LaunchedEffect(selectedMediaUris, selectedMediaTypes) {
        val uris = selectedMediaUris
        if (uris.isNotEmpty()) {
            mediaStatus = "در حال آماده‌سازی رسانه‌ها…"
            val result = withContext(Dispatchers.IO) {
                val images = mutableListOf<Bitmap>()
                val frames = mutableListOf<Bitmap>()
                uris.forEach { uri ->
                    try {
                        when (selectedMediaTypes[uri]) {
                        "تصویر" -> decodePreviewBitmap(context, uri)?.let(images::add)
                        "ویدئو" -> if (frames.size < 48) {
                            val retriever = MediaMetadataRetriever()
                            try {
                                retriever.setDataSource(context, uri)
                                val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                                val count = if (duration > 0) minOf(6, 48 - frames.size) else 0
                                (0 until count).forEach { i ->
                                    val timeUs = (duration * 1000L) * (i + 1) / (count + 1)
                                    retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)?.let(frames::add)
                                }
                            } finally { retriever.release() }
                        }
                        else -> Unit
                        }
                    } catch (_: Exception) { }
                }
                Pair(images, frames)
            }
            previewBitmaps = result.first
            videoFrames = result.second
            mediaStatus = when {
                previewBitmaps.isNotEmpty() || videoFrames.isNotEmpty() ->
                    previewBitmaps.size.toString() + " تصویر و " + videoFrames.size.toString() + " فریم ویدئویی آماده شد."
                else -> "خواندن رسانه ناموفق بود یا قالب آن پشتیبانی نمی‌شود."
            }
        }
    }

    val chartCandles = when {
        market == "اونس جهانی XAU/USD" -> liveXauCandles
        market == "مظنه آب‌شده" && liveMazanehCandles.isNotEmpty() -> liveMazanehCandles
        csvImportedCandles != null -> csvImportedCandles!!
        else -> demoCandles
    }
    val chartIndicators = IndicatorEngine.analyze(chartCandles)
    val chartAdvancedIndicators = com.goldai.analyst.analysis.AdvancedIndicatorEngine.analyze(chartCandles)
    val last = chartCandles.lastOrNull()?.close ?: demoCloses.last()
    val selectedAnalysisTimeframe = when (timeframe) {
        "۱ دقیقه" -> MarketTimeframe.M1
        "۵ دقیقه" -> MarketTimeframe.M5
        "۱۰ دقیقه" -> MarketTimeframe.M10
        "۱۵ دقیقه" -> MarketTimeframe.M15
        "۳۰ دقیقه" -> MarketTimeframe.M30
        "۱ ساعت" -> MarketTimeframe.H1
        "۲ ساعت" -> MarketTimeframe.H2
        else -> MarketTimeframe.M5
    }
    val analysisCandles = when {
        market == "اونس جهانی XAU/USD" && liveXauCandles.isNotEmpty() -> liveXauCandles
        market == "مظنه آب‌شده" && liveMazanehCandles.isNotEmpty() -> liveMazanehCandles
        csvCandlesConfirmedClosed && !csvImportedCandles.isNullOrEmpty() -> csvImportedCandles!!
        else -> emptyList()
    }
    val analysisDataAsOf = analysisCandles.lastOrNull()?.timestampMillis
    val offlineAnalysis = if (analysisCandles.isNotEmpty() && analysisDataAsOf != null) {
        OfflineTechnicalAnalysisEngine.analyze(
            closedCandles = analysisCandles,
            timeframe = selectedAnalysisTimeframe,
            nowMillis = System.currentTimeMillis(),
            dataAsOfMillis = analysisDataAsOf,
            maxDataAgeMillis = maxOf(
                OfflineTechnicalAnalysisEngine.DEFAULT_MAX_DATA_AGE_MILLIS,
                selectedAnalysisTimeframe.durationMillis * 2
            )
        )
    } else null
    // The simultaneous mazaneh panel must always analyze its own HivaEx candles,
    // independently of the market selected in the primary dashboard.
    val mazanehAnalysisDataAsOf = liveMazanehCandles.lastOrNull()?.timestampMillis
    val mazanehOfflineAnalysis = if (liveMazanehCandles.isNotEmpty() && mazanehAnalysisDataAsOf != null) {
        OfflineTechnicalAnalysisEngine.analyze(
            closedCandles = liveMazanehCandles,
            timeframe = selectedAnalysisTimeframe,
            nowMillis = System.currentTimeMillis(),
            dataAsOfMillis = mazanehAnalysisDataAsOf,
            maxDataAgeMillis = maxOf(
                OfflineTechnicalAnalysisEngine.DEFAULT_MAX_DATA_AGE_MILLIS,
                selectedAnalysisTimeframe.durationMillis * 2
            )
        )
    } else null
    val liveDataQuality = if (analysisCandles.isNotEmpty()) {
        MarketDataQualityGate.evaluate(
            candles = analysisCandles,
            timeframe = selectedAnalysisTimeframe,
            nowMillis = System.currentTimeMillis(),
            minimumCandles = OfflineTechnicalAnalysisEngine.MIN_CANDLES,
            maxLatestCandleAgeMillis = maxOf(
                OfflineTechnicalAnalysisEngine.DEFAULT_MAX_DATA_AGE_MILLIS,
                selectedAnalysisTimeframe.durationMillis * 2
            )
        )
    } else null
    LaunchedEffect(analysisCandles, market, selectedAnalysisTimeframe) {
        val selectedInstrument = when (market) {
            "طلای ۱۸ عیار" -> Instrument.GOLD_18K_IRAN
            "مظنه آب‌شده" -> Instrument.MELTED_GOLD_IRAN
            else -> Instrument.XAU_USD
        }
        val datasetSource = when {
            analysisCandles.isEmpty() -> "—"
            market == "اونس جهانی XAU/USD" && liveXauCandles.isNotEmpty() -> liveXauQuote?.source ?: "Biquote"
            market == "مظنه آب‌شده" && liveMazanehCandles.isNotEmpty() -> "HivaEx (فقط‌خواندنی)"
            else -> "CSV محلی"
        }
        val report = SignalReportFactory.build(
            instrument = selectedInstrument,
            timeframe = selectedAnalysisTimeframe,
            analysis = offlineAnalysis,
            quality = liveDataQuality,
            datasetSource = datasetSource,
            datasetObservedAtMillis = analysisDataAsOf,
            nowMillis = System.currentTimeMillis()
        )
        lastSignalReport = report
        lastAlertEvent = alertDeduplicator.evaluate(report, System.currentTimeMillis())
    }

    // Manual trigger for the coordinated three-source analysis. Runs only on closed
    // candles, sends data ONLY to the user's own gateway, never to any broker.
    val aiInstrument = when (market) {
        "طلای ۱۸ عیار" -> Instrument.GOLD_18K_IRAN
        "مظنه آب‌شده" -> Instrument.MELTED_GOLD_IRAN
        else -> Instrument.XAU_USD
    }
    val runAiAnalysis: () -> Unit = {
        if (!aiRunning) {
            val gatewayUrl = (connectionPrefs.getString("gateway_endpoint", "") ?: "").trim()
            val identityUrl = (connectionPrefs.getString("identity_endpoint", "") ?: "").trim()
            val deviceKey = (connectionPrefs.getString("identity_device_key", "") ?: "").trim()
            val candles = analysisCandles
            val instrument = aiInstrument
            val timeframeForRun = selectedAnalysisTimeframe
            val localResult = offlineAnalysis
            val sourceLabel = when {
                market == "اونس جهانی XAU/USD" && liveXauCandles.isNotEmpty() -> liveXauQuote?.source ?: "Biquote"
                market == "مظنه آب‌شده" && liveMazanehCandles.isNotEmpty() -> "HivaEx (فقط‌خواندنی)"
                else -> "CSV محلی"
            }
            when {
                gatewayUrl.isBlank() || identityUrl.isBlank() || deviceKey.isBlank() ->
                    aiStatus = "برای تحلیل چندمدلی، نشانی سرویس نشست، نشانی درگاه و کلید دستگاه را در «تنظیمات اتصال» ذخیره کن."
                candles.size < 50 ->
                    aiStatus = "حداقل ۵۰ کندل بسته‌شده لازم است؛ دادهٔ زندهٔ مظنه/اونس یا CSV تأییدشده را آماده کن."
                timeframeForRun !in listOf(MarketTimeframe.M1, MarketTimeframe.M5, MarketTimeframe.M10, MarketTimeframe.M15, MarketTimeframe.M30, MarketTimeframe.H1, MarketTimeframe.H2) ->
                    aiStatus = "این تایم‌فریم در درگاه تحلیل پشتیبانی نمی‌شود."
                else -> {
                    aiRunning = true
                    aiStatus = "در حال اجرای تحلیل هماهنگ سه‌منبعی (موتور محلی + OpenAI + Gemini)…"
                    scope.launch {
                        val outcome: Result<Pair<AiConsensusSignal, AiResearchRun>> = withContext(Dispatchers.IO) {
                            runCatching {
                                val session = IdentitySessionClient(identityUrl, { deviceKey })
                                    .fetchSessionToken(System.currentTimeMillis())
                                when (session) {
                                    is GatewaySessionResult.Failure ->
                                        throw IllegalStateException(session.message)
                                    is GatewaySessionResult.Success -> {
                                        val built = AiResearchRequestFactory.build(
                                            closedCandles = candles,
                                            timeframe = timeframeForRun,
                                            instrument = instrument,
                                            source = sourceLabel,
                                            nowMillis = System.currentTimeMillis()
                                        ) ?: throw IllegalStateException(
                                            "دادهٔ ورودی قرارداد درگاه را برآورده نمی‌کند (تعداد/ترتیب کندل یا اندیکاتورها)."
                                        )
                                        val coordinator = AiResearchCoordinator(
                                            PadraAiGatewayClient(gatewayUrl, { session.token.accessToken })
                                        )
                                        val run = coordinator.analyze(built.input, built.request, System.currentTimeMillis())
                                        val signal = AiSignalIntegrator.integrate(
                                            instrument = instrument,
                                            timeframe = timeframeForRun,
                                            local = localResult,
                                            consensus = run.consensus,
                                            providerResponses = run.providerResponses,
                                            providerFailures = run.providerFailures,
                                            nowMillis = System.currentTimeMillis()
                                        )
                                        signal to run
                                    }
                                }
                            }
                        }
                        aiRunning = false
                        outcome.fold(
                            onSuccess = { (signal, run) ->
                                if (run.failure != null) {
                                    aiStatus = "اجرای درگاه ناموفق بود: ${run.failure}"
                                } else {
                                    aiSignal = signal
                                    // Record the live-candle consensus signal in the self-improvement ledger.
                                    val journalEntry = SignalJournalEntry(
                                        journalId = "",
                                        source = SignalJournalContracts.JournalSource.LIVE_CANDLES,
                                        instrument = instrument.name,
                                        timeframe = timeframeForRun.name,
                                        createdAtMillis = signal.generatedAtMillis,
                                        direction = when (signal.direction) {
                                            com.goldai.analyst.analysis.AnalysisDirection.BUY -> SignalJournalContracts.JournalDirection.BUY
                                            com.goldai.analyst.analysis.AnalysisDirection.SELL -> SignalJournalContracts.JournalDirection.SELL
                                            com.goldai.analyst.analysis.AnalysisDirection.WAIT -> SignalJournalContracts.JournalDirection.WAIT
                                            com.goldai.analyst.analysis.AnalysisDirection.UNAVAILABLE -> SignalJournalContracts.JournalDirection.UNAVAILABLE
                                        },
                                        strategyLabel = "اجماع چندمنبعی چارت زنده",
                                        referencePrice = signal.referencePrice,
                                        stopLoss = signal.stopLoss,
                                        takeProfit1 = signal.takeProfits.getOrNull(0),
                                        takeProfit2 = signal.takeProfits.getOrNull(1),
                                        riskRewardRatio = signal.referencePrice?.let { ref ->
                                            signal.stopLoss?.let { sl -> signal.takeProfits.firstOrNull()?.let { tp1 ->
                                                val risk = if (signal.direction == com.goldai.analyst.analysis.AnalysisDirection.SELL) sl - ref else ref - sl
                                                val reward = if (signal.direction == com.goldai.analyst.analysis.AnalysisDirection.SELL) ref - tp1 else tp1 - ref
                                                if (risk > 0) reward / risk else null
                                            } }
                                        },
                                        providers = signal.acceptedProviders.map { it.name },
                                        providerSummary = signal.votes.joinToString(" • ") { v ->
                                            AiSignalIntegrator.providerLabel(v.provider) + ": " + AiSignalIntegrator.biasLabel(v.bias)
                                        },
                                        evidence = listOf(signal.rationale),
                                        abstentionReasons = signal.abstentionReasons,
                                        conflictingEvidence = signal.conflictingEvidence
                                    )
                                    if (signalJournal.record(journalEntry) != null) persistJournal()
                                    aiStatus = if (signal.isValid)
                                        "تحلیل چندمدلی اجرا شد؛ سیگنال نسخه‌دار زیر به‌روزرسانی شد."
                                    else
                                        "خروجی اعتبارسنجی قرارداد را رد کرد: " + signal.validationErrors().joinToString(" ")
                                }
                            },
                            onFailure = { error ->
                                aiStatus = "تحلیل چندمدلی ناموفق بود: ${error.message ?: "خطای ناشناخته"}"
                            }
                        )
                    }
                }
            }
        }
    }
    // --- Smart image analysis: screenshots of charts go to the user's own gateway, read-only. ---
    val runMediaAnalysis: (List<Bitmap>, String, String) -> Unit = { sources, unitNoun, emptyMessage ->
        if (!mediaAiRunning) {
            val gatewayUrl = (connectionPrefs.getString("gateway_endpoint", "") ?: "").trim()
            val identityUrl = (connectionPrefs.getString("identity_endpoint", "") ?: "").trim()
            val deviceKey = (connectionPrefs.getString("identity_device_key", "") ?: "").trim()
            val instrumentCode = ImagePayloadPreparer.instrumentCode(market)
            val timeframeCode = ImagePayloadPreparer.timeframeCode(timeframe)
            val note = analysisNote.trim().takeIf { it.isNotBlank() }?.take(1_000)
            when {
                gatewayUrl.isBlank() || identityUrl.isBlank() || deviceKey.isBlank() ->
                    mediaAiStatus = "برای تحلیل هوشمند، نشانی سرویس نشست، نشانی درگاه و کلید دستگاه را در «تنظیمات اتصال» ذخیره کن."
                sources.isEmpty() -> mediaAiStatus = emptyMessage
                else -> {
                    mediaAiRunning = true
                    mediaAiReports = emptyList()
                    val sendCount = sources.size.coerceAtMost(ImagePayloadPreparer.MAX_IMAGES_PER_RUN)
                    mediaAiStatus = "در حال ارسال " + sendCount + " " + unitNoun + " به درگاه تحلیل…"
                    scope.launch {
                        val report: List<String> = withContext(Dispatchers.IO) {
                            val out = mutableListOf<String>()
                            val collectedUnits = mutableListOf<List<JSONObject>>()
                            runCatching {
                                val session = IdentitySessionClient(identityUrl, { deviceKey })
                                    .fetchSessionToken(System.currentTimeMillis())
                                val token = when (session) {
                                    is GatewaySessionResult.Success -> session.token.accessToken
                                    is GatewaySessionResult.Failure -> throw IllegalStateException(session.message)
                                }
                                val client = PadraImageAnalysisGatewayClient(gatewayUrl, { token })
                                sources.take(ImagePayloadPreparer.MAX_IMAGES_PER_RUN).forEachIndexed { index, bitmap ->
                                    out.add(unitNoun + " " + (index + 1) + ":")
                                    val encoded = ImagePayloadPreparer.encodeToFit(encoder = { quality ->
                                        val bos = java.io.ByteArrayOutputStream()
                                        if (bitmap.compress(Bitmap.CompressFormat.JPEG, quality, bos)) bos.toByteArray() else ByteArray(0)
                                    })
                                    if (encoded == null) {
                                        out.add("ارسال انجام نشد: حتی با کمترین کیفیت داخل سقف ۲ مگابایت جا نشد.")
                                        return@forEachIndexed
                                    }
                                    val input = PadraImageInput(
                                        bytes = encoded,
                                        mimeType = "image/jpeg",
                                        instrument = instrumentCode,
                                        timeframe = timeframeCode,
                                        note = note
                                    )
                                    val validation = input.validationError()
                                    if (validation != null) {
                                        out.add("ارسال انجام نشد: " + validation)
                                    } else when (val result = client.analyze(input)) {
                                        is PadraImageGatewayResult.Failure ->
                                            out.add("خطا: " + result.message)
                                        is PadraImageGatewayResult.Success -> {
                                            val unitAssessments = result.response.providers.mapNotNull { it.assessment }
                                            result.response.providers.forEach { provider ->
                                                out.addAll(
                                                    PadraImageAssessmentFormatter.format(
                                                        provider = provider.provider,
                                                        modelVersion = provider.modelVersion,
                                                        error = provider.error,
                                                        assessment = provider.assessment
                                                    )
                                                )
                                            }
                                            if (result.response.note.isNotBlank()) out.add("یادداشت درگاه: " + result.response.note)
                                            if (unitAssessments.isNotEmpty()) collectedUnits.add(unitAssessments)
                                            else out.add("ارزیابی معتبری از این " + unitNoun + " دریافت نشد؛ از جمع‌بندی سیگنال کنار گذاشته شد.")
                                        }
                                    }
                                }
                                if (collectedUnits.isNotEmpty()) {
                                    val units = collectedUnits.map { MediaSignalSynthesizer.synthesizeUnit(it) }
                                    val signal = MediaSignalSynthesizer.aggregate(units, signalJournal.currentAgreementFloor())
                                    // Record the media signal in the self-improvement ledger (photo/video source).
                                    val journalEntry = SignalJournalEntry(
                                        journalId = "",
                                        source = if (unitNoun == "فریم") SignalJournalContracts.JournalSource.MEDIA_VIDEO
                                        else SignalJournalContracts.JournalSource.MEDIA_IMAGE,
                                        instrument = instrumentCode,
                                        timeframe = timeframeCode,
                                        createdAtMillis = System.currentTimeMillis(),
                                        direction = when (signal.direction) {
                                            MediaSignalSynthesizer.MediaSignalDirection.BUY -> SignalJournalContracts.JournalDirection.BUY
                                            MediaSignalSynthesizer.MediaSignalDirection.SELL -> SignalJournalContracts.JournalDirection.SELL
                                            MediaSignalSynthesizer.MediaSignalDirection.WAIT -> SignalJournalContracts.JournalDirection.WAIT
                                            MediaSignalSynthesizer.MediaSignalDirection.UNAVAILABLE -> SignalJournalContracts.JournalDirection.UNAVAILABLE
                                        },
                                        strategyLabel = signal.strategyLabel,
                                        referencePrice = signal.referencePrice,
                                        stopLoss = signal.stopLoss,
                                        takeProfit1 = signal.takeProfit1,
                                        takeProfit2 = signal.takeProfit2,
                                        riskRewardRatio = signal.riskRewardRatio,
                                        providerSummary = signal.agreementSummary,
                                        evidence = signal.evidence,
                                        abstentionReasons = signal.abstentionReasons,
                                        conflictingEvidence = signal.conflictingEvidence
                                    )
                                    signalJournal.record(journalEntry)?.let { persistJournal() }
                                    out.addAll(0, PadraImageAssessmentFormatter.formatSignalBlock(signal, instrumentCode))
                                }
                            }.onFailure { error ->
                                out.add("تحلیل ناموفق بود: " + (error.message ?: "خطای ناشناخته"))
                            }
                            out
                        }
                        mediaAiRunning = false
                        mediaAiReports = report
                        mediaAiStatus = if (report.isEmpty())
                            "پاسخی از درگاه دریافت نشد."
                        else
                            "تحلیل کامل شد؛ سیگنال اطلاع‌رسانی آموزشی با حد سود/ضرر برآوردی در بالای گزارش است."
                    }
                }
            }
        }
    }
    val runImageAnalysis: () -> Unit = { runMediaAnalysis(previewBitmaps, "تصویر", "ابتدا عکس نمودار را انتخاب کن تا برای تحلیل ارسال شود.") }
    val runVideoAnalysis: () -> Unit = { runMediaAnalysis(videoFrames, "فریم", "ابتدا ویدئو انتخاب کن تا فریم‌های آن استخراج شود.") }
    Scaffold(
        topBar={CenterAlignedTopAppBar(title={Text("Padra Gold AI Analyst",fontWeight=FontWeight.Bold)})},
        bottomBar={NavigationBar { listOf("نمودار","تحلیل","مکالمه","درباره").forEach { item ->
            NavigationBarItem(selected=tab==item,onClick={tab=item},icon={Text(when(item){"نمودار"->"⌁";"تحلیل"->"◎";"مکالمه"->"◉";else->"ⓘ"})},label={Text(item)})
        } }}
    ) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding).padding(horizontal=16.dp),verticalArrangement=Arrangement.spacedBy(12.dp),contentPadding=PaddingValues(top=12.dp,bottom=20.dp)) {
            item { Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) { Image(painter=painterResource(id=com.goldai.analyst.R.drawable.ic_padra_lion),contentDescription="نشان شیر طلایی PADRA",modifier=Modifier.size(76.dp)); Column { Text("PADRA",fontSize=21.sp,fontWeight=FontWeight.Black); Text("Gold AI Analyst",fontSize=14.sp,fontWeight=FontWeight.SemiBold); Text(if (market == "اونس جهانی XAU/USD" && liveXauCandles.isNotEmpty()) "دادهٔ اونس از منبع بیرونی • نمایش فقط‌خواندنی" else "نسخهٔ آزمایشی • دادهٔ نمایشی تا زمان دریافت منبع معتبر",color=MaterialTheme.colorScheme.tertiary,fontSize=11.sp) } } }
            item { Card { Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement=Arrangement.spacedBy(10.dp)) {
                Text("ارسال نمودار برای تحلیل", fontWeight=FontWeight.Bold)
                Text("عکس نمودار یا ویدئوی حرکت قیمت را از گالری انتخاب کن.", fontSize=12.sp, color=MaterialTheme.colorScheme.secondary)
                Row(Modifier.fillMaxWidth(), horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    Button(onClick={mediaPicker.launch(arrayOf("image/*", "video/*"))}, modifier=Modifier.weight(1f)) { Text("انتخاب عکس و ویدئو") }
                }
                OutlinedButton(onClick={audioPicker.launch("audio/*")}, modifier=Modifier.fillMaxWidth()) { Text("افزودن توضیح صوتی") }
                OutlinedButton(onClick={microphonePermission.launch(android.Manifest.permission.RECORD_AUDIO)}, modifier=Modifier.fillMaxWidth()) { Text("🎙️ بیان توضیحات با صدا") }
                if (voiceTranscript.isNotBlank()) {
                    Text("متن تشخیص‌داده‌شده: " + voiceTranscript, fontSize=12.sp, color=MaterialTheme.colorScheme.primary)
                    OutlinedButton(onClick={
                        val engine = speechEngine
                        if (engine != null) {
                            engine.language = Locale("fa", "IR")
                            engine.speak(voiceTranscript, TextToSpeech.QUEUE_FLUSH, null, "padra-voice-preview")
                            voiceStatus = "درخواست خواندن متن به موتور گفتار دستگاه ارسال شد."
                        } else voiceStatus = "موتور گفتار دستگاه آماده نیست."
                    }, modifier=Modifier.fillMaxWidth()) { Text("🔊 خواندن متن با صدای دستگاه") }
                }
                Text(voiceStatus, fontSize=11.sp, color=MaterialTheme.colorScheme.secondary)
                OutlinedTextField(value=analysisNote,onValueChange={analysisNote=it},modifier=Modifier.fillMaxWidth(),label={Text("توضیح متنی (اختیاری)")},placeholder={Text("مثلاً نماد، تایم‌فریم و چیزی که می‌خواهی بررسی شود…")},minLines=2)
                if (selectedAudio != null) Text("توضیح صوتی انتخاب شد", color=MaterialTheme.colorScheme.primary, fontSize=12.sp)
                if (selectedMediaUris.isNotEmpty()) {
                    val imageCount = selectedMediaTypes.values.count { it == "تصویر" }
                    val videoCount = selectedMediaTypes.values.count { it == "ویدئو" }
                    Text(selectedMediaUris.size.toString() + " فایل انتخاب شد: " + imageCount + " تصویر، " + videoCount + " ویدئو", color=MaterialTheme.colorScheme.primary, fontWeight=FontWeight.SemiBold)
                    Text("رسانه انتخاب شده است؛ هنوز به سرور تحلیل ارسال نمی‌شود و تحلیل خودکار فعال نیست.", fontSize=11.sp, color=MaterialTheme.colorScheme.secondary)
                } else Text("هنوز فایلی انتخاب نشده است.", fontSize=11.sp, color=MaterialTheme.colorScheme.secondary)
                
                Text(mediaStatus, fontSize=12.sp, color=MaterialTheme.colorScheme.primary)
                previewBitmaps.forEachIndexed { index, bmp -> Image(bitmap=bmp.asImageBitmap(),contentDescription="پیش‌نمایش نمودار " + (index + 1),modifier=Modifier.fillMaxWidth().heightIn(max=220.dp)) }
                Button(onClick={runImageAnalysis()},enabled=!mediaAiRunning && previewBitmaps.isNotEmpty(),modifier=Modifier.fillMaxWidth()) {
                    Text(if (mediaAiRunning) "در حال تحلیل تصاویر…" else "تحلیل و سیگنال تصاویر (حداکثر " + ImagePayloadPreparer.MAX_IMAGES_PER_RUN + " تصویر)")
                }
                Button(onClick={runVideoAnalysis()},enabled=!mediaAiRunning && videoFrames.isNotEmpty(),modifier=Modifier.fillMaxWidth()) {
                    Text(if (mediaAiRunning) "در حال تحلیل فریم‌های ویدئو…" else "تحلیل و سیگنال فریم‌های ویدئو (حداکثر " + ImagePayloadPreparer.MAX_IMAGES_PER_RUN + " فریم)")
                }
                Text(mediaAiStatus, fontSize=12.sp, color=MaterialTheme.colorScheme.primary)
                if (mediaAiReports.isNotEmpty()) {
                    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(3.dp)) {
                        mediaAiReports.forEach { line -> Text(line,fontSize=12.sp) }
                    }
                }
                if (videoFrames.isNotEmpty()) {
                    Text("فریم‌های استخراج‌شده از ویدئو (" + videoFrames.size + ")",fontWeight=FontWeight.SemiBold)
                    videoFrames.chunked(3).forEachIndexed { rowIndex, rowFrames ->
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                            rowFrames.forEachIndexed { columnIndex, frame ->
                                Image(bitmap=frame.asImageBitmap(),contentDescription="فریم ویدئو " + (rowIndex * 3 + columnIndex + 1),modifier=Modifier.weight(1f).height(90.dp))
                            }
                            repeat(3 - rowFrames.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
                Text("تصاویر و فریم‌های ویدئو با همان مسیر تصویری ارسال و جمع‌بندی می‌شوند: تحلیل تکنیکال، استراتژی و سیگنال اطلاع‌رسانی خرید/فروش/انتظار با حد سود و ضرر برآوردی (حداکثر " + ImagePayloadPreparer.MAX_IMAGES_PER_RUN + " ورودی در هر اجرا، سقف هر ورودی ۲ مگابایت)؛ ورودی گفتاری از سرویس‌های گفتار دستگاه استفاده می‌کند.", fontSize=11.sp, color=MaterialTheme.colorScheme.secondary)
                Divider()
                Text("خلاصه درخواست تحلیل",fontWeight=FontWeight.SemiBold)
                Text("بازار: " + market + " • تایم‌فریم: " + timeframe,fontSize=12.sp)
                Text("توضیحات: " + if (analysisNote.isBlank()) "ثبت نشده" else analysisNote,fontSize=12.sp)
                Text("فایل صوتی: " + if (selectedAudio == null) "ندارد" else "انتخاب شده؛ هنوز تبدیل به متن نشده",fontSize=12.sp)
                Button(onClick={
                    if (selectedMediaUris.isEmpty()) {
                        requestStatus = "برای ساخت درخواست، ابتدا عکس یا ویدئو انتخاب کن."
                    } else {
                        requestStatus = "در حال بررسی نوع، حجم و مشخصات رسانه‌ها…"
                        scope.launch {
                            val prepared = withContext(Dispatchers.IO) {
                                selectedMediaUris.mapIndexedNotNull { assetIndex, uri ->
                                    try {
                                        val mime = context.contentResolver.getType(uri) ?: return@mapIndexedNotNull null
                                        var size = 0L
                                        context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                                            if (cursor.moveToFirst()) {
                                                val index = cursor.getColumnIndex(OpenableColumns.SIZE)
                                                if (index >= 0 && !cursor.isNull(index)) size = cursor.getLong(index)
                                            }
                                        }
                                        if (size <= 0L) return@mapIndexedNotNull null
                                        when {
                                            mime.startsWith("image/") -> MediaAsset(
                                                id = "asset-${assetIndex + 1}", kind = MediaKind.IMAGE,
                                                mimeType = mime, sizeBytes = size
                                            )
                                            mime.startsWith("video/") -> {
                                                val retriever = MediaMetadataRetriever()
                                                try {
                                                    retriever.setDataSource(context, uri)
                                                    val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                                                    val count = if (duration > 0L) 6 else 0
                                                    val stamps = (0 until count).map { i ->
                                                        FrameTimestamp(duration * (i + 1) / (count + 1))
                                                    }
                                                    MediaAsset(
                                                        id = "asset-${assetIndex + 1}", kind = MediaKind.VIDEO,
                                                        mimeType = mime, sizeBytes = size,
                                                        durationMillis = duration, frameTimestamps = stamps
                                                    )
                                                } finally { retriever.release() }
                                            }
                                            else -> null
                                        }
                                    } catch (_: Exception) { null }
                                }
                            }
                            val request = MediaAnalysisRequest(
                                requestId = "local-" + System.currentTimeMillis(),
                                assets = prepared,
                                instrumentLabel = market,
                                timeframe = when (timeframe) {
                                    "۱ دقیقه" -> Timeframe.M1
                                    "۱۰ دقیقه" -> Timeframe.M10
                                    "۱۵ دقیقه" -> Timeframe.M15
                                    "۳۰ دقیقه" -> Timeframe.M30
                                    "۱ ساعت" -> Timeframe.H1
                                    "۲ ساعت" -> Timeframe.H2
                                    else -> Timeframe.M5
                                },
                                userNote = analysisNote.takeIf { it.isNotBlank() }
                            )
                            requestStatus = request.validationError()?.let { "آماده‌سازی ناموفق: " + it }
                                ?: if (prepared.size != selectedMediaUris.size) {
                                    "برخی فایل‌ها مشخصات قابل‌خواندن نداشتند؛ لطفاً آن‌ها را دوباره انتخاب کن."
                                } else {
                                    "درخواست از نظر قرارداد رسانه معتبر است؛ هنوز سرویس هوش مصنوعی متصل نیست و فایلی ارسال نشده است."
                                }
                        }
                    }
                },modifier=Modifier.fillMaxWidth()) { Text("اعتبارسنجی و آماده‌سازی درخواست تحلیل") }
                Text(requestStatus,fontSize=11.sp,color=MaterialTheme.colorScheme.tertiary)


            } } }
            item { Card { Column(Modifier.fillMaxWidth().padding(14.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                Text("انتخاب بازار",fontWeight=FontWeight.SemiBold)
                listOf("طلای ۱۸ عیار","مظنه آب‌شده","اونس جهانی XAU/USD").forEach { selectedMarket -> FilterChip(selected=market==selectedMarket,onClick={market=selectedMarket; csvImportedCandles=csvDatasetsByMarket[selectedMarket]; importedCandleCount=csvDatasetsByMarket[selectedMarket]?.size ?: 0; importedLatestAt=csvDatasetsByMarket[selectedMarket]?.lastOrNull()?.timestampMillis; csvDiagnostics=csvDatasetsByMarket[selectedMarket]?.let { CandleDatasetDiagnosticsEngine.inspect(it) }; csvAnalysis=null; csvStatus=if(csvDatasetsByMarket[selectedMarket]==null) "برای این نماد هنوز فایل تاریخی جداگانه وارد نشده است." else "دادهٔ تاریخی ذخیره‌شدهٔ همین نماد بارگذاری شد."},label={Text(selectedMarket)}) }
                Text((if (csvImportedCandles == null) "قیمت نمونهٔ Demo: " else "آخرین قیمت فایل: ") + "%.2f".format(last),fontSize=25.sp,fontWeight=FontWeight.Bold)
                Text(when {
                    market == "اونس جهانی XAU/USD" && liveXauCandles.isNotEmpty() -> "منبع: Biquote • وضعیت بازار: ${marketSessionLabel(liveXauSession)} • دریافت دوره‌ای هوشمند"
                    market == "اونس جهانی XAU/USD" -> "منبع: Biquote • وضعیت بازار: ${marketSessionLabel(liveXauSession)} • هنوز دادهٔ معتبر پذیرفته نشده"
                    market == "مظنه آب‌شده" && liveMazanehCandles.isNotEmpty() -> "منبع: HivaEx (فقط‌خواندنی، توکن خودت) • " + liveMazanehCandles.size + " کندل بسته • دریافت دوره‌ای هر " + liveMazanehPollDelaySeconds + " ثانیه"
                    market == "مظنه آب‌شده" -> "منبع مظنه: HivaEx • برای کندل خام، توکن نشست را در «تنظیمات اتصال» ذخیره کن"
                    else -> if (csvImportedCandles != null) "منبع: فایل تاریخی محلی" else "منبع: Demo • دادهٔ ساختگی، نه قیمت بازار"
                },color=MaterialTheme.colorScheme.tertiary,fontSize=12.sp)
            } } }
            item { Card { Column(Modifier.fillMaxWidth().padding(14.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                Text("تنظیمات اتصال زنده و درگاه هوش مصنوعی",fontWeight=FontWeight.Bold)
                Text("توکن نشست HivaEx فقط روی همین دستگاه ذخیره می‌شود و فقط برای دریافت نمودار فقط‌خواندنی استفاده می‌شود؛ هیچ درخواست معاملاتی به هیچ صرافی زده نمی‌شود. کلید دستگاه و نشانی‌ها فقط به درگاه تحلیل خودت وصل می‌شوند.",fontSize=11.sp,color=MaterialTheme.colorScheme.secondary)
                OutlinedTextField(value=hivaexAccessTokenDraft,onValueChange={hivaexAccessTokenDraft=it},modifier=Modifier.fillMaxWidth(),label={Text("توکن دسترسی HivaEx (access)")},placeholder={Text("eyJ… از Kiwi DevTools کپی کن")},visualTransformation=PasswordVisualTransformation(),minLines=1,maxLines=3)
                OutlinedTextField(value=hivaexRefreshTokenDraft,onValueChange={hivaexRefreshTokenDraft=it},modifier=Modifier.fillMaxWidth(),label={Text("توکن تازه‌سازی HivaEx (refresh، اختیاری)")},placeholder={Text("برای تمدید خودکار نشست")},visualTransformation=PasswordVisualTransformation(),minLines=1,maxLines=3)
                OutlinedTextField(value=identityEndpointDraft,onValueChange={identityEndpointDraft=it},modifier=Modifier.fillMaxWidth(),label={Text("نشانی سرویس نشست (https://…/v1/session)")},placeholder={Text("https://padra-identity.example.workers.dev/v1/session")},singleLine=true)
                OutlinedTextField(value=gatewayEndpointDraft,onValueChange={gatewayEndpointDraft=it},modifier=Modifier.fillMaxWidth(),label={Text("نشانی درگاه تحلیل (https://…/v1/analyze)")},placeholder={Text("https://padra-gold-ai-gateway.example.workers.dev/v1/analyze")},singleLine=true)
                OutlinedTextField(value=identityDeviceKeyDraft,onValueChange={identityDeviceKeyDraft=it},modifier=Modifier.fillMaxWidth(),label={Text("کلید دستگاه درگاه")},placeholder={Text("کلید بلندِ که هنگام استقرار درگاه ساختی")},visualTransformation=PasswordVisualTransformation(),minLines=1,maxLines=3)
                Button(onClick={
                    connectionPrefs.edit()
                        .putString("hivaex_access_token",hivaexAccessTokenDraft.trim())
                        .putString("hivaex_refresh_token",hivaexRefreshTokenDraft.trim())
                        .putString("identity_endpoint",identityEndpointDraft.trim())
                        .putString("gateway_endpoint",gatewayEndpointDraft.trim())
                        .putString("identity_device_key",identityDeviceKeyDraft.trim())
                        .apply()
                    connectionSettingsSavedAt = System.currentTimeMillis()
                    connectionSettingsStatus = when {
                        hivaexAccessTokenDraft.isBlank() -> "ذخیره شد؛ توکن HivaEx خالی است، کندل زندهٔ مظنه غیرفعال می‌ماند."
                        else -> "ذخیره شد؛ دریافت کندل زندهٔ مظنه و تحلیل چندمدلی با این تنظیمات فعال می‌شود."
                    }
                    aiSignal = null
                    aiStatus = "تنظیمات درگاه تغییر کرد؛ تحلیل چندمدلی را دوباره اجرا کن."
                },modifier=Modifier.fillMaxWidth()) { Text("ذخیره تنظیمات اتصال") }
                Text(connectionSettingsStatus,fontSize=11.sp,color=MaterialTheme.colorScheme.primary)
                Text("وضعیت فعلی: نشست HivaEx " + if (hivaexTokenConfigured) "ثبت شده ✔" else "ثبت نشده ✖" + " • درگاه تحلیل " + if ((connectionPrefs.getString("gateway_endpoint","") ?: "").isNotBlank() && (connectionPrefs.getString("identity_device_key","") ?: "").isNotBlank()) "ثبت شده ✔" else "ثبت نشده ✖",fontSize=11.sp,color=MaterialTheme.colorScheme.tertiary)
            } } }
            if(tab=="نمودار") {
                item { Card { Column(Modifier.fillMaxWidth().padding(14.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                    Text("ورود تاریخچهٔ کندل از CSV",fontWeight=FontWeight.Bold)
                    Text("فایل محلی با ستون‌های timestamp, open, high, low, close و volume اختیاری. زمان باید میلی‌ثانیهٔ Unix یا ISO-8601 دارای منطقهٔ زمانی باشد؛ جداکننده کاما یا سمی‌کالن.",fontSize=11.sp,color=MaterialTheme.colorScheme.secondary)
                    Row(verticalAlignment=Alignment.CenterVertically) {
                        Checkbox(
                            checked = csvMetadataEnabled,
                            onCheckedChange = { enabled ->
                                csvMetadataEnabled = enabled
                                csvAnalysis = null
                                csvStatus = "تنظیمات فراداده تغییر کرد؛ گزارش از دادهٔ CSV بارگذاری‌شده بازسازی می‌شود."
                            }
                        )
                        Text("ثبت اختیاری فرادادهٔ منبع (اعلام کاربر، تأییدنشده)",fontSize=11.sp)
                    }
                    if (csvMetadataEnabled) {
                        if (csvSourceLabel.isBlank()) Text("برای ثبت فراداده، نام منبع را وارد کن؛ تا آن زمان این بخش به گزارش متصل نمی‌شود.",fontSize=11.sp,color=MaterialTheme.colorScheme.tertiary)
                        OutlinedTextField(
                            value = csvSourceLabel,
                            onValueChange = { csvSourceLabel = it; csvStatus = "فراداده تغییر کرد؛ گزارش با همان فایل بازسازی می‌شود." },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("نام منبع / پلتفرم / فایل خروجی") },
                            placeholder = { Text("مثلاً خروجی CSV پلتفرم…") },
                            singleLine = true
                        )
                        val selectedPriceUnitLabel = when (market) {
                            "طلای ۱۸ عیار" -> "ریال به‌ازای گرم"
                            "مظنه آب‌شده" -> "ریال به‌ازای مثقال"
                            else -> "دلار به‌ازای اونس تروا"
                        }
                        Text("واحد قیمت متناسب با نماد انتخاب‌شده: $selectedPriceUnitLabel",fontSize=12.sp,fontWeight=FontWeight.Medium)
                        Text("واحد به‌صورت خودکار از نماد تعیین می‌شود؛ این برچسب، صحت واحد واقعی داده‌های فایل را مستقلاً تأیید نمی‌کند.",fontSize=11.sp,color=MaterialTheme.colorScheme.secondary)
                        var volumeMeaningExpanded by remember { mutableStateOf(false) }
                        Box {
                            OutlinedButton(onClick={volumeMeaningExpanded=true},modifier=Modifier.fillMaxWidth()) { Text("معنای حجم: " + csvVolumeMeaning) }
                            DropdownMenu(expanded=volumeMeaningExpanded,onDismissRequest={volumeMeaningExpanded=false}) {
                                listOf("نامشخص","واحد معامله‌شده","قرارداد","تعداد تیک").forEach { option ->
                                    DropdownMenuItem(text={Text(option)},onClick={csvVolumeMeaning=option;volumeMeaningExpanded=false})
                                }
                            }
                        }
                        var timestampBasisExpanded by remember { mutableStateOf(false) }
                        Box {
                            OutlinedButton(onClick={timestampBasisExpanded=true},modifier=Modifier.fillMaxWidth()) { Text("مبنای زمان: " + csvTimestampBasis) }
                            DropdownMenu(expanded=timestampBasisExpanded,onDismissRequest={timestampBasisExpanded=false}) {
                                listOf("نامشخص","UTC","دارای آفست صریح","زمان محلی بازار").forEach { option ->
                                    DropdownMenuItem(text={Text(option)},onClick={csvTimestampBasis=option;timestampBasisExpanded=false})
                                }
                            }
                        }
                    }
                    Row(verticalAlignment=Alignment.CenterVertically) {
                        Checkbox(checked=csvCandlesConfirmedClosed,onCheckedChange={ checked -> csvCandlesConfirmedClosed=checked; csvStatus=if(checked) "تأیید ثبت شد؛ گزارش با فایل بارگذاری‌شده ساخته می‌شود." else "تأیید بسته بودن کندل‌ها لغو شد؛ گزارش قبلی پاک شد." })
                        Text("تأیید می‌کنم تمام کندل‌های فایل بسته شده‌اند؛ این موضوع از OHLCV قابل تشخیص خودکار نیست.",fontSize=11.sp)
                    }
                    OutlinedButton(onClick={csvPicker.launch(arrayOf("text/*","application/*"))},modifier=Modifier.fillMaxWidth()) { Text("انتخاب فایل CSV") }
                    Text(csvStatus,fontSize=12.sp,color=MaterialTheme.colorScheme.primary)
                    if(importedCandleCount>0) {
                        MetricRow("تعداد کندل معتبر",importedCandleCount.toString())
                        MetricRow("آخرین زمان فایل",importedLatestAt?.toString() ?: "—")
                        csvDiagnostics?.let { diagnostics ->
                            MetricRow("فاصلهٔ میانهٔ کندل‌ها",diagnostics.medianIntervalMillis?.toString() ?: "نامشخص")
                            MetricRow("بزرگ‌ترین فاصله",diagnostics.largestIntervalMillis?.toString() ?: "نامشخص")
                            MetricRow("شکاف‌های زمانی",diagnostics.gapCount.toString())
                            MetricRow("پوشش دادهٔ حجم","%.1f%%".format(diagnostics.volumeCoveragePercent))
                            diagnostics.warnings.forEach { warning ->
                                Text("• " + warning,fontSize=11.sp,color=MaterialTheme.colorScheme.tertiary)
                            }
                        }
                        csvAnalysis?.let { analysis ->
                            Divider()
                            Text("گزارش تحلیل تاریخی PADRA",fontWeight=FontWeight.Bold)
                            val statusLabel = when (analysis.controlRoom.status) {
                                com.goldai.analyst.analysis.ControlRoomStatus.CLEAR -> "شفاف — بررسی‌های اولیه بدون هشدار"
                                com.goldai.analyst.analysis.ControlRoomStatus.REVIEW_REQUIRED -> "نیازمند بازبینی"
                                com.goldai.analyst.analysis.ControlRoomStatus.BLOCKED -> "مسدود — ناسازگاری بحرانی"
                            }
                            MetricRow("وضعیت اتاق کنترل",statusLabel)
                            MetricRow("نماد اعلام‌شده",analysis.instrument.displayName)
                            MetricRow("تایم‌فریم اعلام‌شده",analysis.timeframe.displayName)
                            MetricRow("SHA-256 دادهٔ پارس‌شده",analysis.datasetFingerprintSha256)
                            MetricRow("واحد قیمت / ارز",analysis.metadata?.let { it.priceUnit.name + " • " + it.trustLabel } ?: "اعلام نشده / تأییدنشده")
                            MetricRow("معنای حجم",analysis.metadata?.volumeMeaning?.name ?: "نامشخص — از فایل عمومی قابل استنتاج نیست")
                            MetricRow("مبنای زمان",analysis.metadata?.timestampBasis?.name ?: "نامشخص — از فایل عمومی قابل استنتاج نیست")
                            MetricRow("منبع اعلام‌شده",analysis.metadata?.sourceLabel ?: "ثبت نشده")
                            MetricRow("وضعیت ساختار بازار",analysis.report.regime.name)
                            MetricRow("تعداد شواهد گزارش",(analysis.report.supportingEvidence.size + analysis.report.contradictingEvidence.size).toString())
                            MetricRow("وضعیت سناریو",analysis.report.scenario.direction.name)
                            analysis.notes.forEach { Text("• " + it,fontSize=11.sp,color=MaterialTheme.colorScheme.secondary) }
                            if (analysis.controlRoom.notices.isNotEmpty()) {
                                Text("هشدارهای کنترل کیفیت",fontWeight=FontWeight.SemiBold)
                                analysis.controlRoom.notices.forEach { Text("• " + it,fontSize=11.sp,color=MaterialTheme.colorScheme.tertiary) }
                            }
                            if (analysis.controlRoom.traceability.isNotEmpty()) {
                                Text("زنجیره ردیابی شواهد",fontWeight=FontWeight.SemiBold)
                                analysis.controlRoom.traceability.forEach { trace ->
                                    Card(colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surfaceVariant)) {
                                        Column(Modifier.fillMaxWidth().padding(10.dp),verticalArrangement=Arrangement.spacedBy(4.dp)) {
                                            Text(trace.findingCode,fontWeight=FontWeight.SemiBold,fontSize=11.sp)
                                            Text(trace.message,fontSize=11.sp)
                                            trace.evidence.forEach { evidence ->
                                                Text("شاهد: ${evidence.evidenceId} • ${evidence.instrument} • ${evidence.timeframe} • ${evidence.source} • ${evidence.observedAtMillis}",fontSize=10.sp)
                                            }
                                            trace.datasetIssues.forEach { issue ->
                                                Text("کندل/بازه: ${issue.fromTimestampMillis} تا ${issue.toTimestampMillis} • فاصله مشاهده‌شده: ${issue.observedIntervalMillis ?: "—"} میلی‌ثانیه",fontSize=10.sp)
                                            }
                                        }
                                    }
                                }
                            }
                            Text("این گزارش صرفاً توصیفی و آموزشی است؛ سناریوی اجرایی یا تضمین نتیجه نیست.",fontSize=11.sp,color=MaterialTheme.colorScheme.secondary)
                        }
                        Text("فایل تاریخی به‌صورت مستقل تحلیل می‌شود؛ هیچ داده‌ای به‌عنوان قیمت زنده یا کندل بسته‌شدهٔ قطعی فرض نمی‌شود.",fontSize=11.sp,color=MaterialTheme.colorScheme.secondary)
                    }
                } } }
                item { Card { Column(Modifier.fillMaxWidth().padding(14.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
                    Text("نمای هم‌زمان مظنه و اونس",fontWeight=FontWeight.Bold)
                    Text("برای هر نماد فایل تاریخی مستقل وارد کن؛ دادهٔ یک نماد با نماد دیگر جایگزین نمی‌شود.",fontSize=11.sp,color=MaterialTheme.colorScheme.secondary)
                    Text("مظنه آب‌شده",fontWeight=FontWeight.SemiBold)
                    val mazanehCandles = csvDatasetsByMarket["مظنه آب‌شده"]
                    if (liveMazanehCandles.isNotEmpty()) {
                        LiveSignalChart(liveMazanehCandles, mazanehOfflineAnalysis)
                        Text(liveMazanehStatus,fontSize=11.sp,color=MaterialTheme.colorScheme.primary)
                    } else if (mazanehCandles.isNullOrEmpty()) Text("دادهٔ تاریخی مظنه هنوز وارد نشده است؛ با ذخیرهٔ توکن نشست در «تنظیمات اتصال»، نمودار زنده اینجا نمایش داده می‌شود.",fontSize=12.sp,color=MaterialTheme.colorScheme.tertiary) else CandleChart(mazanehCandles)
                    Text("اونس جهانی XAU/USD",fontWeight=FontWeight.SemiBold)
                    val ounceCandles = csvDatasetsByMarket["اونس جهانی XAU/USD"]
                    if (ounceCandles.isNullOrEmpty()) Text("دادهٔ تاریخی اونس هنوز وارد نشده است.",fontSize=12.sp,color=MaterialTheme.colorScheme.tertiary) else CandleChart(ounceCandles)
                    Text("این پنل با توکن نشست خودت، کندل‌های بسته‌شدهٔ زندهٔ مظنه را فقط‌خواندنی از HivaEx می‌گیرد؛ بدون توکن، دادهٔ تاریخی CSV نمایش داده می‌شود.",fontSize=11.sp,color=MaterialTheme.colorScheme.secondary)
                } } }
                item { Card { Column(Modifier.fillMaxWidth().padding(14.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
                    Text("نمودار زنده HivaEx • مظنه",fontWeight=FontWeight.Bold)
                    Text("نمایش مستقیم صفحهٔ HivaEx؛ کندل خام مظنه جدا از این صفحه با توکن نشست (تنظیمات اتصال) دریافت و وارد موتور تحلیل می‌شود.",fontSize=11.sp,color=MaterialTheme.colorScheme.secondary)
                    AndroidView(
                        modifier = Modifier.fillMaxWidth().height(360.dp),
                        factory = { ctx ->
                            WebView(ctx).apply {
                                settings.javaScriptEnabled = true
                                settings.domStorageEnabled = true
                                settings.allowFileAccess = false
                                settings.allowContentAccess = false
                                settings.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW
                                webViewClient = object : WebViewClient() {
                                    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                                        val host = request.url.host.orEmpty().lowercase()
                                        return host != "hivaex.ir" && host != "www.hivaex.ir"
                                    }
                                }
                                loadUrl("https://hivaex.ir/mazaneh")
                            }
                        },
                        update = { view ->
                            if (view.url.isNullOrBlank()) view.loadUrl("https://hivaex.ir/mazaneh")
                        }
                    )
                    Divider()
                    Text("نمودار زنده HivaEx • اونس جهانی",fontWeight=FontWeight.Bold)
                    Text("نمایش داشبورد HivaEx برای مشاهده نمودار اونس؛ کندل‌های این WebView مستقیماً وارد موتور تحلیل نمی‌شوند.",fontSize=11.sp,color=MaterialTheme.colorScheme.secondary)
                    AndroidView(
                        modifier = Modifier.fillMaxWidth().height(360.dp),
                        factory = { ctx ->
                            WebView(ctx).apply {
                                settings.javaScriptEnabled = true
                                settings.domStorageEnabled = true
                                settings.allowFileAccess = false
                                settings.allowContentAccess = false
                                settings.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW
                                webViewClient = object : WebViewClient() {
                                    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                                        val host = request.url.host.orEmpty().lowercase()
                                        return host != "hivaex.ir" && host != "www.hivaex.ir"
                                    }
                                }
                                loadUrl("https://hivaex.ir/dashboard")
                            }
                        },
                        update = { view ->
                            if (view.url.isNullOrBlank()) view.loadUrl("https://hivaex.ir/dashboard")
                        }
                    )
                    Divider()
                    Text("نمودار قیمت",fontWeight=FontWeight.Bold)
                    Row(horizontalArrangement=Arrangement.spacedBy(4.dp)) { listOf("۱ دقیقه","۵ دقیقه","۱۰ دقیقه","۱۵ دقیقه","۳۰ دقیقه","۱ ساعت","۲ ساعت").forEach { FilterChip(selected=timeframe==it,onClick={timeframe=it; csvAnalysis=null; csvStatus="تایم‌فریم تغییر کرد؛ گزارش از همان دادهٔ CSV بارگذاری‌شده بازسازی می‌شود."},label={Text(it,fontSize=10.sp)}) } }
                    if (market == "اونس جهانی XAU/USD" && timeframe == "۱۰ دقیقه") {
                        Text("کندل ۱۰ دقیقه‌ای از تجمیع دو کندل بسته‌شدهٔ ۵ دقیقه‌ای ساخته می‌شود؛ بازه ناقص یا دارای شکاف زمانی حذف می‌شود.",fontSize=10.sp,color=MaterialTheme.colorScheme.tertiary)
                    }
                    if (market == "اونس جهانی XAU/USD" && timeframe == "۲ ساعت") {
                        Text("کندل ۲ ساعته از تجمیع دو کندل بسته‌شدهٔ یک‌ساعته ساخته می‌شود؛ بازه ناقص یا دارای شکاف زمانی حذف می‌شود.",fontSize=10.sp,color=MaterialTheme.colorScheme.tertiary)
                    }
                    if (market == "اونس جهانی XAU/USD" && liveXauCandles.isNotEmpty()) {
                        liveXauQuote?.let { quote ->
                            MetricRow("قیمت لحظه‌ای XAU/USD", "${"%.2f".format(quote.value)} USD/oz")
                        }
                        MetricRow("وضعیت بازار (اعلام منبع)", marketSessionLabel(liveXauSession))
                        MetricRow("فاصلهٔ فعلی دریافت داده", "${liveXauPollDelaySeconds} ثانیه")
                        LiveSignalChart(liveXauCandles, offlineAnalysis)
                        Text(liveXauStatus,fontSize=11.sp,color=MaterialTheme.colorScheme.secondary)
                        Text("منبع قیمت اونس: Biquote (قیمت شاخصی MT5/CFD، نه نرخ رسمی بازار نقدی). به‌روزرسانی دوره‌ای ۳۰ ثانیه‌ای؛ در خطای شبکه افزایش تدریجی تا ۴۸۰ ثانیه و در بازار بسته ۱۲۰ ثانیه. کندل باز حذف می‌شود.",fontSize=10.sp,color=MaterialTheme.colorScheme.tertiary)
                    } else if (market == "اونس جهانی XAU/USD") {
                        MetricRow("وضعیت بازار (اعلام منبع)", marketSessionLabel(liveXauSession))
                        Text(liveXauStatus,fontSize=11.sp,color=MaterialTheme.colorScheme.tertiary)
                        Text("تا دریافت پاسخ معتبر منبع، دادهٔ ساختگی به‌جای قیمت زنده نمایش داده نمی‌شود.",fontSize=11.sp,color=MaterialTheme.colorScheme.secondary)
                    } else {
                        if (market == "مظنه آب‌شده" && liveMazanehCandles.isNotEmpty()) {
                            LiveSignalChart(chartCandles, offlineAnalysis)
                            Text(liveMazanehStatus,fontSize=11.sp,color=MaterialTheme.colorScheme.secondary)
                        } else {
                            CandleChart(chartCandles)
                            Text(if (csvImportedCandles == null) "نمودار کندلی با دادهٔ ساختگی Demo نمایش داده می‌شود؛ این داده قیمت بازار نیست." else "نمودار از ${chartCandles.size} کندل فایل تاریخی واردشده ساخته شده است. تایم‌فریم انتخابی به‌تنهایی داده را بازنمونه‌گیری نمی‌کند.",fontSize=11.sp,color=MaterialTheme.colorScheme.secondary)
                        }
                    }
                } } }
                item { Card { Column(Modifier.fillMaxWidth().padding(14.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                    Text("اندیکاتورها",fontWeight=FontWeight.Bold)
                    MetricRow("EMA 20", chartIndicators.ema20?.let { "%.2f".format(it) } ?: "داده کافی نیست")
                    MetricRow("EMA 50", chartIndicators.ema50?.let { "%.2f".format(it) } ?: "داده کافی نیست")
                    MetricRow("RSI 14", chartIndicators.rsi14?.let { "%.1f".format(it) } ?: "داده کافی نیست")
                    MetricRow("ATR 14", chartIndicators.atr14?.let { "%.2f".format(it) } ?: "داده کافی نیست")
                    MetricRow("ADX 14", chartAdvancedIndicators.adx14?.let { "%.2f".format(it) } ?: "داده/تاریخچه کافی نیست")
                    MetricRow("MACD 12/26/9", chartAdvancedIndicators.macdLine?.let { "%.4f".format(it) } ?: "داده کافی نیست")
                    MetricRow("MACD Signal / Histogram", if (chartAdvancedIndicators.macdSignal != null && chartAdvancedIndicators.macdHistogram != null) "%.4f / %.4f".format(chartAdvancedIndicators.macdSignal, chartAdvancedIndicators.macdHistogram) else "داده کافی نیست")
                    MetricRow("Stochastic RSI K / D", if (chartAdvancedIndicators.stochasticRsiK != null && chartAdvancedIndicators.stochasticRsiD != null) "%.1f / %.1f".format(chartAdvancedIndicators.stochasticRsiK, chartAdvancedIndicators.stochasticRsiD) else "داده کافی نیست")
                    MetricRow("MFI 14", chartAdvancedIndicators.mfi14?.let { "%.1f".format(it) } ?: "حجم معتبر لازم است")
                    MetricRow("OBV", chartAdvancedIndicators.obv?.let { "%.2f".format(it) } ?: "حجم معتبر لازم است")
                    MetricRow("Anchored VWAP", chartAdvancedIndicators.anchoredVwap?.let { "%.4f".format(it) } ?: "حجم معتبر لازم است")
                    MetricRow("Bollinger Bandwidth", chartAdvancedIndicators.bollingerBandwidthPercent?.let { "%.3f%%".format(it) } ?: "داده کافی نیست")
                    MetricRow("Relative Volume / 14", chartAdvancedIndicators.relativeVolumeRatio?.let { "%.2fx".format(it) } ?: "حجم معتبر لازم است")
                    MetricRow("MIX Volume Pressure", chartAdvancedIndicators.mixVolumePressure?.let { "%.1f / 100".format(it) } ?: "حجم/تاریخچه معتبر لازم است")
                    Text(when {
                        market == "اونس جهانی XAU/USD" && liveXauCandles.isNotEmpty() -> "اندیکاتورها از کندل‌های بسته‌شدهٔ منبع Biquote محاسبه شده‌اند؛ منبع و زمان داده را در بالا بررسی کن."
                        market == "اونس جهانی XAU/USD" -> "تا دریافت کندل معتبر اونس، اندیکاتور زنده محاسبه نمی‌شود."
                        csvImportedCandles != null -> "اندیکاتورها مستقیماً از کندل‌های CSV واردشده محاسبه شده‌اند؛ اعتبار منبع فایل جداگانه باید بررسی شود."
                        else -> "محاسبات با موتور اندیکاتور انجام شده‌اند؛ ورودی دادهٔ ساختگی Demo است و قیمت بازار نیست."
                    },fontSize=11.sp,color=MaterialTheme.colorScheme.secondary)
                } } }
            } else if(tab=="تحلیل") {
                item { Card { Column(Modifier.fillMaxWidth().padding(14.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                    Text("تحلیل و شواهد آموزشی",fontWeight=FontWeight.Bold)
                    Text("موتور تحلیل محلی PADRA",fontWeight=FontWeight.Bold,fontSize=20.sp)
                    MetricRow("وضعیت بازار (اعلام منبع)",if (market == "اونس جهانی XAU/USD") marketSessionLabel(liveXauSession) else "—")
                    MetricRow("گیت کیفیت دادهٔ ورودی",when (liveDataQuality?.status) {
                        MarketDataQualityStatus.READY -> "آماده"
                        MarketDataQualityStatus.WARNING -> "آماده با هشدار"
                        MarketDataQualityStatus.BLOCKED -> "مسدود"
                        null -> "بدون دادهٔ ارزیابی‌پذیر"
                    })
                    liveDataQuality?.reasons?.forEach { Text("• $it",fontSize=11.sp,color=MaterialTheme.colorScheme.tertiary) }
                    if (analysisCandles.isEmpty()) {
                        Surface(color=MaterialTheme.colorScheme.errorContainer,shape=RoundedCornerShape(12.dp)) {
                            Column(Modifier.fillMaxWidth().padding(12.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                                Text("دادهٔ تاریخی وارد نشده است",fontWeight=FontWeight.Bold,color=MaterialTheme.colorScheme.onErrorContainer)
                                Text(if (market == "اونس جهانی XAU/USD") "برای تحلیل اونس، ابتدا دریافت معتبر کندل‌های منبع زنده لازم است؛ دادهٔ Demo مبنای تحلیل نیست." else "برای تحلیل محلی، فایل CSV معتبر وارد کن و بسته بودن تمام کندل‌ها را تأیید کن. دادهٔ Demo هرگز مبنای تحلیل قرار نمی‌گیرد.",color=MaterialTheme.colorScheme.onErrorContainer,fontSize=12.sp)
                            }
                        }
                    } else if (market != "اونس جهانی XAU/USD" && !csvCandlesConfirmedClosed) {
                        Text("تحلیل متوقف است: بسته بودن تمام کندل‌های CSV هنوز تأیید نشده است.",color=MaterialTheme.colorScheme.tertiary)
                    } else {
                        val result = offlineAnalysis
                        if (result == null || !result.isAvailable) {
                            MetricRow("وضعیت موتور",result?.status?.name ?: "UNAVAILABLE")
                            result?.warnings?.forEach { Text("• $it",fontSize=12.sp,color=MaterialTheme.colorScheme.tertiary) }
                        } else {
                            val advanced = com.goldai.analyst.analysis.AdvancedIndicatorEngine.analyze(analysisCandles)
                            val profile = com.goldai.analyst.analysis.FixedRangeVolumeProfileCalculator.calculate(
                                candles = analysisCandles,
                                rangeStartMillis = analysisCandles.first().timestampMillis,
                                rangeEndMillis = analysisCandles.last().timestampMillis
                            )
                            val biasLabel = when (result.bias) {
                                OfflineDirectionalBias.BULLISH -> "تمایل توصیفی صعودی"
                                OfflineDirectionalBias.BEARISH -> "تمایل توصیفی نزولی"
                                OfflineDirectionalBias.NEUTRAL -> "خنثی / بدون برتری روشن"
                            }
                            MetricRow("وضعیت موتور","تحلیل محلی آماده")
                            MetricRow("برداشت قانون‌محور",biasLabel)
                            MetricRow("برچسب جهت آموزشی",when (result.bias) {
                                OfflineDirectionalBias.BULLISH -> "صعودی • جهت آموزشی"
                                OfflineDirectionalBias.BEARISH -> "نزولی • جهت آموزشی"
                                OfflineDirectionalBias.NEUTRAL -> "NEUTRAL • بدون برتری روشن"
                            })
                            MetricRow("قدرت قواعد (غیر احتمالی)","%.0f%%".format(result.ruleStrength * 100.0))
                            MetricRow("آخرین قیمت داده",result.latestClose?.let { "%.4f".format(it) } ?: "—")
                            MetricRow("منبع داده",if (market == "اونس جهانی XAU/USD") liveXauQuote?.source ?: "Biquote" else "CSV محلی")
                            MetricRow("زمان آخرین کندل",analysisDataAsOf?.toString() ?: "—")
                            MetricRow("EMA 20 / EMA 50","${"%.4f".format(result.ema20)} / ${"%.4f".format(result.ema50)}")
                            MetricRow("RSI 14",result.rsi14?.let { "%.2f".format(it) } ?: "—")
                            MetricRow("ATR 14",result.atr14?.let { "%.4f".format(it) } ?: "—")
                            MetricRow("ADX 14",advanced.adx14?.let { "%.2f".format(it) } ?: "—")
                            MetricRow("MACD 12/26/9",advanced.macdLine?.let { "%.4f".format(it) } ?: "—")
                            MetricRow("MACD Signal / Histogram",if (advanced.macdSignal != null && advanced.macdHistogram != null) "%.4f / %.4f".format(advanced.macdSignal, advanced.macdHistogram) else "—")
                            MetricRow("Stochastic RSI K / D",if (advanced.stochasticRsiK != null && advanced.stochasticRsiD != null) "%.1f / %.1f".format(advanced.stochasticRsiK, advanced.stochasticRsiD) else "—")
                            MetricRow("MFI 14",advanced.mfi14?.let { "%.1f".format(it) } ?: "حجم نامعتبر/ناکافی")
                            MetricRow("OBV",advanced.obv?.let { "%.2f".format(it) } ?: "حجم نامعتبر/ناکافی")
                            MetricRow("Anchored VWAP",advanced.anchoredVwap?.let { "%.4f".format(it) } ?: "—")
                            MetricRow("Bollinger Bandwidth",advanced.bollingerBandwidthPercent?.let { "%.3f%%".format(it) } ?: "—")
                            MetricRow("Relative Volume / 14",advanced.relativeVolumeRatio?.let { "%.2fx".format(it) } ?: "—")
                            MetricRow("MIX Volume Pressure",advanced.mixVolumePressure?.let { "%.1f / 100".format(it) } ?: "حجم/تاریخچه معتبر لازم است")
                            profile?.let {
                                MetricRow("Volume Profile POC", "%.4f".format(it.pointOfControl))
                                MetricRow("Volume Profile VAL / VAH", "%.4f / %.4f".format(it.valueAreaLow, it.valueAreaHigh))
                            }
                            MetricRow("ساختار آخر",result.latestBreak.name)
                            MetricRow("حمایت تقریبی",result.nearestSupport?.let { "%.4f".format(it) } ?: "شناسایی نشد")
                            MetricRow("مقاومت تقریبی",result.nearestResistance?.let { "%.4f".format(it) } ?: "شناسایی نشد")
                            Text("شواهد",fontWeight=FontWeight.SemiBold)
                            result.evidence.forEach { Text("• $it",fontSize=12.sp) }
                            Text("محدودیت‌ها و هشدارها",fontWeight=FontWeight.SemiBold)
                            result.warnings.forEach { Text("• $it",fontSize=11.sp,color=MaterialTheme.colorScheme.secondary) }
                        }
                    }
                    Divider()
                    MetricRow("دادهٔ زنده",when {
                        market == "اونس جهانی XAU/USD" && liveXauCandles.isNotEmpty() -> "دریافت شده از Biquote • وضعیت بازار: ${marketSessionLabel(liveXauSession)}"
                        market == "مظنه آب‌شده" && liveMazanehCandles.isNotEmpty() -> "دریافت شده از HivaEx (فقط‌خواندنی) • " + liveMazanehCandles.size + " کندل بستهٔ " + selectedAnalysisTimeframe.displayName
                        else -> "برای این نماد تأیید نشده"
                    })
                    Divider()
                    Text("یادگیری و ارتقای خودکار (دفتر سیگنال‌ها)",fontWeight=FontWeight.Bold,fontSize=18.sp)
                    Text("هر سیگنال (چارت زنده، عکس، ویدئو) ثبت می‌شود؛ با کندل‌های بعدی نتیجه‌اش مشخص می‌شود (حد سود اول یا حد ضرر)؛ الگوهای تکراریِ خطا درس می‌شوند و آستانهٔ هم‌خوانی سیگنال را سخت‌گیرانه‌تر می‌کنند. هیچ سفارشی ثبت نمی‌شود.",fontSize=11.sp,color=MaterialTheme.colorScheme.secondary)
                    Button(onClick={learningLines = SelfImprovementEngine.renderReportLines(signalJournal.report())},modifier=Modifier.fillMaxWidth()) {
                        Text("بررسی یادگیری و درس‌ها")
                    }
                    if (learningLines.isNotEmpty()) {
                        Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(3.dp)) {
                            learningLines.forEach { line -> Text(line,fontSize=12.sp) }
                        }
                    }
                    Divider()
                    Text("تحلیل هماهنگ سه‌منبعی (موتور محلی PADRA + OpenAI + Gemini)",fontWeight=FontWeight.Bold,fontSize=18.sp)
                    Text("با اجرای دکمه، فقط کندل‌های بسته‌شده و اندیکاتورهای توافق‌شده (EMA20/EMA50/RSI14/ATR14) به درگاه تحلیل خودت می‌رود؛ آرای مدل‌ها با موتور محلی جمع‌بندی و سیگنال نسخه‌دار با سطوح TP/SL اطلاع‌رسانی ساخته می‌شود. هیچ سفارشی به هیچ صرافی یا کارگزاری ارسال نمی‌شود.",fontSize=11.sp,color=MaterialTheme.colorScheme.secondary)
                    Button(onClick={runAiAnalysis()},enabled=!aiRunning && analysisCandles.size >= 50,modifier=Modifier.fillMaxWidth()) {
                        Text(if (aiRunning) "در حال اجرای تحلیل چندمدلی…" else "اجرای تحلیل چندمدلی و ساخت سیگنال اطلاع‌رسانی")
                    }
                    Text(aiStatus,fontSize=12.sp,color=MaterialTheme.colorScheme.primary)
                    aiSignal?.let { signal ->
                        if (signal.isValid) {
                            MetricRow("وضعیت سیگنال چندمدلی",when (signal.availability) {
                                SignalAvailability.AVAILABLE -> "قابل ارائه"
                                SignalAvailability.UNCERTAIN -> "قابل ارائه با اطمینان کم"
                                SignalAvailability.UNAVAILABLE -> "غیرقابل ارائه"
                            })
                            MetricRow("جهت نهایی",AiSignalIntegrator.directionLabel(signal.direction))
                            signal.consensusBias?.let { MetricRow("سوگیری اجماع مدل‌های بیرونی",AiSignalIntegrator.biasLabel(it)) }
                            MetricRow("سوگیری موتور محلی",AiSignalIntegrator.biasLabel(signal.localBias))
                            signal.agreementRatio?.let { MetricRow("نسبت توافق آرای","%.0f%%".format(it * 100.0)) }
                            MetricRow("مدل‌های پذیرفته‌شده",if (signal.acceptedProviders.isEmpty()) "—" else signal.acceptedProviders.joinToString(" • ") { AiSignalIntegrator.providerLabel(it.toProviderMode()) })
                            signal.referencePrice?.let { MetricRow("قیمت مرجع (آخرین بسته)",formatAiPrice(signal.instrument,it)) }
                            if (signal.takeProfits.isNotEmpty()) {
                                signal.takeProfits.forEachIndexed { index, level ->
                                    MetricRow("هدف TP${index + 1}",formatAiPrice(signal.instrument,level))
                                }
                            }
                            signal.stopLoss?.let { MetricRow("حد ضرر SL",formatAiPrice(signal.instrument,it)) }
                            signal.levelsBasis?.let { Text(it,fontSize=10.sp,color=MaterialTheme.colorScheme.tertiary) }
                            if (signal.votes.isNotEmpty()) {
                                Text("آرای ارائه‌دهندگان",fontWeight=FontWeight.SemiBold)
                                signal.votes.forEach { vote ->
                                    Text("• " + AiSignalIntegrator.providerLabel(vote.provider) + " (" + vote.modelVersion + "): " + AiSignalIntegrator.biasLabel(vote.bias) + " • اطمینان " + "%.0f%%".format(vote.confidence * 100.0),fontSize=11.sp)
                                }
                            }
                            if (signal.providerFailures.isNotEmpty()) {
                                Text("ارائه‌دهندگان کنار گذاشته‌شده",fontWeight=FontWeight.SemiBold)
                                signal.providerFailures.forEach { (provider, message) ->
                                    Text("• " + AiSignalIntegrator.providerLabel(provider) + " — " + message,fontSize=11.sp,color=MaterialTheme.colorScheme.tertiary)
                                }
                            }
                            if (signal.conflictingEvidence.isNotEmpty()) {
                                Text("شواهد متضاد",fontWeight=FontWeight.SemiBold)
                                signal.conflictingEvidence.forEach { Text("• $it",fontSize=11.sp,color=MaterialTheme.colorScheme.error) }
                            }
                            if (signal.abstentionReasons.isNotEmpty()) {
                                Text("دلایل صرف‌نظر",fontWeight=FontWeight.SemiBold)
                                signal.abstentionReasons.forEach { Text("• $it",fontSize=11.sp,color=MaterialTheme.colorScheme.tertiary) }
                            }
                            Text(signal.rationale,fontSize=12.sp)
                            Text(signal.disclaimer,fontSize=11.sp,color=MaterialTheme.colorScheme.secondary)
                        } else {
                            signal.validationErrors().forEach { Text("• $it",fontSize=11.sp,color=MaterialTheme.colorScheme.error) }
                        }
                    }
                    MetricRow("اخبار و ارزش منصفانه","هنوز به منبع معتبر متصل نیست")
                    Text("ورودی: $market • تایم‌فریم: $timeframe • ${if (market == "اونس جهانی XAU/USD") "کندل‌های بسته‌شدهٔ دریافت‌شده از منبع زنده" else "CSV تاریخی تأییدشده"}. برچسب جهت فقط توصیف آموزشی روند است؛ دستور خرید/فروش یا توصیه مالی نیست و هیچ سفارش یا معامله‌ای اجرا نمی‌شود.",fontSize=12.sp,color=MaterialTheme.colorScheme.secondary)
                } } }
                item { Card { Column(Modifier.fillMaxWidth().padding(14.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                    Text("سیگنال اطلاع‌رسانی آموزشی",fontWeight=FontWeight.Bold,fontSize=20.sp)
                    Text("این لایه فقط اطلاع‌رسان نسخه‌دار خروجی تحلیل است؛ به هیچ سرویس معاملاتی متصل نیست و هرگز سفارش ایجاد نمی‌کند. هشدار تازه فقط هنگام تغییر سناریو ثبت می‌شود.",fontSize=11.sp,color=MaterialTheme.colorScheme.secondary)
                    val evt = lastAlertEvent
                    val rep = lastSignalReport
                    if (evt == null || rep == null) {
                        Text("هنوز ارزیابی سیگنال انجام نشده است.",fontSize=12.sp,color=MaterialTheme.colorScheme.secondary)
                    } else {
                        MetricRow("وضعیت سیگنال",SignalReportFactory.availabilityLabel(evt.availability))
                        MetricRow("جهت آموزشی",SignalReportFactory.directionLabel(evt.direction))
                        if (evt.availability != SignalAvailability.UNAVAILABLE) MetricRow("قدرت قواعد (غیر احتمالی)","%.0f%%".format(rep.strength * 100.0))
                        MetricRow("تصمیم هشدار",AlertDeduplicator.decisionLabel(evt.decision))
                        Text(evt.summary,fontSize=12.sp,color=MaterialTheme.colorScheme.primary)
                        MetricRow("کلید حذف تکرار",evt.deduplicationKey)
                        MetricRow("شناسهٔ اسنپ‌شات داده",rep.datasetSnapshotId)
                        if (rep.abstentionReasons.isNotEmpty()) {
                            Text("دلایل عدم ارائه",fontWeight=FontWeight.SemiBold)
                            rep.abstentionReasons.forEach { Text("• $it",fontSize=11.sp,color=MaterialTheme.colorScheme.tertiary) }
                        }
                        if (rep.confirmConditions.isNotEmpty()) {
                            Text("شرایط تأیید",fontWeight=FontWeight.SemiBold)
                            rep.confirmConditions.forEach { Text("• $it",fontSize=12.sp) }
                        }
                        if (rep.weakenConditions.isNotEmpty()) {
                            Text("شرایط تضعیف",fontWeight=FontWeight.SemiBold)
                            rep.weakenConditions.forEach { Text("• $it",fontSize=11.sp,color=MaterialTheme.colorScheme.secondary) }
                        }
                        if (rep.invalidateConditions.isNotEmpty()) {
                            Text("شرایط ابطال",fontWeight=FontWeight.SemiBold)
                            rep.invalidateConditions.forEach { Text("• $it",fontSize=12.sp,color=MaterialTheme.colorScheme.error) }
                        }
                        if (rep.contradictoryEvidence.isNotEmpty() && evt.availability != SignalAvailability.UNAVAILABLE) {
                            Text("شواهد متناقض یا مقید",fontWeight=FontWeight.SemiBold)
                            rep.contradictoryEvidence.forEach { Text("• $it",fontSize=11.sp,color=MaterialTheme.colorScheme.secondary) }
                        }
                    }
                } } }
            } else if(tab=="مکالمه") {
                item { Card { Column(Modifier.fillMaxWidth().padding(14.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween) {
                        Text("مکالمه با PADRA",fontWeight=FontWeight.Bold,fontSize=20.sp)
                        TextButton(onClick={ chatMessages = listOf("PADRA" to chatGreeting) }) { Text("پاک‌کردن گفتگو") }
                    }
                    Text("تاریخچهٔ حداکثر ۱۰۰ پیام روی همین دستگاه ذخیره می‌شود؛ با پاک‌کردن گفتگو، تاریخچهٔ محلی جایگزین می‌شود.",fontSize=11.sp,color=MaterialTheme.colorScheme.secondary)
                    Text("نسخهٔ محلی: پاسخ‌ها از راهنمای برنامه و گزارش CSV همین دستگاه ساخته می‌شوند؛ این بخش هنوز به مدل هوش مصنوعی آنلاین متصل نیست.",fontSize=12.sp,color=MaterialTheme.colorScheme.tertiary)
                    chatMessages.forEach { (speaker,message) ->
                        Surface(color=if(speaker=="شما") MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,shape=RoundedCornerShape(12.dp)) {
                            Column(Modifier.fillMaxWidth().padding(10.dp),verticalArrangement=Arrangement.spacedBy(4.dp)) {
                                Text(speaker,fontWeight=FontWeight.Bold,fontSize=11.sp)
                                Text(message,fontSize=13.sp)
                            }
                        }
                    }
                    OutlinedTextField(value=chatDraft,onValueChange={chatDraft=it},modifier=Modifier.fillMaxWidth(),label={Text("پیامت را بنویس")},placeholder={Text("مثلاً گزارش فعلی چه محدودیت‌هایی دارد؟")},minLines=2)
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                        Button(onClick={
                            val question=chatDraft.trim()
                            if(question.isNotEmpty()) {
                                val result=offlineAnalysis
                                val historicalReport=csvAnalysis?.report
                                val answer = when {
                                    question.contains("تحلیل") || question.contains("گزارش") || question.contains("وضعیت") -> when {
                                        historicalReport != null -> {
                                            val regimeText = when(historicalReport.regime) {
                                                com.goldai.analyst.analysis.MarketRegime.BULLISH -> "ساختار توصیفی متمایل به صعود"
                                                com.goldai.analyst.analysis.MarketRegime.BEARISH -> "ساختار توصیفی متمایل به نزول"
                                                com.goldai.analyst.analysis.MarketRegime.RANGE -> "دامنه‌ای یا بدون روند روشن"
                                                com.goldai.analyst.analysis.MarketRegime.UNKNOWN -> "نامشخص"
                                            }
                                            val supporting = historicalReport.supportingEvidence.take(4).joinToString(" ") { it.summary }
                                            val contradicting = historicalReport.contradictingEvidence.take(3).joinToString(" ") { it.summary }
                                            val limitations = (historicalReport.abstentionReasons + csvAnalysis!!.notes + csvAnalysis!!.controlRoom.notices).distinct().take(5).joinToString(" ")
                                            "خلاصهٔ گزارش تاریخی CSV: $regimeText. وضعیت سناریوی آموزشی: ${historicalReport.scenario.direction}. ${historicalReport.scenario.rationale} شواهد: $supporting ${if(contradicting.isNotBlank()) "شواهد مخالف: $contradicting" else ""} محدودیت‌ها: $limitations زمان آخرین داده: ${historicalReport.dataAsOfMillis ?: "نامشخص"}. این گزارش از فایل تاریخی است؛ قیمت زنده یا توصیهٔ مالی نیست."
                                        }
                                        result==null -> "هنوز گزارش CSV تأییدشده‌ای آماده نیست. از بخش نمودار فایل کندل تاریخی وارد کن و بسته بودن همهٔ کندل‌ها را تأیید کن. دادهٔ نمایشی Demo مبنای تحلیل نیست."
                                        !result.isAvailable -> "گزارش در دسترس نیست: ${result.status}. ${result.warnings.joinToString(" ")}"
                                        else -> "خلاصهٔ محاسبهٔ محلی: ${when(result.bias){OfflineDirectionalBias.BULLISH->"تمایل توصیفی صعودی";OfflineDirectionalBias.BEARISH->"تمایل توصیفی نزولی";OfflineDirectionalBias.NEUTRAL->"خنثی"}}. آخرین قیمت داده: ${result.latestClose}. EMA20: ${result.ema20}; EMA50: ${result.ema50}; RSI14: ${result.rsi14}; ATR14: ${result.atr14}. این خروجی قانون‌محور و آموزشی است؛ دستور خرید/فروش یا توصیهٔ مالی نیست."
                                    }
                                    question.contains("داده") || question.contains("csv",ignoreCase=true) || question.contains("فایل") -> "در بخش نمودار، CSV با ستون‌های timestamp, open, high, low, close وارد کن و بسته بودن همهٔ کندل‌ها را تأیید کن."
                                    question.contains("صدا") || question.contains("میکروفون") -> "دکمهٔ میکروفون را بزن. متن تشخیص‌داده‌شده در کادر پیام قرار می‌گیرد و پیش از ارسال قابل ویرایش است."
                                    question.contains("آنلاین") || question.contains("هوش مصنوعی") || question.contains("چرا") -> "تحلیل چندمدلی (موتور محلی + OpenAI + Gemini) از تب «تحلیل» اجرا می‌شود؛ برای آن، توکن نشست HivaEx و نشانی/کلید درگاه را در «تنظیمات اتصال» ذخیره کن. این دستیار وانمود نمی‌کند چیزی وصل است که نیست."
                                    else -> "در نسخهٔ فعلی می‌توانم راهنمای ورود CSV، محدودیت‌های تحلیل محلی و خلاصهٔ گزارش موجود را پاسخ بدهم. برای خلاصهٔ گزارش بنویس «گزارش را توضیح بده»."
                                }
                                chatMessages = (chatMessages + ("شما" to question) + ("PADRA" to answer)).takeLast(100)
                                chatDraft = ""
                            }
                        },modifier=Modifier.weight(1f),enabled=chatDraft.isNotBlank()) { Text("ارسال پیام") }
                        OutlinedButton(onClick={microphonePermission.launch(android.Manifest.permission.RECORD_AUDIO)}) { Text("🎙️") }
                    }
                    Text(voiceStatus,fontSize=11.sp,color=MaterialTheme.colorScheme.secondary)
                } } }
            } else {
                item { Card { Column(Modifier.fillMaxWidth().padding(14.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                    Text("درباره Padra Gold AI Analyst",fontWeight=FontWeight.Bold)
                    Text("ابزار فارسی برای مشاهده و یادگیری تحلیل بازار طلا.")
                    Text("در این نسخه هیچ سفارش معاملاتی اجرا نمی‌شود و قیمت‌ها نمایشی‌اند.")
                    Text("منبع داده در نسخه متصل، کنار هر قیمت و با زمان به‌روزرسانی نمایش داده خواهد شد.")
                } } }
            }
            item { Text("توجه: اطلاعات این نسخه صرفاً نمایشی و آموزشی است و نباید مبنای تصمیم مالی قرار گیرد.",color=MaterialTheme.colorScheme.secondary,fontSize=11.sp) }
        }
    }
}

@Composable private fun MetricRow(label:String,value:String) { Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text(label);Text(value,fontWeight=FontWeight.SemiBold)} }
@Composable private fun CandleChart(candles: List<Candle>) {
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
    val risingColor = Color(0xFF26A69A)
    val fallingColor = Color(0xFFEF5350)
    val visible = candles.takeLast(80)

    Canvas(
        Modifier
            .fillMaxWidth()
            .height(230.dp)
            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp))
            .padding(8.dp)
    ) {
        if (visible.isEmpty() || visible.any { !it.isValid() }) return@Canvas

        val rawLow = visible.minOf { it.low }
        val rawHigh = visible.maxOf { it.high }
        val rawRange = rawHigh - rawLow
        val padding = if (rawRange > 0.0) rawRange * 0.06 else maxOf(rawHigh * 0.01, 0.01)
        val low = rawLow - padding
        val high = rawHigh + padding
        val range = (high - low).coerceAtLeast(0.000001)
        val chartTop = 6.dp.toPx()
        val chartBottom = size.height - 6.dp.toPx()
        val chartHeight = (chartBottom - chartTop).coerceAtLeast(1f)
        val step = size.width / visible.size
        val bodyWidth = (step * 0.62f).coerceAtLeast(2.dp.toPx())

        fun y(price: Double): Float =
            chartBottom - (((price - low) / range) * chartHeight).toFloat()

        for (line in 1..4) {
            val lineY = chartTop + chartHeight * line / 5f
            drawLine(
                color = gridColor,
                start = Offset(0f, lineY),
                end = Offset(size.width, lineY),
                strokeWidth = 1.dp.toPx()
            )
        }

        visible.forEachIndexed { index, candle ->
            val centerX = step * (index + 0.5f)
            val color = if (candle.close >= candle.open) risingColor else fallingColor
            drawLine(
                color = color,
                start = Offset(centerX, y(candle.high)),
                end = Offset(centerX, y(candle.low)),
                strokeWidth = 1.2.dp.toPx()
            )
            val bodyTop = minOf(y(candle.open), y(candle.close))
            val bodyBottom = maxOf(y(candle.open), y(candle.close))
            val bodyHeight = (bodyBottom - bodyTop).coerceAtLeast(1.5.dp.toPx())
            drawRect(
                color = color,
                topLeft = Offset(centerX - bodyWidth / 2f, bodyTop),
                size = Size(bodyWidth, bodyHeight)
            )
        }
    }
}

@Composable private fun LiveSignalChart(
    candles: List<Candle>,
    analysis: com.goldai.analyst.analysis.OfflineAnalysisResult?
) {
    Box {
        CandleChart(candles)
        val current = analysis?.takeIf { it.isAvailable }
        if (current != null) {
            val direction = when (current.bias) {
                OfflineDirectionalBias.BULLISH -> "صعودی"
                OfflineDirectionalBias.BEARISH -> "نزولی"
                OfflineDirectionalBias.NEUTRAL -> "خنثی / انتظار"
            }
            Surface(
                modifier = Modifier.align(Alignment.TopStart).padding(8.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                shape = RoundedCornerShape(8.dp)
            ) {
                Column(Modifier.padding(horizontal = 9.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("تحلیل محلی: $direction", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Text("قدرت قواعد: ${"%.0f%%".format(current.ruleStrength * 100.0)}", fontSize = 10.sp)
                    current.nearestSupport?.let { Text("حمایت تقریبی: ${"%.2f".format(it)}", fontSize = 10.sp, color = Color(0xFF26A69A)) }
                    current.nearestResistance?.let { Text("مقاومت تقریبی: ${"%.2f".format(it)}", fontSize = 10.sp, color = Color(0xFFEF5350)) }
                }
            }
        } else {
            Surface(
                modifier = Modifier.align(Alignment.TopStart).padding(8.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text("تحلیل محلی در انتظار دادهٔ کافی و تازه است", modifier = Modifier.padding(8.dp), fontSize = 10.sp)
            }
        }
    }
}
