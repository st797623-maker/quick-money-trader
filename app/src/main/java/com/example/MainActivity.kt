package com.example.quickmoneytrader

import android.graphics.Paint
import android.graphics.Typeface
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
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

enum class ChartMode(val label: String) {
    LINE("Line"),
    CANDLE("Candle"),
    AREA("Area")
}

enum class CandleTimeframe(val label: String, val tickStepSec: Int) {
    S5("5s", 2),
    S10("10s", 3),
    M1("1m", 5),
    M5("5m", 8),
    H1("1h", 12)
}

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
)

data class PendingOrderItem(
    val id: Int,
    val pair: String,
    val direction: String,
    val amount: Double,
    val targetPrice: Double,
    val durationSec: Int
)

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
                text = "Loading market terminal...",
                color = QxTextMuted,
                fontSize = 12.sp,
                modifier = Modifier.alpha(pulseAlpha)
            )
        }
    }
}

private fun generateCandles(basePrice: Double, stepScale: Double): List<CandleBar> {
    val list = mutableListOf<CandleBar>()
    var open = basePrice
    val now = System.currentTimeMillis()
    val count = 28
    for (i in 0 until count) {
        val vol = (if (basePrice < 10) 0.0012 else 0.32) * stepScale
        val close = max(0.01, open + Random.nextDouble(-vol, vol))
        val high = max(open, close) + Random.nextDouble(0.0, vol * 0.7)
        val low = max(0.01, min(open, close) - Random.nextDouble(0.0, vol * 0.7))
        val ts = now - (count - i) * 8000L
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

// Floating P&L estimate for a running binary/digital trade based on current vs entry price
private fun estimateFloatingPnl(trade: TradeItem, currentPrice: Double): Double {
    val diff = currentPrice - trade.entryPrice
    val isInProfit = if (trade.direction == "BUY") diff > 0.0 else diff < 0.0
    val maxProfit = trade.amount * (trade.payoutPct / 100.0)
    val scale = (abs(diff) / max(0.0001, trade.entryPrice * 0.0015)).coerceIn(0.15, 1.0)
    return if (isInProfit) maxProfit * scale else -(trade.amount * scale)
}

@Composable
fun QuotexTerminalScreen() {
    val pairs = listOf(
        Triple("USD/NGN (OTC)", 93, 1379.15),
        Triple("EUR/USD (OTC)", 88, 1.08450),
        Triple("BTC/USD (OTC)", 91, 96420.50),
        Triple("GOLD (OTC)", 85, 2654.80)
    )

    var selectedPairIdx by remember { mutableIntStateOf(0) }
    val pairName = pairs[selectedPairIdx].first
    val payoutPct = pairs[selectedPairIdx].second
    val initialPrice = pairs[selectedPairIdx].third

    var isLiveAccount by remember { mutableStateOf(true) }
    var liveBalance by remember { mutableDoubleStateOf(1000.00) }
    var demoBalance by remember { mutableDoubleStateOf(10000.00) }
    val currentBalance = if (isLiveAccount) liveBalance else demoBalance

    fun updateBalance(delta: Double) {
        if (isLiveAccount) liveBalance = max(0.0, liveBalance + delta)
        else demoBalance = max(0.0, demoBalance + delta)
    }

    var investment by remember { mutableDoubleStateOf(100.0) }
    var pendingTrade by remember { mutableStateOf(false) }
    var pendingOffsetPct by remember { mutableDoubleStateOf(0.05) }
    var timerSec by remember { mutableIntStateOf(60) }
    var selectedNavTab by remember { mutableIntStateOf(0) }

    var chartMode by remember { mutableStateOf(ChartMode.CANDLE) }
    var selectedTimeframe by remember { mutableStateOf(CandleTimeframe.S5) }
    var candleTick by remember { mutableIntStateOf(0) }

    var showChartToolbar by remember { mutableStateOf(false) }
    var showAlligator by remember { mutableStateOf(true) }
    var showRsi by remember { mutableStateOf(true) }
    var showDepositDialog by remember { mutableStateOf(false) }
    var showTradesSheet by remember { mutableStateOf(false) }
    var showLiveMonitorPopup by remember { mutableStateOf(false) }

    val candles = remember(selectedPairIdx, selectedTimeframe) {
        val scale = when (selectedTimeframe) {
            CandleTimeframe.S5 -> 1.0
            CandleTimeframe.S10 -> 1.25
            CandleTimeframe.M1 -> 1.6
            CandleTimeframe.M5 -> 2.1
            CandleTimeframe.H1 -> 2.8
        }
        mutableStateListOf<CandleBar>().apply {
            addAll(generateCandles(initialPrice, scale))
        }
    }

    val priceSeries = remember(selectedPairIdx) {
        mutableStateListOf<Double>().apply {
            var p = initialPrice
            repeat(32) {
                val step = if (initialPrice < 10) 0.0005 else 0.18
                p = max(0.01, p + Random.nextDouble(-step, step))
                add(p)
            }
        }
    }

    var nextTradeId by remember { mutableIntStateOf(1) }
    val activeTrades = remember { mutableStateListOf<TradeItem>() }
    val closedTrades = remember { mutableStateListOf<TradeItem>() }
    val pendingOrders = remember { mutableStateListOf<PendingOrderItem>() }
    var lastResultBanner by remember { mutableStateOf<String?>(null) }

    val timeFmt = remember { SimpleDateFormat("HH:mm:ss", Locale.US) }

    LaunchedEffect(selectedPairIdx, selectedTimeframe) {
        candleTick = 0
        while (true) {
            delay(1000L)
            val prevPrice = priceSeries.lastOrNull() ?: initialPrice
            val unitMove = if (initialPrice < 10) 0.00045 else 0.16
            val nextPrice = max(0.01, prevPrice + Random.nextDouble(-unitMove, unitMove))
            priceSeries.add(nextPrice)
            if (priceSeries.size > 44) priceSeries.removeAt(0)

            if (candles.isNotEmpty()) {
                val lastBar = candles.last()
                val updated = lastBar.copy(
                    high = max(lastBar.high, nextPrice),
                    low = min(lastBar.low, nextPrice),
                    close = nextPrice
                )
                candles[candles.lastIndex] = updated

                candleTick++
                if (candleTick >= selectedTimeframe.tickStepSec) {
                    candleTick = 0
                    val newOpen = updated.close
                    val newClose = max(0.01, newOpen + Random.nextDouble(-unitMove * 0.7, unitMove * 0.7))
                    val newHigh = max(newOpen, newClose) + Random.nextDouble(0.0, unitMove * 0.5)
                    val newLow = max(0.01, min(newOpen, newClose) - Random.nextDouble(0.0, unitMove * 0.5))
                    candles.add(CandleBar(newOpen, newHigh, newLow, newClose, System.currentTimeMillis()))
                    if (candles.size > 30) candles.removeAt(0)
                }
            }

            val triggeredPending = pendingOrders.filter { po ->
                po.pair == pairName && (
                    (po.direction == "BUY" && nextPrice >= po.targetPrice) ||
                    (po.direction == "SELL" && nextPrice <= po.targetPrice)
                )
            }
            triggeredPending.forEach { po ->
                pendingOrders.remove(po)
                activeTrades.add(
                    TradeItem(
                        id = po.id,
                        pair = po.pair,
                        direction = po.direction,
                        amount = po.amount,
                        payoutPct = payoutPct,
                        entryPrice = nextPrice,
                        remainingSec = min(po.durationSec, 20),
                        timeLabel = timeFmt.format(Date())
                    )
                )
            }

            val toClose = mutableListOf<TradeItem>()
            for (i in activeTrades.indices) {
                val tr = activeTrades[i]
                if (tr.remainingSec <= 1) {
                    val won = if (tr.direction == "BUY") nextPrice > tr.entryPrice else nextPrice < tr.entryPrice
                    val totalReturn = if (won) tr.amount * (1.0 + tr.payoutPct / 100.0) else 0.0
                    if (won) updateBalance(totalReturn)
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
                        String.format(Locale.US, "%s LOSS -$%.2f", tr.direction, tr.amount)
                    }
                } else {
                    activeTrades[i] = tr.copy(remainingSec = tr.remainingSec - 1)
                }
            }
            activeTrades.removeAll(toClose)
        }
    }

    val currentPrice = priceSeries.lastOrNull() ?: initialPrice
    val payoutAmount = investment * (1.0 + payoutPct / 100.0)
    val totalFloatingPnl = activeTrades.sumOf { estimateFloatingPnl(it, currentPrice) }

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
                        showAlligator = showAlligator,
                        showRsi = showRsi,
                        activeTrades = activeTrades.filter { it.pair == pairName },
                        pendingOrders = pendingOrders.filter { it.pair == pairName },
                        currentPrice = currentPrice,
                        initialPrice = initialPrice
                    )

                    // Top-left FX & Indicator chips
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
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(QxPanelBg.copy(alpha = 0.92f))
                                    .border(1.dp, QxBorder, RoundedCornerShape(6.dp))
                                    .clickable { showChartToolbar = !showChartToolbar }
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text("FX", color = QxYellow, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                Text(selectedTimeframe.label, color = Color.White, fontSize = 11.sp)
                            }

                            if (showAlligator) {
                                Text(
                                    text = "ALLIGATOR  10  8  3  ×",
                                    color = Color.White,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(QxPanelBg.copy(alpha = 0.85f))
                                        .clickable { showAlligator = false }
                                        .padding(horizontal = 7.dp, vertical = 4.dp)
                                )
                            }
                        }

                        if (showChartToolbar) {
                            Column(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(QxPanelBg)
                                    .border(1.dp, QxBorder, RoundedCornerShape(8.dp))
                                    .padding(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    ChartMode.entries.forEach { mode ->
                                        val active = mode == chartMode
                                        Text(
                                            text = mode.label,
                                            color = if (active) Color.White else QxTextMuted,
                                            fontSize = 11.sp,
                                            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(5.dp))
                                                .background(if (active) QxBlue else QxInputBg)
                                                .clickable { chartMode = mode }
                                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    CandleTimeframe.entries.forEach { tf ->
                                        val active = tf == selectedTimeframe
                                        Text(
                                            text = tf.label,
                                            color = if (active) Color.White else QxTextMuted,
                                            fontSize = 10.sp,
                                            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(5.dp))
                                                .background(if (active) QxBlue else QxInputBg)
                                                .clickable { selectedTimeframe = tf }
                                                .padding(horizontal = 7.dp, vertical = 4.dp)
                                        )
                                    }
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text(
                                        text = if (showAlligator) "Alligator: ON" else "Alligator: OFF",
                                        color = if (showAlligator) QxGreen else QxTextMuted,
                                        fontSize = 10.sp,
                                        modifier = Modifier.clickable { showAlligator = !showAlligator }
                                    )
                                    Text(
                                        text = if (showRsi) "RSI (14): ON" else "RSI (14): OFF",
                                        color = if (showRsi) QxGreen else QxTextMuted,
                                        fontSize = 10.sp,
                                        modifier = Modifier.clickable { showRsi = !showRsi }
                                    )
                                }
                            }
                        }
                    }

                    // Small Live P&L + Timer Monitor Chip (Top-Right before price axis)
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
                                    totalFloatingPnl >= 0 -> QxGreen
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
                            val pnlColor = if (totalFloatingPnl >= 0) QxGreen else QxRed
                            val sign = if (totalFloatingPnl >= 0) "+" else "-"
                            Text(
                                text = "$sign$${String.format(Locale.US, "%.1f", abs(totalFloatingPnl))}",
                                color = pnlColor,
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
                                text = "Live P&L",
                                color = QxTextMuted,
                                fontSize = 10.sp
                            )
                        }
                    }

                    // Compact Live Active Trades Overlay Card when small icon is tapped
                    if (showLiveMonitorPopup) {
                        Column(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 38.dp, end = 64.dp)
                                .width(220.dp)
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
                                    val pnl = estimateFloatingPnl(tr, currentPrice)
                                    val isPos = pnl >= 0.0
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
                                                text = "${tr.direction} • $${tr.amount.toInt()}",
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
                                        Text(
                                            text = "${if (isPos) "+" else "-"}$${String.format(Locale.US, "%.2f", abs(pnl))}",
                                            color = if (isPos) QxGreen else QxRed,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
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
                                .clickable { showChartToolbar = !showChartToolbar },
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

                    lastResultBanner?.let { banner ->
                        Text(
                            text = banner,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 38.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .background(if (banner.contains("WIN")) QxGreen else QxRed)
                                .clickable { lastResultBanner = null }
                                .padding(horizontal = 14.dp, vertical = 5.dp)
                        )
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
                            modifier = Modifier.clickable {
                                selectedPairIdx = (selectedPairIdx + 1) % pairs.size
                            },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("🌐", fontSize = 14.sp)
                            Text(
                                text = pairName,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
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
                        Button(
                            onClick = {
                                if (currentBalance >= investment && investment > 0.0) {
                                    updateBalance(-investment)
                                    lastResultBanner = null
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
                                    lastResultBanner = null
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
                    InfoCard("1. Live vs Demo Account", "Top bar se kisi bhi waqt Live aur Demo ($10,000) account ke beech switch karein.")
                    InfoCard("2. Live P&L Icon", "Chart ke upar `⚡` icon par tap karke har active trade ka live profit/loss aur remaining time dekhein.")
                    InfoCard("3. Pending Trade", "Pending Trade ON karne par order aapke set target price par pahunchte hi execute hota hai.")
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
                    InfoCard("Weekend OTC Sprint", "Prize Pool: $5,000 • Top 20 traders win cash rewards")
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
                val pnl = estimateFloatingPnl(tr, currentPrice)
                val isPos = pnl >= 0.0
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(QxInputBg)
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("${tr.pair} • ${tr.direction}", color = if (tr.direction == "BUY") QxGreen else QxRed, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text("Entry: ${formatPrice(tr.entryPrice, tr.entryPrice)}", color = QxTextMuted, fontSize = 11.sp)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "${if (isPos) "+" else "-"}$${String.format(Locale.US, "%.2f", abs(pnl))}",
                            color = if (isPos) QxGreen else QxRed,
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
                        Text("${tr.pair} • ${tr.direction} (${tr.timeLabel})", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Text("Entry: ${formatPrice(tr.entryPrice, tr.entryPrice)}", color = QxTextMuted, fontSize = 11.sp)
                    }
                    Text(
                        text = if (won) "+$${String.format(Locale.US, "%.2f", tr.returnAmount)}" else "-$${String.format(Locale.US, "%.2f", tr.amount)}",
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
    showAlligator: Boolean,
    showRsi: Boolean,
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

    Canvas(modifier = Modifier.fillMaxSize()) {
        val rightAxisWidth = size.width * 0.18f
        val chartW = size.width - rightAxisWidth
        val timeAxisH = 26.dp.toPx()
        val usableH = size.height - timeAxisH
        val mainChartH = if (showRsi) usableH * 0.76f else usableH
        val rsiTop = mainChartH + 6.dp.toPx()
        val rsiH = usableH - rsiTop

        val minVal = if (chartMode == ChartMode.CANDLE && candles.isNotEmpty()) {
            candles.minOf { it.low }
        } else {
            series.minOrNull() ?: 0.0
        }
        val maxVal = if (chartMode == ChartMode.CANDLE && candles.isNotEmpty()) {
            candles.maxOf { it.high }
        } else {
            series.maxOrNull() ?: 1.0
        }
        val span = max(0.0001, maxVal - minVal)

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
            }
        } else {
            val linePath = Path()
            val fillPath = Path()
            series.forEachIndexed { i, p ->
                val x = i * stepX
                val y = toY(p)
                if (i == 0) {
                    linePath.moveTo(x, y)
                    fillPath.moveTo(x, mainChartH)
                    fillPath.lineTo(x, y)
                } else {
                    linePath.lineTo(x, y)
                    fillPath.lineTo(x, y)
                }
                if (i == series.lastIndex) {
                    fillPath.lineTo(x, mainChartH)
                    fillPath.close()
                }
            }
            if (chartMode == ChartMode.AREA) {
                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(listOf(QxBlue.copy(alpha = 0.35f), Color.Transparent))
                )
            }
            drawPath(linePath, QxBlue, style = Stroke(width = 3f))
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
            drawPath(jawPath, QxCyan, style = Stroke(width = 2.2f))
            drawPath(teethPath, QxRed, style = Stroke(width = 2f))
            drawPath(lipsPath, QxYellow, style = Stroke(width = 2f))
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
            drawPath(rsiPath, QxGreen, style = Stroke(width = 2f))
        }
    }
}
