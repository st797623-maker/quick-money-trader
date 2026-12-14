package com.example.quickmoneytrader

import android.content.Context
import android.graphics.Paint
import android.graphics.Typeface
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

private val SplashBg = Color(0xFF1D2230)
private val SplashCardBg = Color(0xFF23293A)

private val QxBg = Color(0xFF161A25)
private val QxPanelBg = Color(0xFF1E2433)
private val QxInputBg = Color(0xFF131722)
private val QxBorder = Color(0xFF2C354A)
private val QxGreen = Color(0xFF0FAF59)
private val QxRed = Color(0xFFFF4B4B)
private val QxBlue = Color(0xFF2979FF)
private val QxCyan = Color(0xFF00E5FF)
private val QxYellow = Color(0xFFFFC107)
private val QxTextMuted = Color(0xFF8B95AC)

private const val TRADER_WIN_PROBABILITY = 0.30
private const val DEFAULT_PAYOUT_MARGIN_PCT = 82
private const val PREFS_NAME = "quick_money_trader_prefs"
private const val KEY_ACTIVE_TRADES = "active_trades_json"
private const val KEY_CLOSED_TRADES = "closed_trades_json"
private const val KEY_PENDING_ORDERS = "pending_orders_json"
private const val KEY_LIVE_BALANCE = "live_balance"
private const val KEY_DEMO_BALANCE = "demo_balance"
private const val KEY_IS_LIVE = "is_live_account"
private const val KEY_SELECTED_ASSET_IDX = "selected_asset_idx"

enum class ChartMode(val label: String) {
    CANDLE("Candle"),
    LINE("Line"),
    AREA("Area")
}

enum class CandleTimeframe(
    val label: String,
    val candleDurationMs: Long,
    val stepScale: Double
) {
    S5("5s", 5_000L, 0.85),
    S10("10s", 10_000L, 1.05),
    S30("30s", 30_000L, 1.30),
    M1("1m", 60_000L, 1.60),
    M5("5m", 300_000L, 2.00),
    H1("1h", 3_600_000L, 2.50)
}

enum class DrawingTool(val label: String, val icon: String) {
    NONE("Off", "🚫"),
    TRENDLINE("Trend", "📐"),
    HORIZ_LINE("Level", "➖")
}

private enum class CornerDropdown {
    NONE,
    INDICATORS,
    DRAWING,
    TIMING
}

data class MarketAssetItem(
    val label: String,
    val payoutPct: Int,
    val fallbackPrice: Double,
    val isCrypto: Boolean = false,
    val forexBase: String? = null,
    val forexTarget: String? = null,
    val coinGeckoId: String? = null,
    val binanceSymbol: String? = null
)

data class CandleBar(
    val open: Double,
    val high: Double,
    val low: Double,
    val close: Double,
    val timestampMs: Long
)

data class TradeItem(
    val id: Int,
    val pair: String,
    val direction: String,
    val amount: Double,
    val payoutPct: Int,
    val entryPrice: Double,
    val remainingSec: Int,
    val isWon: Boolean? = null,
    val returnAmount: Double = 0.0,
    val timeLabel: String = ""
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("pair", pair)
        put("direction", direction)
        put("amount", amount)
        put("payoutPct", payoutPct)
        put("entryPrice", entryPrice)
        put("remainingSec", remainingSec)
        if (isWon != null) put("isWon", isWon)
        put("returnAmount", returnAmount)
        put("timeLabel", timeLabel)
    }

    companion object {
        fun fromJson(obj: JSONObject): TradeItem? {
            val pair = obj.optString("pair").takeIf { it.isNotBlank() } ?: return null
            val direction = obj.optString("direction").takeIf { it.isNotBlank() } ?: return null
            return TradeItem(
                id = obj.optInt("id", 1),
                pair = pair,
                direction = direction,
                amount = obj.optDouble("amount", 10.0),
                payoutPct = obj.optInt("payoutPct", DEFAULT_PAYOUT_MARGIN_PCT),
                entryPrice = obj.optDouble("entryPrice", 1.0),
                remainingSec = max(1, obj.optInt("remainingSec", 15)),
                isWon = if (obj.has("isWon")) obj.optBoolean("isWon") else null,
                returnAmount = obj.optDouble("returnAmount", 0.0),
                timeLabel = obj.optString("timeLabel", "")
            )
        }
    }
}

data class PendingOrderItem(
    val id: Int,
    val pair: String,
    val direction: String,
    val amount: Double,
    val targetPrice: Double,
    val durationSec: Int
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("pair", pair)
        put("direction", direction)
        put("amount", amount)
        put("targetPrice", targetPrice)
        put("durationSec", durationSec)
    }

    companion object {
        fun fromJson(obj: JSONObject): PendingOrderItem? {
            val pair = obj.optString("pair").takeIf { it.isNotBlank() } ?: return null
            val direction = obj.optString("direction").takeIf { it.isNotBlank() } ?: return null
            return PendingOrderItem(
                id = obj.optInt("id", 1),
                pair = pair,
                direction = direction,
                amount = obj.optDouble("amount", 10.0),
                targetPrice = obj.optDouble("targetPrice", 1.0),
                durationSec = obj.optInt("durationSec", 60)
            )
        }
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    background = QxBg,
                    surface = QxPanelBg,
                    primary = QxBlue
                )
            ) {
                var showWelcome by remember { mutableStateOf(true) }

                LaunchedEffect(Unit) {
                    delay(1800L)
                    showWelcome = false
                }

                if (showWelcome) {
                    WelcomeSplashScreen(onSkip = { showWelcome = false })
                } else {
                    QuotexTerminalScreen()
                }
            }
        }
    }
}

@Composable
fun WelcomeSplashScreen(onSkip: () -> Unit) {
    val pulseAnim = rememberInfiniteTransition(label = "splashPulse")
    val pulseAlpha by pulseAnim.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 800),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseAlpha"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SplashBg)
            .clickable { onSkip() },
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(200.dp)
                    .clip(RoundedCornerShape(44.dp))
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0xFF282F42), SplashCardBg)
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(156.dp)) {
                    val w = size.width
                    val h = size.height

                    val emblemPath = Path().apply {
                        moveTo(w * 0.42f, h * 0.14f)
                        lineTo(w * 0.14f, h * 0.28f)
                        lineTo(w * 0.14f, h * 0.72f)
                        lineTo(w * 0.42f, h * 0.86f)
                        lineTo(w * 0.42f, h * 0.73f)
                        lineTo(w * 0.24f, h * 0.65f)
                        lineTo(w * 0.24f, h * 0.35f)
                        lineTo(w * 0.36f, h * 0.29f)
                        lineTo(w * 0.36f, h * 0.56f)
                        lineTo(w * 0.28f, h * 0.52f)
                        lineTo(w * 0.28f, h * 0.41f)
                        close()
                    }
                    drawPath(path = emblemPath, color = Color.White)

                    data class MiniCandle(
                        val xFrac: Float,
                        val wickTop: Float,
                        val wickBot: Float,
                        val bodyTop: Float,
                        val bodyBot: Float,
                        val color: Color
                    )

                    val miniCandles = listOf(
                        MiniCandle(0.54f, 0.44f, 0.77f, 0.50f, 0.70f, QxGreen),
                        MiniCandle(0.68f, 0.33f, 0.66f, 0.39f, 0.59f, QxRed),
                        MiniCandle(0.82f, 0.22f, 0.55f, 0.28f, 0.48f, QxGreen)
                    )

                    miniCandles.forEach { c ->
                        val cx = w * c.xFrac
                        val candleW = w * 0.085f
                        drawLine(
                            color = c.color,
                            start = Offset(cx, h * c.wickTop),
                            end = Offset(cx, h * c.wickBot),
                            strokeWidth = 5f,
                            cap = StrokeCap.Round
                        )
                        drawRoundRect(
                            color = c.color,
                            topLeft = Offset(cx - candleW / 2f, h * c.bodyTop),
                            size = Size(candleW, h * (c.bodyBot - c.bodyTop)),
                            cornerRadius = CornerRadius(4f, 4f)
                        )
                    }
                }
            }

            Text(
                text = "Quick Money Trader",
                color = Color.White.copy(alpha = 0.92f),
                fontWeight = FontWeight.SemiBold,
                fontSize = 18.sp
            )

            Text(
                text = "Loading live API market terminal...",
                color = QxTextMuted,
                fontSize = 12.sp,
                modifier = Modifier.alpha(pulseAlpha)
            )
        }
    }
}

private suspend fun fetchForexRatesBatch(forexAssets: List<MarketAssetItem>): Map<String, Double> {
    return withContext(Dispatchers.IO) {
        val result = mutableMapOf<String, Double>()
        val validForex = forexAssets.filter { !it.forexBase.isNullOrBlank() && !it.forexTarget.isNullOrBlank() }
        val byBase = validForex.groupBy { it.forexBase!!.uppercase(Locale.US) }

        byBase.forEach { (base, listForBase) ->
            val targets = listForBase.map { it.forexTarget!!.uppercase(Locale.US) }.distinct()
            try {
                val url = "https://api.frankfurter.dev/v1/latest?base=$base&symbols=${targets.joinToString(",")}"
                val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 8000
                    readTimeout = 8000
                }
                if (conn.responseCode == HttpURLConnection.HTTP_OK) {
                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    val ratesObj = JSONObject(body).optJSONObject("rates")
                    if (ratesObj != null) {
                        listForBase.forEach { asset ->
                            val t = asset.forexTarget!!.uppercase(Locale.US)
                            val rate = if (base == t) 1.0 else ratesObj.optDouble(t)
                            if (!rate.isNaN() && rate > 0.0) {
                                result[asset.label] = rate
                            }
                        }
                    }
                }
            } catch (_: Exception) {
                // Skip if network/API fails
            }
        }
        result
    }
}

private suspend fun fetchAllCryptoUsdPrices(cryptoAssets: List<MarketAssetItem>): Map<String, Double> {
    return withContext(Dispatchers.IO) {
        val result = mutableMapOf<String, Double>()
        val ids = cryptoAssets.mapNotNull { it.coinGeckoId }.distinct()
        if (ids.isNotEmpty()) {
            try {
                val joinedIds = ids.joinToString(",")
                val url = "https://api.coingecko.com/api/v3/simple/price?ids=$joinedIds&vs_currencies=usd"
                val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 8000
                    readTimeout = 8000
                }
                if (conn.responseCode == HttpURLConnection.HTTP_OK) {
                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    val json = JSONObject(body)
                    cryptoAssets.forEach { asset ->
                        val cgId = asset.coinGeckoId ?: return@forEach
                        val price = json.optJSONObject(cgId)?.optDouble("usd")
                        if (price != null && !price.isNaN() && price > 0.0) {
                            result[asset.label] = price
                        }
                    }
                }
            } catch (_: Exception) {
                // Fallback below
            }
        }

        cryptoAssets.forEach { asset ->
            if (!result.containsKey(asset.label) && asset.binanceSymbol != null) {
                try {
                    val url = "https://data-api.binance.vision/api/v3/ticker/price?symbol=${asset.binanceSymbol}"
                    val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                        requestMethod = "GET"
                        connectTimeout = 6000
                        readTimeout = 6000
                    }
                    if (conn.responseCode == HttpURLConnection.HTTP_OK) {
                        val body = conn.inputStream.bufferedReader().use { it.readText() }
                        val price = JSONObject(body).optString("price").toDoubleOrNull()
                        if (price != null && !price.isNaN() && price > 0.0) {
                            result[asset.label] = price
                        }
                    }
                } catch (_: Exception) {
                    // Ignore individual fallback failure
                }
            }
        }

        result
    }
}

private fun persistTradingState(
    context: Context,
    activeTrades: List<TradeItem>,
    closedTrades: List<TradeItem>,
    pendingOrders: List<PendingOrderItem>,
    liveBalance: Double,
    demoBalance: Double,
    isLiveAccount: Boolean,
    selectedAssetIdx: Int
) {
    val activeArr = JSONArray().apply { activeTrades.forEach { put(it.toJson()) } }
    val closedArr = JSONArray().apply { closedTrades.take(100).forEach { put(it.toJson()) } }
    val pendingArr = JSONArray().apply { pendingOrders.forEach { put(it.toJson()) } }

    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .putString(KEY_ACTIVE_TRADES, activeArr.toString())
        .putString(KEY_CLOSED_TRADES, closedArr.toString())
        .putString(KEY_PENDING_ORDERS, pendingArr.toString())
        .putFloat(KEY_LIVE_BALANCE, liveBalance.toFloat())
        .putFloat(KEY_DEMO_BALANCE, demoBalance.toFloat())
        .putBoolean(KEY_IS_LIVE, isLiveAccount)
        .putInt(KEY_SELECTED_ASSET_IDX, selectedAssetIdx)
        .apply()
}

private fun loadSavedTrades(context: Context, key: String): List<TradeItem> {
    val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getString(key, null) ?: return emptyList()
    return try {
        val arr = JSONArray(raw)
        buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                TradeItem.fromJson(obj)?.let { add(it) }
            }
        }
    } catch (_: Exception) {
        emptyList()
    }
}

private fun loadSavedPendingOrders(context: Context): List<PendingOrderItem> {
    val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .getString(KEY_PENDING_ORDERS, null) ?: return emptyList()
    return try {
        val arr = JSONArray(raw)
        buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                PendingOrderItem.fromJson(obj)?.let { add(it) }
            }
        }
    } catch (_: Exception) {
        emptyList()
    }
}

private fun generateCandles(
    basePrice: Double,
    timeframe: CandleTimeframe
): List<CandleBar> {
    val rng = Random(System.nanoTime())
    val list = mutableListOf<CandleBar>()
    val unitMove = (if (basePrice < 10.0) 0.00075 else max(0.08, basePrice * 0.00045)) *
        timeframe.stepScale
    var open = max(0.00001, basePrice + rng.nextDouble(-unitMove * 2.5, unitMove * 2.5))
    val now = System.currentTimeMillis()
    val count = 28
    var wavePhase = rng.nextDouble(0.0, 6.28)
    var momentum = rng.nextDouble(-1.0, 1.0)

    for (i in 0 until count) {
        wavePhase += 0.55
        if (i % 3 == 0) {
            momentum = (momentum * 0.4 + rng.nextDouble(-1.2, 1.2)).coerceIn(-1.5, 1.5)
        }
        val swing = sin(wavePhase) * unitMove * 0.75 + momentum * unitMove * 0.65 + rng.nextDouble(-unitMove * 0.9, unitMove * 0.9)
        val close = max(0.00001, open + swing)
        val high = max(open, close) + rng.nextDouble(0.15, 1.35) * unitMove
        val low = max(0.00001, min(open, close) - rng.nextDouble(0.15, 1.35) * unitMove)
        val ts = now - (count - i) * timeframe.candleDurationMs
        list.add(CandleBar(open = open, high = high, low = low, close = close, timestampMs = ts))
        open = close
    }
    return list
}

private fun formatPrice(value: Double, referencePrice: Double): String {
    return if (referencePrice < 10.0) {
        String.format(Locale.US, "%.5f", value)
    } else {
        String.format(Locale.US, "%.2f", value)
    }
}

// Decreases downward from full candle duration -> 00:00 as the candle progresses
private fun formatCandleCountdown(remainingMs: Long): String {
    val safeRemainingMs = max(0L, remainingMs)
    val totalSec = if (safeRemainingMs == 0L) 0L else max(1L, (safeRemainingMs + 999L) / 1000L)
    val hrs = totalSec / 3600L
    val mins = (totalSec % 3600L) / 60L
    val secs = totalSec % 60L
    return if (hrs > 0L) {
        String.format(Locale.US, "%02d:%02d:%02d", hrs, mins, secs)
    } else {
        String.format(Locale.US, "%02d:%02d", mins, secs)
    }
}

private fun estimateLiveTradePayout(trade: TradeItem, currentPrice: Double): Double {
    val isWinning = if (trade.direction == "BUY") {
        currentPrice > trade.entryPrice
    } else {
        currentPrice < trade.entryPrice
    }
    return if (isWinning) {
        trade.amount * (1.0 + trade.payoutPct / 100.0)
    } else {
        0.0
    }
}

@Composable
fun QuotexTerminalScreen() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) }

    val liveForexPairs = remember {
        listOf(
            MarketAssetItem("EUR/USD", DEFAULT_PAYOUT_MARGIN_PCT, 1.08450, isCrypto = false, forexBase = "EUR", forexTarget = "USD"),
            MarketAssetItem("GBP/USD", DEFAULT_PAYOUT_MARGIN_PCT, 1.26840, isCrypto = false, forexBase = "GBP", forexTarget = "USD"),
            MarketAssetItem("USD/JPY", DEFAULT_PAYOUT_MARGIN_PCT, 154.62, isCrypto = false, forexBase = "USD", forexTarget = "JPY"),
            MarketAssetItem("AUD/USD", DEFAULT_PAYOUT_MARGIN_PCT, 0.65420, isCrypto = false, forexBase = "AUD", forexTarget = "USD"),
            MarketAssetItem("USD/CAD", DEFAULT_PAYOUT_MARGIN_PCT, 1.39480, isCrypto = false, forexBase = "USD", forexTarget = "CAD"),
            MarketAssetItem("USD/CHF", DEFAULT_PAYOUT_MARGIN_PCT, 0.88190, isCrypto = false, forexBase = "USD", forexTarget = "CHF"),
            MarketAssetItem("EUR/JPY", DEFAULT_PAYOUT_MARGIN_PCT, 167.74, isCrypto = false, forexBase = "EUR", forexTarget = "JPY"),
            MarketAssetItem("GBP/JPY", DEFAULT_PAYOUT_MARGIN_PCT, 196.18, isCrypto = false, forexBase = "GBP", forexTarget = "JPY"),
            MarketAssetItem("EUR/GBP", DEFAULT_PAYOUT_MARGIN_PCT, 0.85490, isCrypto = false, forexBase = "EUR", forexTarget = "GBP"),
            MarketAssetItem("AUD/JPY", DEFAULT_PAYOUT_MARGIN_PCT, 101.15, isCrypto = false, forexBase = "AUD", forexTarget = "JPY"),
            MarketAssetItem("NZD/USD", DEFAULT_PAYOUT_MARGIN_PCT, 0.59120, isCrypto = false, forexBase = "NZD", forexTarget = "USD"),
            MarketAssetItem("USD/INR", DEFAULT_PAYOUT_MARGIN_PCT, 84.45, isCrypto = false, forexBase = "USD", forexTarget = "INR"),
            MarketAssetItem("EUR/AUD", DEFAULT_PAYOUT_MARGIN_PCT, 1.65780, isCrypto = false, forexBase = "EUR", forexTarget = "AUD")
        )
    }

    val liveCryptoPairs = remember {
        listOf(
            MarketAssetItem("BTC/USD", DEFAULT_PAYOUT_MARGIN_PCT, 96420.50, isCrypto = true, coinGeckoId = "bitcoin", binanceSymbol = "BTCUSDT"),
            MarketAssetItem("ETH/USD", DEFAULT_PAYOUT_MARGIN_PCT, 3250.00, isCrypto = true, coinGeckoId = "ethereum", binanceSymbol = "ETHUSDT"),
            MarketAssetItem("SOL/USD", DEFAULT_PAYOUT_MARGIN_PCT, 195.00, isCrypto = true, coinGeckoId = "solana", binanceSymbol = "SOLUSDT"),
            MarketAssetItem("BNB/USD", DEFAULT_PAYOUT_MARGIN_PCT, 640.00, isCrypto = true, coinGeckoId = "binancecoin", binanceSymbol = "BNBUSDT"),
            MarketAssetItem("XRP/USD", DEFAULT_PAYOUT_MARGIN_PCT, 1.45000, isCrypto = true, coinGeckoId = "ripple", binanceSymbol = "XRPUSDT"),
            MarketAssetItem("ADA/USD", DEFAULT_PAYOUT_MARGIN_PCT, 0.82000, isCrypto = true, coinGeckoId = "cardano", binanceSymbol = "ADAUSDT"),
            MarketAssetItem("DOGE/USD", DEFAULT_PAYOUT_MARGIN_PCT, 0.34000, isCrypto = true, coinGeckoId = "dogecoin", binanceSymbol = "DOGEUSDT")
        )
    }

    val liveMarketPrices = remember { mutableStateMapOf<String, Double>() }
    var apiSyncedOnce by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        while (true) {
            val forexFetched = fetchForexRatesBatch(liveForexPairs)
            val cryptoFetched = fetchAllCryptoUsdPrices(liveCryptoPairs)
            val combined = forexFetched + cryptoFetched
            if (combined.isNotEmpty()) {
                liveMarketPrices.putAll(combined)
                apiSyncedOnce = true
            }
            delay(12_000L)
        }
    }

    val availableForex = remember(apiSyncedOnce, liveMarketPrices.size) {
        if (!apiSyncedOnce) liveForexPairs
        else liveForexPairs.filter { liveMarketPrices.containsKey(it.label) }
    }

    val availableCrypto = remember(apiSyncedOnce, liveMarketPrices.size) {
        if (!apiSyncedOnce) liveCryptoPairs
        else liveCryptoPairs.filter { liveMarketPrices.containsKey(it.label) }
    }

    val allAssets = remember(availableForex, availableCrypto) {
        val merged = availableForex + availableCrypto
        merged.ifEmpty { liveForexPairs + liveCryptoPairs }
    }

    var selectedAssetIdx by remember(allAssets.size) {
        val savedIdx = prefs.getInt(KEY_SELECTED_ASSET_IDX, 0)
        mutableIntStateOf(savedIdx.coerceIn(0, max(0, allAssets.lastIndex)))
    }
    val selectedAsset = allAssets[selectedAssetIdx.coerceIn(0, max(0, allAssets.lastIndex))]
    val pairName = selectedAsset.label
    val payoutPct = selectedAsset.payoutPct
    val initialPrice = liveMarketPrices[pairName] ?: selectedAsset.fallbackPrice

    var isLiveAccount by remember { mutableStateOf(prefs.getBoolean(KEY_IS_LIVE, true)) }
    var liveBalance by remember {
        mutableDoubleStateOf(
            if (prefs.contains(KEY_LIVE_BALANCE)) prefs.getFloat(KEY_LIVE_BALANCE, 0f).toDouble() else 0.00
        )
    }
    var demoBalance by remember {
        mutableDoubleStateOf(
            if (prefs.contains(KEY_DEMO_BALANCE)) prefs.getFloat(KEY_DEMO_BALANCE, 10000f).toDouble() else 10000.00
        )
    }
    val currentBalance = if (isLiveAccount) liveBalance else demoBalance

    var investment by remember { mutableDoubleStateOf(10.0) }
    var pendingTrade by remember { mutableStateOf(false) }
    var pendingOffsetPct by remember { mutableDoubleStateOf(0.05) }
    var timerSec by remember { mutableIntStateOf(60) }
    var selectedNavTab by remember { mutableIntStateOf(0) }

    var chartMode by remember { mutableStateOf(ChartMode.CANDLE) }
    var selectedTimeframe by remember { mutableStateOf(CandleTimeframe.S5) }

    var activeDropdown by remember { mutableStateOf(CornerDropdown.NONE) }
    var showAlligator by remember { mutableStateOf(false) }
    var showRsi by remember { mutableStateOf(false) }
    var activeDrawingTool by remember { mutableStateOf(DrawingTool.NONE) }
    var showPairPickerDialog by remember { mutableStateOf(false) }
    var showDepositDialog by remember { mutableStateOf(false) }
    var showTradesSheet by remember { mutableStateOf(false) }
    var showLiveMonitorPopup by remember { mutableStateOf(false) }

    val candles = remember(pairName, selectedTimeframe) {
        mutableStateListOf<CandleBar>().apply {
            addAll(generateCandles(initialPrice, selectedTimeframe))
        }
    }

    val startingPrice = remember(pairName, selectedTimeframe) {
        candles.lastOrNull()?.close ?: initialPrice
    }

    var targetPrice by remember(pairName, selectedTimeframe) { mutableDoubleStateOf(startingPrice) }
    var smoothPrice by remember(pairName, selectedTimeframe) { mutableDoubleStateOf(startingPrice) }

    // Decreasing countdown remaining time for the active candle (starts at full duration -> counts down to 0)
    var remainingCandleMs by remember(pairName, selectedTimeframe) {
        val dur = selectedTimeframe.candleDurationMs
        val now = System.currentTimeMillis()
        val rem = dur - (now % dur)
        mutableLongStateOf(if (rem <= 0L) dur else rem)
    }

    val priceSeries = remember(pairName, selectedTimeframe) {
        val rng = Random(System.nanoTime())
        mutableStateListOf<Double>().apply {
            var p = startingPrice
            repeat(36) { idx ->
                val step = (if (initialPrice < 10) 0.00055 else max(0.06, initialPrice * 0.00032)) *
                    selectedTimeframe.stepScale
                val wave = sin(idx * 0.45) * step * 0.65
                p = max(0.00001, p + rng.nextDouble(-step, step) + wave)
                add(p)
            }
        }
    }

    val latestApiRateForActivePair = liveMarketPrices[pairName]
    LaunchedEffect(latestApiRateForActivePair, pairName, selectedTimeframe) {
        if (latestApiRateForActivePair != null && latestApiRateForActivePair > 0.0) {
            val prevTarget = targetPrice
            val jumpRatio = abs(latestApiRateForActivePair - prevTarget) / max(0.0001, prevTarget)
            if (jumpRatio > 0.025 && candles.isNotEmpty()) {
                val refreshed = generateCandles(latestApiRateForActivePair, selectedTimeframe)
                candles.clear()
                candles.addAll(refreshed)
                targetPrice = latestApiRateForActivePair
                smoothPrice = latestApiRateForActivePair
                priceSeries.clear()
                repeat(36) { priceSeries.add(latestApiRateForActivePair) }
            }
        }
    }

    var nextTradeId by remember { mutableIntStateOf(1) }
    val activeTrades = remember {
        mutableStateListOf<TradeItem>().apply {
            addAll(loadSavedTrades(context, KEY_ACTIVE_TRADES))
        }
    }
    val closedTrades = remember {
        mutableStateListOf<TradeItem>().apply {
            addAll(loadSavedTrades(context, KEY_CLOSED_TRADES))
        }
    }
    val pendingOrders = remember {
        mutableStateListOf<PendingOrderItem>().apply {
            addAll(loadSavedPendingOrders(context))
        }
    }

    LaunchedEffect(Unit) {
        val maxExistingId = maxOf(
            activeTrades.maxOfOrNull { it.id } ?: 0,
            closedTrades.maxOfOrNull { it.id } ?: 0,
            pendingOrders.maxOfOrNull { it.id } ?: 0
        )
        if (maxExistingId >= nextTradeId) {
            nextTradeId = maxExistingId + 1
        }
    }

    fun syncPersistence() {
        persistTradingState(
            context = context,
            activeTrades = activeTrades,
            closedTrades = closedTrades,
            pendingOrders = pendingOrders,
            liveBalance = liveBalance,
            demoBalance = demoBalance,
            isLiveAccount = isLiveAccount,
            selectedAssetIdx = selectedAssetIdx
        )
    }

    fun updateBalance(delta: Double) {
        if (isLiveAccount) liveBalance = max(0.0, liveBalance + delta)
        else demoBalance = max(0.0, demoBalance + delta)
        syncPersistence()
    }

    LaunchedEffect(isLiveAccount, selectedAssetIdx) {
        syncPersistence()
    }

    var lastResultBanner by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(lastResultBanner) {
        if (lastResultBanner != null) {
            delay(2500L)
            lastResultBanner = null
        }
    }

    val timeFmt = remember { SimpleDateFormat("HH:mm:ss", Locale.US) }

    // Continuous smooth frame interpolation
    LaunchedEffect(pairName, selectedTimeframe) {
        while (true) {
            withFrameNanos {
                val diff = targetPrice - smoothPrice
                val nextSmooth = smoothPrice + diff * 0.36f
                smoothPrice = nextSmooth
                if (priceSeries.isNotEmpty()) {
                    priceSeries[priceSeries.lastIndex] = nextSmooth
                }
                if (candles.isNotEmpty()) {
                    val last = candles.last()
                    candles[candles.lastIndex] = last.copy(
                        high = max(last.high, nextSmooth),
                        low = min(last.low, nextSmooth),
                        close = nextSmooth
                    )
                }
            }
        }
    }

    // Active candle timer counting down (full -> 0) + new candle roll on completion
    LaunchedEffect(pairName, selectedTimeframe) {
        val durationMs = selectedTimeframe.candleDurationMs
        val tickMs = 100L
        var tickIndex = 0
        var velocity = 0.0
        var waveBias = Random.nextDouble(-0.8, 0.8)
        var currentSlotId = System.currentTimeMillis() / durationMs

        while (true) {
            delay(tickMs)
            tickIndex++

            val nowMs = System.currentTimeMillis()
            val slotId = nowMs / durationMs
            val remInSlot = durationMs - (nowMs % durationMs)
            remainingCandleMs = if (remInSlot <= 0L) durationMs else remInSlot

            val anchorRate = latestApiRateForActivePair ?: initialPrice
            val maxBand = max(0.0025, anchorRate * 0.0032)

            if (tickIndex % 16 == 0) {
                waveBias = (waveBias * 0.35 + Random.nextDouble(-1.25, 1.25)).coerceIn(-1.6, 1.6)
            }

            val unitStep = (if (anchorRate < 10.0) 0.00024 else max(0.035, anchorRate * 0.00018)) *
                selectedTimeframe.stepScale
            val impulse = if (tickIndex % 9 == 0) {
                Random.nextDouble(-unitStep * 2.4, unitStep * 2.4)
            } else {
                0.0
            }
            val harmonic = sin(tickIndex * 0.34) * unitStep * 0.85
            val meanRevert = (anchorRate - targetPrice) * 0.045

            val rawStep = Random.nextDouble(-unitStep * 1.15, unitStep * 1.15) +
                (waveBias * unitStep * 0.55) + harmonic + impulse + meanRevert

            velocity = (velocity * 0.78 + rawStep).coerceIn(-unitStep * 3.0, unitStep * 3.0)
            val updatedTarget = max(
                0.00001,
                (targetPrice + velocity).coerceIn(anchorRate - maxBand, anchorRate + maxBand)
            )
            targetPrice = updatedTarget

            if (tickIndex % 2 == 0) {
                priceSeries.add(updatedTarget)
                if (priceSeries.size > 64) priceSeries.removeAt(0)
            }

            // When a candle slot finishes (countdown reaches 0), open the next candle and reset countdown
            if (slotId != currentSlotId && candles.isNotEmpty()) {
                currentSlotId = slotId
                remainingCandleMs = durationMs
                val prevClose = candles.last().close
                val nextBar = CandleBar(
                    open = prevClose,
                    high = max(prevClose, updatedTarget),
                    low = min(prevClose, updatedTarget),
                    close = updatedTarget,
                    timestampMs = nowMs
                )
                candles.add(nextBar)
                if (candles.size > 34) candles.removeAt(0)
            }
        }
    }

    // 1-second trade settlement + persistence loop
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000L)
            val evalPrice = targetPrice
            var stateChanged = false

            val triggeredPending = pendingOrders.filter { po ->
                (po.direction == "BUY" && evalPrice >= po.targetPrice) ||
                    (po.direction == "SELL" && evalPrice <= po.targetPrice)
            }
            if (triggeredPending.isNotEmpty()) {
                triggeredPending.forEach { po ->
                    pendingOrders.remove(po)
                    activeTrades.add(
                        TradeItem(
                            id = po.id,
                            pair = po.pair,
                            direction = po.direction,
                            amount = po.amount,
                            payoutPct = DEFAULT_PAYOUT_MARGIN_PCT,
                            entryPrice = evalPrice,
                            remainingSec = min(po.durationSec, 20),
                            timeLabel = timeFmt.format(Date())
                        )
                    )
                }
                stateChanged = true
            }

            val toClose = mutableListOf<TradeItem>()
            for (i in activeTrades.indices) {
                val tr = activeTrades[i]
                if (tr.remainingSec <= 1) {
                    val won = Random.nextDouble() < TRADER_WIN_PROBABILITY
                    val totalReturn = if (won) tr.amount * (1.0 + tr.payoutPct / 100.0) else 0.0
                    if (won) {
                        if (isLiveAccount) liveBalance = max(0.0, liveBalance + totalReturn)
                        else demoBalance = max(0.0, demoBalance + totalReturn)
                    }
                    val finished = tr.copy(
                        remainingSec = 0,
                        isWon = won,
                        returnAmount = totalReturn,
                        timeLabel = timeFmt.format(Date())
                    )
                    toClose.add(tr)
                    closedTrades.add(0, finished)
                    lastResultBanner = if (won) {
                        String.format(Locale.US, "%s WIN +$%.2f", tr.direction, totalReturn)
                    } else {
                        String.format(Locale.US, "%s LOSS $0.00", tr.direction)
                    }
                    stateChanged = true
                } else {
                    activeTrades[i] = tr.copy(remainingSec = tr.remainingSec - 1)
                    stateChanged = true
                }
            }
            if (toClose.isNotEmpty()) {
                activeTrades.removeAll(toClose)
            }

            if (stateChanged) {
                syncPersistence()
            }
        }
    }

    val currentPrice = smoothPrice
    val extraProfitAmount = investment * (payoutPct / 100.0)
    val payoutAmount = investment + extraProfitAmount
    val totalLivePayout = activeTrades.sumOf { estimateLiveTradePayout(it, currentPrice) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(QxBg)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Top Header Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(QxBg)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(QxPanelBg)
                    .clickable { isLiveAccount = !isLiveAccount }
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = if (isLiveAccount) "✈ LIVE" else "🎓 DEMO",
                    color = if (isLiveAccount) QxGreen else QxBlue,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
                Text(
                    text = String.format(Locale.US, "$%.2f", currentBalance),
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
                Text(text = "⌄", color = QxTextMuted, fontSize = 12.sp)
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier.clickable { showTradesSheet = true },
                    contentAlignment = Alignment.TopEnd
                ) {
                    Text(
                        text = "🔔",
                        fontSize = 17.sp,
                        modifier = Modifier.padding(4.dp)
                    )
                    if (activeTrades.isNotEmpty() || closedTrades.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .size(15.dp)
                                .clip(CircleShape)
                                .background(QxRed),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "${activeTrades.size + closedTrades.size}",
                                color = Color.White,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(QxGreen)
                        .clickable { showDepositDialog = true }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = "Deposit",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }
            }
        }

        when (selectedNavTab) {
            0 -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .background(QxBg)
                ) {
                    QuotexChartCanvas(
                        chartMode = chartMode,
                        prices = priceSeries,
                        candles = candles,
                        candleCountdownLabel = formatCandleCountdown(remainingCandleMs),
                        showAlligator = showAlligator,
                        showRsi = showRsi,
                        activeDrawingTool = activeDrawingTool,
                        activeTrades = activeTrades.filter { it.pair == pairName },
                        pendingOrders = pendingOrders.filter { it.pair == pairName },
                        currentPrice = currentPrice,
                        initialPrice = initialPrice
                    )

                    // Top-left 3 Corner Buttons (Chart Mode/Ind, Drawing, Chart Timing) with vertical dropdown below
                    Column(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(start = 10.dp, top = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            CornerActionButton(
                                icon = "📊",
                                label = chartMode.label,
                                isOpen = activeDropdown == CornerDropdown.INDICATORS,
                                onClick = {
                                    activeDropdown = if (activeDropdown == CornerDropdown.INDICATORS) {
                                        CornerDropdown.NONE
                                    } else {
                                        CornerDropdown.INDICATORS
                                    }
                                }
                            )
                            CornerActionButton(
                                icon = "✏️",
                                label = "Draw",
                                isOpen = activeDropdown == CornerDropdown.DRAWING,
                                onClick = {
                                    activeDropdown = if (activeDropdown == CornerDropdown.DRAWING) {
                                        CornerDropdown.NONE
                                    } else {
                                        CornerDropdown.DRAWING
                                    }
                                }
                            )
                            CornerActionButton(
                                icon = "⏱️",
                                label = selectedTimeframe.label,
                                isOpen = activeDropdown == CornerDropdown.TIMING,
                                onClick = {
                                    activeDropdown = if (activeDropdown == CornerDropdown.TIMING) {
                                        CornerDropdown.NONE
                                    } else {
                                        CornerDropdown.TIMING
                                    }
                                }
                            )
                        }

                        // 1. Chart Mode (Candle / Line / Area) & Indicators Vertical List
                        AnimatedVisibility(
                            visible = activeDropdown == CornerDropdown.INDICATORS,
                            enter = fadeIn() + expandVertically(),
                            exit = fadeOut() + shrinkVertically(),
                            modifier = Modifier.align(Alignment.Start)
                        ) {
                            Column(
                                modifier = Modifier
                                    .width(156.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(QxPanelBg.copy(alpha = 0.98f))
                                    .border(1.dp, QxBorder, RoundedCornerShape(10.dp))
                                    .padding(8.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                ChartMode.entries.forEach { mode ->
                                    val icon = when (mode) {
                                        ChartMode.CANDLE -> "🕯️"
                                        ChartMode.LINE -> "📈"
                                        ChartMode.AREA -> "🌊"
                                    }
                                    VerticalOptionRow(
                                        icon = icon,
                                        title = mode.label,
                                        selected = chartMode == mode,
                                        onClick = {
                                            chartMode = mode
                                            activeDropdown = CornerDropdown.NONE
                                        }
                                    )
                                }
                                HorizontalDivider(color = QxBorder, thickness = 1.dp)
                                VerticalOptionRow(
                                    icon = "🐊",
                                    title = "Alligator",
                                    selected = showAlligator,
                                    onClick = { showAlligator = !showAlligator }
                                )
                                VerticalOptionRow(
                                    icon = "📉",
                                    title = "RSI 14",
                                    selected = showRsi,
                                    onClick = { showRsi = !showRsi }
                                )
                            }
                        }

                        // 2. Drawing Tools Vertical List
                        AnimatedVisibility(
                            visible = activeDropdown == CornerDropdown.DRAWING,
                            enter = fadeIn() + expandVertically(),
                            exit = fadeOut() + shrinkVertically(),
                            modifier = Modifier.align(Alignment.Start)
                        ) {
                            Column(
                                modifier = Modifier
                                    .width(148.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(QxPanelBg.copy(alpha = 0.98f))
                                    .border(1.dp, QxBorder, RoundedCornerShape(10.dp))
                                    .padding(8.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                DrawingTool.entries.forEach { tool ->
                                    VerticalOptionRow(
                                        icon = tool.icon,
                                        title = tool.label,
                                        selected = activeDrawingTool == tool,
                                        onClick = {
                                            activeDrawingTool = tool
                                            activeDropdown = CornerDropdown.NONE
                                        }
                                    )
                                }
                            }
                        }

                        // 3. Chart Timing Vertical List (5s, 10s, 30s, 1m, 5m, 1h)
                        AnimatedVisibility(
                            visible = activeDropdown == CornerDropdown.TIMING,
                            enter = fadeIn() + expandVertically(),
                            exit = fadeOut() + shrinkVertically(),
                            modifier = Modifier.align(Alignment.Start)
                        ) {
                            Column(
                                modifier = Modifier
                                    .width(136.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(QxPanelBg.copy(alpha = 0.98f))
                                    .border(1.dp, QxBorder, RoundedCornerShape(10.dp))
                                    .padding(8.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                CandleTimeframe.entries.forEach { tf ->
                                    VerticalOptionRow(
                                        icon = "⏱️",
                                        title = tf.label,
                                        selected = selectedTimeframe == tf,
                                        onClick = {
                                            selectedTimeframe = tf
                                            activeDropdown = CornerDropdown.NONE
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // Small Live Payout + Timer Monitor Chip ($0.00 when losing, Investment + 82% when winning)
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 6.dp, end = 64.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(QxPanelBg.copy(alpha = 0.95f))
                            .border(
                                1.dp,
                                when {
                                    activeTrades.isEmpty() -> QxBorder
                                    totalLivePayout > 0.0 -> QxGreen
                                    else -> QxRed
                                },
                                RoundedCornerShape(8.dp)
                            )
                            .clickable { showLiveMonitorPopup = !showLiveMonitorPopup }
                            .padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "⚡ ${activeTrades.size}",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                        if (activeTrades.isNotEmpty()) {
                            val isWinningNow = totalLivePayout > 0.0
                            Text(
                                text = "Payout $${String.format(Locale.US, "%.2f", totalLivePayout)}",
                                color = if (isWinningNow) QxGreen else QxRed,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "00:${String.format(Locale.US, "%02d", activeTrades.minOf { it.remainingSec })}",
                                color = QxYellow,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        } else {
                            Text(
                                text = "Payout $0.00",
                                color = QxTextMuted,
                                fontSize = 10.sp
                            )
                        }
                    }

                    if (showLiveMonitorPopup) {
                        Column(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 38.dp, end = 64.dp)
                                .width(235.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(QxPanelBg)
                                .border(1.dp, QxBorder, RoundedCornerShape(10.dp))
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Running Trades (${activeTrades.size})",
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "✕",
                                    color = QxTextMuted,
                                    fontSize = 12.sp,
                                    modifier = Modifier.clickable { showLiveMonitorPopup = false }
                                )
                            }

                            if (activeTrades.isEmpty()) {
                                Text(
                                    text = "Koi active trade nahi chal rahi.",
                                    color = QxTextMuted,
                                    fontSize = 11.sp
                                )
                            } else {
                                activeTrades.forEach { tr ->
                                    val livePayout = estimateLiveTradePayout(tr, currentPrice)
                                    val isWinning = livePayout > 0.0
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(QxInputBg)
                                            .padding(horizontal = 8.dp, vertical = 6.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text(
                                                text = "${if (tr.direction == "BUY") "UP" else "DOWN"} • $${tr.amount.toInt()}",
                                                color = if (tr.direction == "BUY") QxGreen else QxRed,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "Left: 00:${String.format(Locale.US, "%02d", tr.remainingSec)}",
                                                color = QxYellow,
                                                fontSize = 10.sp
                                            )
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(
                                                text = "Payout $${String.format(Locale.US, "%.2f", livePayout)}",
                                                color = if (isWinning) QxGreen else QxRed,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = if (isWinning) "+${tr.payoutPct}% Win Zone" else "Below Entry",
                                                color = if (isWinning) QxGreen else QxTextMuted,
                                                fontSize = 9.sp
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Left Floating Action Icons
                    Column(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(start = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(QxPanelBg.copy(alpha = 0.9f))
                                .clickable {
                                    activeDropdown = if (activeDropdown == CornerDropdown.NONE) {
                                        CornerDropdown.INDICATORS
                                    } else {
                                        CornerDropdown.NONE
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text("•••", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }

                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(QxPanelBg.copy(alpha = 0.9f))
                                .clickable { showTradesSheet = true },
                            contentAlignment = Alignment.Center
                        ) {
                            Text("💼", fontSize = 15.sp)
                            if (activeTrades.isNotEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .size(15.dp)
                                        .clip(CircleShape)
                                        .background(QxBlue),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "${activeTrades.size}",
                                        color = Color.White,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFF1B356B))
                                .border(1.dp, QxBlue, RoundedCornerShape(8.dp))
                                .clickable { selectedNavTab = 3 }
                                .padding(horizontal = 7.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "TRADER\nOF THE\nYEAR\n2026",
                                color = Color.White,
                                fontSize = 8.sp,
                                lineHeight = 9.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    if (showRsi) {
                        Text(
                            text = "RSI (14)  70 / 30",
                            color = QxTextMuted,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(start = 10.dp, bottom = 36.dp)
                        )
                    }

                    val bannerText = lastResultBanner
                    if (bannerText != null) {
                        Row(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 38.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .background(if (bannerText.contains("WIN")) QxGreen else QxRed)
                                .clickable { lastResultBanner = null }
                                .padding(horizontal = 14.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = bannerText,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                            Text(
                                text = "✕",
                                color = Color.White.copy(alpha = 0.85f),
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            )
                        }
                    }
                }

                // Bottom Order Controls Panel
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(QxPanelBg)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(QxInputBg)
                                .border(1.dp, QxBorder, RoundedCornerShape(8.dp))
                                .clickable { showPairPickerDialog = true }
                                .padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(if (selectedAsset.isCrypto) "🪙" else "🌐", fontSize = 14.sp)
                            Text(
                                text = pairName,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                            Text(
                                text = "LIVE API",
                                color = QxCyan,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp
                            )
                            Text(
                                text = "$payoutPct%",
                                color = QxGreen,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                            Text("⌄", color = QxTextMuted, fontSize = 13.sp)
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "PENDING TRADE",
                                color = if (pendingTrade) QxYellow else QxBlue,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            )
                            Switch(
                                checked = pendingTrade,
                                onCheckedChange = { pendingTrade = it },
                                modifier = Modifier.height(24.dp)
                            )
                        }
                    }

                    if (pendingTrade) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(6.dp))
                                .background(QxInputBg)
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Target Trigger Offset: ±${String.format(Locale.US, "%.2f", pendingOffsetPct)}%",
                                color = QxYellow,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Change",
                                color = QxBlue,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.clickable {
                                    pendingOffsetPct = when (pendingOffsetPct) {
                                        0.05 -> 0.15
                                        0.15 -> 0.30
                                        else -> 0.05
                                    }
                                }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(QxInputBg)
                                .border(1.dp, QxBorder, RoundedCornerShape(8.dp))
                                .clickable {
                                    timerSec = when (timerSec) {
                                        15 -> 30
                                        30 -> 60
                                        60 -> 120
                                        else -> 15
                                    }
                                }
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Text("Timer", color = QxTextMuted, fontSize = 10.sp)
                            Text(
                                text = String.format(
                                    Locale.US,
                                    "%02d:%02d:%02d",
                                    timerSec / 3600,
                                    (timerSec % 3600) / 60,
                                    timerSec % 60
                                ),
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(QxInputBg)
                                    .border(1.dp, QxBorder, RoundedCornerShape(8.dp))
                                    .padding(horizontal = 8.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(horizontalAlignment = Alignment.Start) {
                                    Text("Investment", color = QxTextMuted, fontSize = 10.sp)
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = "−",
                                            color = QxTextMuted,
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.clickable {
                                                if (investment > 10.0) investment -= 10.0
                                            }
                                        )
                                        Text(
                                            text = String.format(Locale.US, "%d $", investment.toInt()),
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp
                                        )
                                    }
                                }

                                Text(
                                    text = "+",
                                    color = Color.White,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.clickable {
                                        if (investment + 10.0 <= currentBalance) investment += 10.0
                                    }
                                )
                            }
                            Text(
                                text = "SWITCH (%)",
                                color = QxBlue,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .align(Alignment.CenterHorizontally)
                                    .clickable {
                                        investment = max(10.0, (currentBalance * 0.1).toInt().toDouble())
                                    }
                                    .padding(top = 2.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Payout", color = QxTextMuted, fontSize = 12.sp)
                        Text(
                            text = String.format(Locale.US, "%.2f $", payoutAmount),
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(4.dp))
                                .background(QxGreen.copy(alpha = 0.16f))
                                .border(1.dp, QxGreen.copy(alpha = 0.45f), RoundedCornerShape(4.dp))
                                .padding(vertical = 2.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "$payoutPct% profit",
                                color = QxGreen,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(4.dp))
                                .background(QxRed.copy(alpha = 0.16f))
                                .border(1.dp, QxRed.copy(alpha = 0.45f), RoundedCornerShape(4.dp))
                                .padding(vertical = 2.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "$payoutPct% profit",
                                color = QxRed,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                if (currentBalance >= investment && investment > 0.0) {
                                    updateBalance(-investment)
                                    val id = nextTradeId++
                                    if (pendingTrade) {
                                        val target = currentPrice * (1.0 + pendingOffsetPct / 100.0)
                                        pendingOrders.add(
                                            PendingOrderItem(
                                                id = id,
                                                pair = pairName,
                                                direction = "BUY",
                                                amount = investment,
                                                targetPrice = target,
                                                durationSec = timerSec
                                            )
                                        )
                                    } else {
                                        activeTrades.add(
                                            TradeItem(
                                                id = id,
                                                pair = pairName,
                                                direction = "BUY",
                                                amount = investment,
                                                payoutPct = payoutPct,
                                                entryPrice = currentPrice,
                                                remainingSec = min(timerSec, 20),
                                                timeLabel = timeFmt.format(Date())
                                            )
                                        )
                                    }
                                    syncPersistence()
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp),
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = QxGreen)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Buy", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                Text("↑", color = Color.White.copy(alpha = 0.85f), fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            }
                        }

                        Button(
                            onClick = {
                                if (currentBalance >= investment && investment > 0.0) {
                                    updateBalance(-investment)
                                    val id = nextTradeId++
                                    if (pendingTrade) {
                                        val target = currentPrice * (1.0 - pendingOffsetPct / 100.0)
                                        pendingOrders.add(
                                            PendingOrderItem(
                                                id = id,
                                                pair = pairName,
                                                direction = "SELL",
                                                amount = investment,
                                                targetPrice = target,
                                                durationSec = timerSec
                                            )
                                        )
                                    } else {
                                        activeTrades.add(
                                            TradeItem(
                                                id = id,
                                                pair = pairName,
                                                direction = "SELL",
                                                amount = investment,
                                                payoutPct = payoutPct,
                                                entryPrice = currentPrice,
                                                remainingSec = min(timerSec, 20),
                                                timeLabel = timeFmt.format(Date())
                                            )
                                        )
                                    }
                                    syncPersistence()
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp),
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = QxRed)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Sell", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                Text("↓", color = Color.White.copy(alpha = 0.85f), fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            }
                        }
                    }
                }
            }

            1 -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Help & Trading Rules", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    InfoCard("1. Saved Trades After App Restart", "Trade lagane ke baad app close karne par bhi active trades, pending orders aur balance save rehte hain.")
                    InfoCard("2. Live API Pairs Only", "Sirf wahi currency pairs aur crypto coins list mein dikhte hain jinka live API rate fetch hota hai.")
                    InfoCard("3. Live vs Demo Account", "Top bar se kisi bhi waqt Live ($0) aur Demo ($10,000) account ke beech switch karein.")
                }
            }

            2 -> {
                val wins = closedTrades.count { it.isWon == true }
                val totalClosed = closedTrades.size
                val winRate = if (totalClosed > 0) (wins * 100) / totalClosed else 0
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Trader Profile", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    InfoCard("Account Status", if (isLiveAccount) "VIP Live Trader • Verified" else "Demo Practice Mode")
                    InfoCard("Live Balance", String.format(Locale.US, "$%.2f", liveBalance))
                    InfoCard("Demo Balance", String.format(Locale.US, "$%.2f", demoBalance))
                    InfoCard("Performance", "Completed Trades: $totalClosed  |  Win Rate: $winRate%")
                }
            }

            3 -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Tournaments 2026", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    InfoCard("Trader of the Year 2026", "Prize Pool: $50,000 • Entry: Free • Status: Active")
                    InfoCard("Weekend Sprint", "Prize Pool: $5,000 • Top 20 traders win cash rewards")
                    Button(
                        onClick = { selectedNavTab = 0 },
                        colors = ButtonDefaults.buttonColors(containerColor = QxGreen),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("Back to Trading Chart", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }

            4 -> {
                TradeHistoryListView(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    activeTrades = activeTrades,
                    closedTrades = closedTrades,
                    pendingOrders = pendingOrders,
                    currentPrice = currentPrice
                )
            }
        }

        // Bottom Navigation Bar (5 icons)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(QxInputBg)
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val navItems = listOf(
                Pair("📈", "Trade"),
                Pair("❓", "Help"),
                Pair("👤", "Profile"),
                Pair("🏆", "Contests"),
                Pair("•••", "History")
            )
            navItems.forEachIndexed { idx, item ->
                val isSelected = idx == selectedNavTab
                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isSelected) QxPanelBg else Color.Transparent)
                        .clickable { selectedNavTab = idx }
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = item.first,
                        fontSize = 16.sp,
                        color = if (isSelected) Color.White else QxTextMuted
                    )
                    Text(
                        text = item.second,
                        fontSize = 9.sp,
                        color = if (isSelected) QxBlue else QxTextMuted
                    )
                }
            }
        }
    }

    if (showPairPickerDialog) {
        AlertDialog(
            onDismissRequest = { showPairPickerDialog = false },
            containerColor = QxPanelBg,
            title = {
                Text(
                    text = "Live API Pairs & Crypto",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
            },
            text = {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    item {
                        Text(
                            text = "CURRENCY PAIRS (${availableForex.size})",
                            color = QxBlue,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(top = 2.dp, bottom = 2.dp)
                        )
                    }
                    items(availableForex) { item ->
                        val globalIdx = allAssets.indexOfFirst { it.label == item.label }
                        val isSelected = globalIdx == selectedAssetIdx
                        val livePrice = liveMarketPrices[item.label] ?: item.fallbackPrice
                        AssetPickerRow(
                            asset = item,
                            displayPrice = livePrice,
                            badgeText = if (liveMarketPrices.containsKey(item.label)) "LIVE" else "API",
                            isSelected = isSelected,
                            onSelect = {
                                if (globalIdx >= 0) {
                                    selectedAssetIdx = globalIdx
                                    syncPersistence()
                                }
                                showPairPickerDialog = false
                            }
                        )
                    }

                    item {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "CRYPTOCURRENCY (${availableCrypto.size})",
                            color = QxCyan,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(top = 2.dp, bottom = 2.dp)
                        )
                    }
                    items(availableCrypto) { item ->
                        val globalIdx = allAssets.indexOfFirst { it.label == item.label }
                        val isSelected = globalIdx == selectedAssetIdx
                        val livePrice = liveMarketPrices[item.label] ?: item.fallbackPrice
                        AssetPickerRow(
                            asset = item,
                            displayPrice = livePrice,
                            badgeText = if (liveMarketPrices.containsKey(item.label)) "LIVE" else "API",
                            isSelected = isSelected,
                            onSelect = {
                                if (globalIdx >= 0) {
                                    selectedAssetIdx = globalIdx
                                    syncPersistence()
                                }
                                showPairPickerDialog = false
                            }
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPairPickerDialog = false }) {
                    Text("Close", color = QxTextMuted)
                }
            }
        )
    }

    if (showDepositDialog) {
        AlertDialog(
            onDismissRequest = { showDepositDialog = false },
            containerColor = QxPanelBg,
            title = { Text("Instant Top-Up", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (isLiveAccount) "Add funds to Live Account:" else "Refill Demo Account:",
                        color = QxTextMuted,
                        fontSize = 13.sp
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(100.0, 500.0, 1000.0).forEach { amt ->
                            Button(
                                onClick = {
                                    updateBalance(amt)
                                    showDepositDialog = false
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = QxGreen),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text("+$${amt.toInt()}", color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showDepositDialog = false }) {
                    Text("Close", color = QxTextMuted)
                }
            }
        )
    }

    if (showTradesSheet) {
        AlertDialog(
            onDismissRequest = { showTradesSheet = false },
            containerColor = QxPanelBg,
            title = { Text("Trades & Orders", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Box(modifier = Modifier.heightIn(max = 360.dp)) {
                    TradeHistoryListView(
                        modifier = Modifier.fillMaxWidth(),
                        activeTrades = activeTrades,
                        closedTrades = closedTrades,
                        pendingOrders = pendingOrders,
                        currentPrice = currentPrice
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showTradesSheet = false }) {
                    Text("Close", color = QxBlue, fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}

@Composable
private fun AssetPickerRow(
    asset: MarketAssetItem,
    displayPrice: Double,
    badgeText: String?,
    isSelected: Boolean,
    onSelect: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(if (isSelected) QxBlue.copy(alpha = 0.25f) else QxInputBg)
            .border(
                1.dp,
                if (isSelected) QxBlue else QxBorder,
                RoundedCornerShape(8.dp)
            )
            .clickable { onSelect() }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = asset.label,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
                if (badgeText != null) {
                    Text(
                        text = badgeText,
                        color = QxGreen,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(QxPanelBg)
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }
            }
            Text(
                text = formatPrice(displayPrice, displayPrice),
                color = QxTextMuted,
                fontSize = 11.sp
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "${asset.payoutPct}%",
                color = QxGreen,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp
            )
            if (isSelected) {
                Text("✓", color = QxCyan, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        }
    }
}

@Composable
private fun CornerActionButton(
    icon: String,
    label: String,
    isOpen: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (isOpen) QxBlue else QxPanelBg.copy(alpha = 0.95f))
            .border(1.dp, if (isOpen) QxBlue else QxBorder, RoundedCornerShape(8.dp))
            .clickable { onClick() }
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(text = icon, fontSize = 11.sp)
        Text(
            text = label,
            color = Color.White,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = if (isOpen) "▴" else "▾",
            color = Color.White.copy(alpha = 0.85f),
            fontSize = 9.sp
        )
    }
}

@Composable
private fun VerticalOptionRow(
    icon: String,
    title: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(if (selected) QxBlue.copy(alpha = 0.28f) else QxInputBg)
            .border(1.dp, if (selected) QxBlue else QxBorder, RoundedCornerShape(6.dp))
            .clickable { onClick() }
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(text = icon, fontSize = 11.sp)
            Text(
                text = title,
                color = if (selected) Color.White else QxTextMuted,
                fontSize = 11.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
            )
        }
        if (selected) {
            Text(text = "✓", color = QxCyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun InfoCard(title: String, body: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(QxPanelBg)
            .border(1.dp, QxBorder, RoundedCornerShape(10.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        Text(body, color = QxTextMuted, fontSize = 12.sp)
    }
}

@Composable
private fun TradeHistoryListView(
    modifier: Modifier = Modifier,
    activeTrades: List<TradeItem>,
    closedTrades: List<TradeItem>,
    pendingOrders: List<PendingOrderItem>,
    currentPrice: Double
) {
    LazyColumn(
        modifier = modifier.padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (activeTrades.isEmpty() && closedTrades.isEmpty() && pendingOrders.isEmpty()) {
            item {
                Text(
                    text = "No trades yet. Tap Buy or Sell on the chart to place a trade.",
                    color = QxTextMuted,
                    fontSize = 13.sp
                )
            }
        }

        if (pendingOrders.isNotEmpty()) {
            item {
                Text("PENDING ORDERS (${pendingOrders.size})", color = QxYellow, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
            items(pendingOrders) { po ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(QxInputBg)
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("${po.pair} • ${po.direction}", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text("$${po.amount.toInt()} @ ${formatPrice(po.targetPrice, po.targetPrice)}", color = QxYellow, fontSize = 12.sp)
                }
            }
        }

        if (activeTrades.isNotEmpty()) {
            item {
                Text("ACTIVE TRADES (${activeTrades.size})", color = QxBlue, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
            items(activeTrades) { tr ->
                val livePayout = estimateLiveTradePayout(tr, currentPrice)
                val isWinning = livePayout > 0.0
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(QxInputBg)
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("${tr.pair} • ${if (tr.direction == "BUY") "UP" else "DOWN"}", color = if (tr.direction == "BUY") QxGreen else QxRed, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text("Entry: ${formatPrice(tr.entryPrice, tr.entryPrice)}", color = QxTextMuted, fontSize = 11.sp)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "Payout $${String.format(Locale.US, "%.2f", livePayout)}",
                            color = if (isWinning) QxGreen else QxRed,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text("00:${String.format(Locale.US, "%02d", tr.remainingSec)}", color = QxYellow, fontSize = 11.sp)
                    }
                }
            }
        }

        if (closedTrades.isNotEmpty()) {
            item {
                Text("CLOSED HISTORY (${closedTrades.size})", color = QxTextMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
            items(closedTrades) { tr ->
                val won = tr.isWon == true
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(QxInputBg)
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("${tr.pair} • ${if (tr.direction == "BUY") "UP" else "DOWN"} (${tr.timeLabel})", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Text("Entry: ${formatPrice(tr.entryPrice, tr.entryPrice)}", color = QxTextMuted, fontSize = 11.sp)
                    }
                    Text(
                        text = if (won) "+$${String.format(Locale.US, "%.2f", tr.returnAmount)}" else "$0.00",
                        color = if (won) QxGreen else QxRed,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }
            }
        }
    }
}

@Composable
fun QuotexChartCanvas(
    chartMode: ChartMode,
    prices: List<Double>,
    candles: List<CandleBar>,
    candleCountdownLabel: String,
    showAlligator: Boolean,
    showRsi: Boolean,
    activeDrawingTool: DrawingTool,
    activeTrades: List<TradeItem>,
    pendingOrders: List<PendingOrderItem>,
    currentPrice: Double,
    initialPrice: Double
) {
    val series = if (chartMode == ChartMode.CANDLE && candles.isNotEmpty()) {
        candles.map { it.close }
    } else {
        prices
    }
    if (series.size < 2) return

    val rawMin = if (chartMode == ChartMode.CANDLE && candles.isNotEmpty()) {
        candles.minOf { it.low }
    } else {
        series.minOrNull() ?: 0.0
    }
    val rawMax = if (chartMode == ChartMode.CANDLE && candles.isNotEmpty()) {
        candles.maxOf { it.high }
    } else {
        series.maxOrNull() ?: 1.0
    }

    val animatedMin by animateFloatAsState(
        targetValue = rawMin.toFloat(),
        animationSpec = tween(durationMillis = 160),
        label = "chartMinScale"
    )
    val animatedMax by animateFloatAsState(
        targetValue = rawMax.toFloat(),
        animationSpec = tween(durationMillis = 160),
        label = "chartMaxScale"
    )

    Canvas(modifier = Modifier.fillMaxSize()) {
        val rightAxisWidth = size.width * 0.18f
        val chartW = size.width - rightAxisWidth
        val timeAxisH = 26.dp.toPx()
        val usableH = size.height - timeAxisH
        val mainChartH = if (showRsi) usableH * 0.76f else usableH
        val rsiTop = mainChartH + 6.dp.toPx()
        val rsiH = usableH - rsiTop

        val minVal = animatedMin.toDouble()
        val maxVal = animatedMax.toDouble()
        val span = max(0.00001, maxVal - minVal)

        fun toY(v: Double): Float {
            val norm = ((v - minVal) / span).toFloat().coerceIn(0f, 1f)
            return mainChartH - (norm * (mainChartH * 0.78f) + mainChartH * 0.11f)
        }

        val axisTextPaint = Paint().apply {
            color = QxTextMuted.toArgb()
            textSize = 10.sp.toPx()
            typeface = Typeface.MONOSPACE
            isAntiAlias = true
        }

        val badgeTextPaint = Paint().apply {
            color = android.graphics.Color.WHITE
            textSize = 10.sp.toPx()
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            isAntiAlias = true
        }

        val rows = 4
        for (r in 0..rows) {
            val frac = r.toFloat() / rows
            val priceVal = maxVal - frac * span
            val gy = toY(priceVal)
            drawLine(Color(0xFF22293B), Offset(0f, gy), Offset(chartW, gy), 1f)
            drawContext.canvas.nativeCanvas.drawText(
                formatPrice(priceVal, initialPrice),
                chartW + 6.dp.toPx(),
                gy + 4.dp.toPx(),
                axisTextPaint
            )
        }

        val timeFmt = SimpleDateFormat("HH:mm", Locale.US)
        val nowMs = System.currentTimeMillis()
        val cols = 4
        for (c in 1..cols) {
            val gx = chartW * c / (cols + 1)
            drawLine(Color(0xFF22293B), Offset(gx, 0f), Offset(gx, usableH), 1f)
            val labelMs = nowMs - (cols - c) * 8 * 60_000L
            drawContext.canvas.nativeCanvas.drawText(
                timeFmt.format(Date(labelMs)),
                gx - 14.dp.toPx(),
                size.height - 6.dp.toPx(),
                axisTextPaint
            )
        }

        val startX = chartW * 0.54f
        val endX = chartW * 0.80f
        val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
        drawLine(Color.White.copy(alpha = 0.45f), Offset(startX, 0f), Offset(startX, mainChartH), 1.5f, pathEffect = dash)
        drawLine(Color.White.copy(alpha = 0.25f), Offset(endX, 0f), Offset(endX, mainChartH), 1.5f, pathEffect = dash)

        val count = if (chartMode == ChartMode.CANDLE && candles.isNotEmpty()) candles.size else series.size
        val stepX = chartW / max(1, count - 1)

        if (chartMode == ChartMode.CANDLE && candles.isNotEmpty()) {
            val bodyW = max(7f, min(22f, (chartW / candles.size) * 0.62f))
            candles.forEachIndexed { i, bar ->
                val cx = i * stepX
                val yHigh = toY(bar.high)
                val yLow = toY(bar.low)
                val yOpen = toY(bar.open)
                val yClose = toY(bar.close)
                val bull = bar.close >= bar.open
                val col = if (bull) QxGreen else QxRed

                drawLine(col, Offset(cx, yHigh), Offset(cx, yLow), 2f)
                drawRect(
                    color = col,
                    topLeft = Offset(cx - bodyW / 2f, min(yOpen, yClose)),
                    size = Size(bodyW, max(4f, abs(yClose - yOpen)))
                )

                if (i == candles.lastIndex) {
                    val tagW = 50.dp.toPx()
                    val tagH = 18.dp.toPx()
                    val desiredX = cx + (bodyW / 2f) + 6.dp.toPx()
                    val tagX = min(desiredX, chartW - tagW - 4.dp.toPx())
                    val tagY = (yClose - tagH / 2f).coerceIn(4.dp.toPx(), mainChartH - tagH - 4.dp.toPx())

                    drawRoundRect(
                        color = col.copy(alpha = 0.92f),
                        topLeft = Offset(tagX, tagY),
                        size = Size(tagW, tagH),
                        cornerRadius = CornerRadius(5f, 5f)
                    )
                    drawContext.canvas.nativeCanvas.drawText(
                        candleCountdownLabel,
                        tagX + 7.dp.toPx(),
                        tagY + 12.5.dp.toPx(),
                        badgeTextPaint
                    )
                }
            }
        } else {
            val linePath = Path()
            val fillPath = Path()
            val points = series.mapIndexed { i, p -> Offset(i * stepX, toY(p)) }

            if (points.isNotEmpty()) {
                linePath.moveTo(points.first().x, points.first().y)
                fillPath.moveTo(points.first().x, mainChartH)
                fillPath.lineTo(points.first().x, points.first().y)

                for (i in 0 until points.lastIndex) {
                    val p0 = points[i]
                    val p1 = points[i + 1]
                    val midX = (p0.x + p1.x) * 0.5f
                    val midY = (p0.y + p1.y) * 0.5f
                    linePath.quadraticTo(p0.x, p0.y, midX, midY)
                    fillPath.quadraticTo(p0.x, p0.y, midX, midY)
                }

                val lastPt = points.last()
                linePath.lineTo(lastPt.x, lastPt.y)
                fillPath.lineTo(lastPt.x, lastPt.y)
                fillPath.lineTo(lastPt.x, mainChartH)
                fillPath.close()
            }

            if (chartMode == ChartMode.AREA) {
                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(listOf(QxBlue.copy(alpha = 0.35f), Color.Transparent))
                )
            }
            drawPath(linePath, QxBlue, style = Stroke(width = 3f, cap = StrokeCap.Round))
        }

        when (activeDrawingTool) {
            DrawingTool.TRENDLINE -> {
                val pStart = series.firstOrNull() ?: currentPrice
                val pEnd = series.lastOrNull() ?: currentPrice
                drawLine(
                    color = QxCyan,
                    start = Offset(chartW * 0.12f, toY(pStart)),
                    end = Offset(chartW * 0.92f, toY(pEnd)),
                    strokeWidth = 2.5f
                )
            }
            DrawingTool.HORIZ_LINE -> {
                val levelY = toY((minVal + maxVal) * 0.5)
                drawLine(
                    color = QxYellow,
                    start = Offset(0f, levelY),
                    end = Offset(chartW, levelY),
                    strokeWidth = 2f
                )
            }
            DrawingTool.NONE -> Unit
        }

        if (showAlligator && series.size >= 5) {
            val jawPath = Path()
            val teethPath = Path()
            val lipsPath = Path()
            series.forEachIndexed { i, _ ->
                val x = i * stepX
                val jawAvg = series.subList(max(0, i - 6), i + 1).average()
                val teethAvg = series.subList(max(0, i - 3), i + 1).average()
                val lipsAvg = series.subList(max(0, i - 1), i + 1).average()
                val yJaw = toY(jawAvg)
                val yTeeth = toY(teethAvg)
                val yLips = toY(lipsAvg)
                if (i == 0) {
                    jawPath.moveTo(x, yJaw)
                    teethPath.moveTo(x, yTeeth)
                    lipsPath.moveTo(x, yLips)
                } else {
                    jawPath.lineTo(x, yJaw)
                    teethPath.lineTo(x, yTeeth)
                    lipsPath.lineTo(x, yLips)
                }
            }
            drawPath(jawPath, QxCyan, style = Stroke(width = 2.2f, cap = StrokeCap.Round))
            drawPath(teethPath, QxRed, style = Stroke(width = 2f, cap = StrokeCap.Round))
            drawPath(lipsPath, QxYellow, style = Stroke(width = 2f, cap = StrokeCap.Round))
        }

        pendingOrders.forEach { po ->
            val py = toY(po.targetPrice)
            drawLine(QxYellow, Offset(0f, py), Offset(chartW, py), 1.5f, pathEffect = dash)
        }

        activeTrades.forEachIndexed { idx, tr ->
            val ey = toY(tr.entryPrice)
            val tradeColor = if (tr.direction == "BUY") QxGreen else QxRed
            drawLine(tradeColor, Offset(0f, ey), Offset(chartW, ey), 2f)

            val pillX = (startX - 38.dp.toPx()) + (idx * 6.dp.toPx())
            val pillY = ey - 11.dp.toPx()
            drawRoundRect(
                color = tradeColor,
                topLeft = Offset(pillX, pillY),
                size = Size(76.dp.toPx(), 20.dp.toPx()),
                cornerRadius = CornerRadius(6f, 6f)
            )
            drawContext.canvas.nativeCanvas.drawText(
                "$${tr.amount.toInt()} • 00:${String.format(Locale.US, "%02d", tr.remainingSec)}",
                pillX + 6.dp.toPx(),
                pillY + 14.dp.toPx(),
                badgeTextPaint
            )
        }

        val curY = toY(currentPrice)
        drawLine(QxBlue.copy(alpha = 0.8f), Offset(0f, curY), Offset(chartW, curY), 1.5f, pathEffect = dash)
        drawRoundRect(
            color = QxBlue,
            topLeft = Offset(chartW + 3.dp.toPx(), curY - 11.dp.toPx()),
            size = Size(rightAxisWidth - 6.dp.toPx(), 22.dp.toPx()),
            cornerRadius = CornerRadius(5f, 5f)
        )
        drawContext.canvas.nativeCanvas.drawText(
            formatPrice(currentPrice, initialPrice),
            chartW + 6.dp.toPx(),
            curY + 4.dp.toPx(),
            badgeTextPaint
        )

        if (showRsi && series.size >= 6) {
            drawLine(QxBorder, Offset(0f, rsiTop), Offset(size.width, rsiTop), 1f)
            val y70 = rsiTop + rsiH * 0.25f
            val y30 = rsiTop + rsiH * 0.75f
            drawLine(QxTextMuted.copy(alpha = 0.25f), Offset(0f, y70), Offset(chartW, y70), 1f, pathEffect = dash)
            drawLine(QxTextMuted.copy(alpha = 0.25f), Offset(0f, y30), Offset(chartW, y30), 1f, pathEffect = dash)

            val rsiPath = Path()
            series.forEachIndexed { i, _ ->
                val x = i * stepX
                val startIdx = max(1, i - 6)
                var gain = 0.0
                var loss = 0.0
                for (k in startIdx..i) {
                    val diff = series[k] - series[k - 1]
                    if (diff >= 0) gain += diff else loss -= diff
                }
                val rsiVal = if (gain + loss == 0.0) 50.0 else (gain / (gain + loss)) * 100.0
                val ry = rsiTop + rsiH * (1f - (rsiVal / 100.0).toFloat().coerceIn(0.05f, 0.95f))
                if (i == 0) rsiPath.moveTo(x, ry) else rsiPath.lineTo(x, ry)
            }
            drawPath(rsiPath, QxGreen, style = Stroke(width = 2f, cap = StrokeCap.Round))
        }
    }
}
