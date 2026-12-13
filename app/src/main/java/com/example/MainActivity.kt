package com.example.quickmoneytrader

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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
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
    S5("5s", 1),
    S10("10s", 2),
    M1("1m", 3),
    M5("5m", 4),
    H1("1h", 5)
}

data class CandleBar(
    val open: Double,
    val high: Double,
    val low: Double,
    val close: Double
)

data class ActiveTradeOverlay(
    val direction: String,
    val amount: Double,
    val entryPrice: Double,
    val remainingSec: Int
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
                    delay(2000L)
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
                    .size(210.dp)
                    .clip(RoundedCornerShape(48.dp))
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0xFF282F42), SplashCardBg)
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(168.dp)) {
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
    repeat(24) {
        val vol = 0.28 * stepScale
        val close = max(0.05, open + Random.nextDouble(-vol, vol))
        val high = max(open, close) + Random.nextDouble(0.0, vol * 0.75)
        val low = max(0.02, min(open, close) - Random.nextDouble(0.0, vol * 0.75))
        list.add(CandleBar(open = open, high = high, low = low, close = close))
        open = close
    }
    return list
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
    var balance by remember { mutableDoubleStateOf(1000.00) }
    var investment by remember { mutableDoubleStateOf(1000.0) }
    var pendingTrade by remember { mutableStateOf(false) }
    var timerSec by remember { mutableIntStateOf(60) }
    var selectedNavTab by remember { mutableIntStateOf(0) }

    var chartMode by remember { mutableStateOf(ChartMode.CANDLE) }
    var selectedTimeframe by remember { mutableStateOf(CandleTimeframe.S5) }
    var candleTick by remember { mutableIntStateOf(0) }

    var showChartToolbar by remember { mutableStateOf(false) }
    var showAlligator by remember { mutableStateOf(true) }
    var showRsi by remember { mutableStateOf(true) }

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
            repeat(30) {
                p = max(0.02, p + Random.nextDouble(-0.18, 0.18))
                add(p)
            }
        }
    }

    var activeTrade by remember { mutableStateOf<ActiveTradeOverlay?>(null) }
    var lastResultBanner by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(selectedPairIdx, selectedTimeframe) {
        candleTick = 0
        while (true) {
            delay(1000L)
            val prevPrice = priceSeries.lastOrNull() ?: initialPrice
            val unitMove = if (initialPrice < 10) 0.0004 else 0.14
            val nextPrice = max(0.02, prevPrice + Random.nextDouble(-unitMove, unitMove))
            priceSeries.add(nextPrice)
            if (priceSeries.size > 40) priceSeries.removeAt(0)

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
                    val newClose = max(0.02, newOpen + Random.nextDouble(-unitMove * 0.7, unitMove * 0.7))
                    val newHigh = max(newOpen, newClose) + Random.nextDouble(0.0, unitMove * 0.5)
                    val newLow = max(0.02, min(newOpen, newClose) - Random.nextDouble(0.0, unitMove * 0.5))
                    candles.add(CandleBar(newOpen, newHigh, newLow, newClose))
                    if (candles.size > 26) candles.removeAt(0)
                }
            }

            activeTrade?.let { tr ->
                if (tr.remainingSec <= 1) {
                    val won = if (tr.direction == "BUY") nextPrice > tr.entryPrice else nextPrice < tr.entryPrice
                    val totalReturn = if (won) tr.amount * (1.0 + payoutPct / 100.0) else 0.0
                    if (won) balance += totalReturn
                    lastResultBanner = if (won) {
                        String.format(Locale.US, "WIN +$%.2f", totalReturn)
                    } else {
                        String.format(Locale.US, "LOSS -$%.2f", tr.amount)
                    }
                    activeTrade = null
                } else {
                    activeTrade = tr.copy(remainingSec = tr.remainingSec - 1)
                }
            }
        }
    }

    val currentPrice = priceSeries.lastOrNull() ?: initialPrice
    val payoutAmount = investment * (1.0 + payoutPct / 100.0)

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
                    .clickable {
                        isLiveAccount = !isLiveAccount
                        balance = if (isLiveAccount) 1000.00 else 10000.00
                    }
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
                    text = String.format(Locale.US, "$%.2f", balance),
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
                Box(contentAlignment = Alignment.TopEnd) {
                    Text(
                        text = "🔔",
                        fontSize = 17.sp,
                        modifier = Modifier.padding(4.dp)
                    )
                    Box(
                        modifier = Modifier
                            .size(15.dp)
                            .clip(CircleShape)
                            .background(QxRed),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("5", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    }
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(QxGreen)
                        .clickable { balance += 500.0 }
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

        // Chart + Left Floating Tools + Right Price Axis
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
                activeTrade = activeTrade,
                currentPrice = currentPrice,
                initialPrice = initialPrice
            )

            // Top-left indicator & chart mode bar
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
                    // Indicator (FX) Icon Button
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
                        Canvas(modifier = Modifier.size(14.dp)) {
                            val w = size.width
                            val h = size.height
                            drawRect(QxTextMuted, Offset(w * 0.1f, h * 0.55f), Size(w * 0.16f, h * 0.35f))
                            drawRect(QxTextMuted, Offset(w * 0.42f, h * 0.35f), Size(w * 0.16f, h * 0.55f))
                            drawRect(QxTextMuted, Offset(w * 0.74f, h * 0.2f), Size(w * 0.16f, h * 0.7f))
                            drawLine(QxYellow, Offset(w * 0.1f, h * 0.45f), Offset(w * 0.9f, h * 0.15f), 2.5f)
                        }
                        Text("FX", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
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

                        if (chartMode == ChartMode.CANDLE) {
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
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = if (showAlligator) "Alligator: ON" else "Alligator: OFF",
                                color = if (showAlligator) QxGreen else QxTextMuted,
                                fontSize = 10.sp,
                                modifier = Modifier.clickable { showAlligator = !showAlligator }
                            )
                            Text(
                                text = if (showRsi) "RSI: ON" else "RSI: OFF",
                                color = if (showRsi) QxGreen else QxTextMuted,
                                fontSize = 10.sp,
                                modifier = Modifier.clickable { showRsi = !showRsi }
                            )
                        }
                    }
                }
            }

            // Left Floating Action Icons (matching screenshot)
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
                        .size(34.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(QxPanelBg.copy(alpha = 0.9f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text("💼", fontSize = 15.sp)
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF1B356B))
                        .border(1.dp, QxBlue, RoundedCornerShape(8.dp))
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

            // Trade Result Toast Pill if present
            lastResultBanner?.let { banner ->
                Text(
                    text = banner,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 8.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(if (banner.startsWith("WIN")) QxGreen else QxRed)
                        .clickable { lastResultBanner = null }
                        .padding(horizontal = 14.dp, vertical = 5.dp)
                )
            }
        }

        // Bottom Order Controls Panel (Asset, Timer, Investment, Payout, Buy/Sell)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(QxPanelBg)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Pair & Payout + PENDING TRADE toggle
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
                        color = QxTextMuted,
                        fontWeight = FontWeight.SemiBold,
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
                        color = QxBlue,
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

            // Timer & Investment Inputs
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Timer Box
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
                        text = String.format(Locale.US, "%02d:%02d:%02d", timerSec / 3600, (timerSec % 3600) / 60, timerSec % 60),
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }

                // Investment Box (- / +)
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
                                if (investment + 10.0 <= balance) investment += 10.0
                            }
                        )
                    }
                    Text(
                        text = "SWITCH",
                        color = QxBlue,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .padding(top = 2.dp)
                    )
                }
            }

            // Payout Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Payout", color = QxTextMuted, fontSize = 12.sp)
                Text(
                    text = String.format(Locale.US, "%.0f $", payoutAmount),
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
            }

            // Buy (Green) & Sell (Red) Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        if (balance >= investment && investment > 0.0) {
                            balance -= investment
                            lastResultBanner = null
                            activeTrade = ActiveTradeOverlay(
                                direction = "BUY",
                                amount = investment,
                                entryPrice = currentPrice,
                                remainingSec = min(timerSec, 15)
                            )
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
                        if (balance >= investment && investment > 0.0) {
                            balance -= investment
                            lastResultBanner = null
                            activeTrade = ActiveTradeOverlay(
                                direction = "SELL",
                                amount = investment,
                                entryPrice = currentPrice,
                                remainingSec = min(timerSec, 15)
                            )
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

        // Bottom Navigation Bar (5 icons)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(QxInputBg)
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val navIcons = listOf("📈", "❓", "👤", "🏆", "•••")
            navIcons.forEachIndexed { idx, icon ->
                val isSelected = idx == selectedNavTab
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { selectedNavTab = idx }
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = icon,
                        fontSize = 18.sp,
                        color = if (isSelected) Color.White else QxTextMuted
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
    activeTrade: ActiveTradeOverlay?,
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
        val rightAxisWidth = size.width * 0.16f
        val chartW = size.width - rightAxisWidth
        val mainChartH = if (showRsi) size.height * 0.74f else size.height * 0.90f
        val rsiTop = mainChartH + size.height * 0.04f
        val rsiH = size.height * 0.14f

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
            return mainChartH - (norm * (mainChartH * 0.76f) + mainChartH * 0.12f)
        }

        // Subtle Grid
        for (r in 1..4) {
            val gy = mainChartH * r / 5f
            drawLine(Color(0xFF22293B), Offset(0f, gy), Offset(chartW, gy), 1f)
        }
        for (c in 1..4) {
            val gx = chartW * c / 5f
            drawLine(Color(0xFF22293B), Offset(gx, 0f), Offset(gx, mainChartH), 1f)
        }

        // Vertical trade start & end dashed lines
        val startX = chartW * 0.52f
        val endX = chartW * 0.78f
        val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
        drawLine(Color.White.copy(alpha = 0.45f), Offset(startX, 0f), Offset(startX, mainChartH), 1.5f, pathEffect = dash)
        drawLine(Color.White.copy(alpha = 0.25f), Offset(endX, 0f), Offset(endX, mainChartH), 1.5f, pathEffect = dash)

        val count = if (chartMode == ChartMode.CANDLE && candles.isNotEmpty()) candles.size else series.size
        val stepX = chartW / max(1, count - 1)

        if (chartMode == ChartMode.CANDLE && candles.isNotEmpty()) {
            val bodyW = max(7f, min(24f, (chartW / candles.size) * 0.62f))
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

        // Alligator 3 lines (Jaw Cyan, Teeth Red, Lips Yellow)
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

        // Current Price Horizontal Dashed Line & Blue Badge on Right
        val curY = toY(currentPrice)
        drawLine(QxBlue.copy(alpha = 0.7f), Offset(0f, curY), Offset(chartW, curY), 1.5f, pathEffect = dash)
        drawRoundRect(
            color = QxBlue,
            topLeft = Offset(chartW + 4f, curY - 14f),
            size = Size(rightAxisWidth - 8f, 28f),
            cornerRadius = CornerRadius(6f, 6f)
        )

        // Optional RSI sub-chart at bottom
        if (showRsi && series.size >= 4) {
            drawLine(QxBorder, Offset(0f, rsiTop), Offset(size.width, rsiTop), 1f)
            val rsiPath = Path()
            series.forEachIndexed { i, p ->
                val x = i * stepX
                val wave = (((p - minVal) / span) * 0.7 + 0.15).toFloat().coerceIn(0.1f, 0.9f)
                val ry = rsiTop + rsiH * (1f - wave)
                if (i == 0) rsiPath.moveTo(x, ry) else rsiPath.lineTo(x, ry)
            }
            drawPath(rsiPath, QxGreen, style = Stroke(width = 2f))
        }

        // Active Trade countdown badge on chart
        activeTrade?.let { tr ->
            drawRoundRect(
                color = QxPanelBg,
                topLeft = Offset(startX - 24f, curY - 12f),
                size = Size(48f, 24f),
                cornerRadius = CornerRadius(5f, 5f)
            )
        }

        // Keep initialPrice referenced cleanly
        if (initialPrice < 0.0) {
            drawCircle(Color.Transparent, 1f, Offset.Zero)
        }
    }
}
