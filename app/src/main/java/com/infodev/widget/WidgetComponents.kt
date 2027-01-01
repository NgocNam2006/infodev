package com.infodev.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.ColumnScope
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.infodev.MainActivity
import com.infodev.data.AppPrefs

val WidgetBg = ColorProvider(Color(0xFF0D1117))
val WidgetModuleBg = ColorProvider(Color(0xFF161E2E))
val WidgetCyan = ColorProvider(Color(0xFF00E5FF))
val WidgetEmerald = ColorProvider(Color(0xFF10B981))
val WidgetAmber = ColorProvider(Color(0xFFF59E0B))
val WidgetViolet = ColorProvider(Color(0xFF8B5CF6))
val WidgetRose = ColorProvider(Color(0xFFF43F5E))
val WidgetDark = ColorProvider(Color(0xFFF1F5F9))
val WidgetMuted = ColorProvider(Color(0xFF94A3B8))

suspend fun refreshAllInfoDevWidgets(context: Context) {
    DeviceInfoWidget().updateAll(context)
    BatteryWidget().updateAll(context)
    CpuWidget().updateAll(context)
    MemoryWidget().updateAll(context)
    NetworkWidget().updateAll(context)
    OverviewWidget().updateAll(context)
    TerminalWidget().updateAll(context)
    RamRingWidget().updateAll(context)
    BentoOverviewWidget().updateAll(context)
    GameBoosterWidget().updateAll(context)
}

class RefreshAllWidgetsAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        refreshAllInfoDevWidgets(context)
    }
}

@Composable
fun WidgetCard(
    title: String,
    subtitle: String = "",
    accent: ColorProvider = WidgetCyan,
    content: @Composable ColumnScope.() -> Unit
) {
    val ctx = LocalContext.current
    val appCfg = AppPrefs.load(ctx)
    val bgAlpha = (appCfg.widgetBgAlpha / 100f).coerceIn(0.35f, 1f)
    val dynamicBg = ColorProvider(
        (if (appCfg.amoledPureBlack) Color(0xFF000000) else Color(0xFF0D1117)).copy(alpha = bgAlpha)
    )
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(dynamicBg)
            .cornerRadius(18.dp)
            .clickable(actionStartActivity<MainActivity>())
            .padding(10.dp),
        verticalAlignment = Alignment.Top
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            horizontalAlignment = Alignment.Start,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title.uppercase(),
                style = TextStyle(color = accent, fontSize = 10.sp, fontWeight = FontWeight.Bold),
                maxLines = 1
            )
            Spacer(modifier = GlanceModifier.defaultWeight())
            if (subtitle.isNotEmpty()) {
                Text(
                    text = subtitle,
                    style = TextStyle(color = WidgetMuted, fontSize = 9.sp, fontWeight = FontWeight.Medium),
                    maxLines = 1
                )
                Spacer(modifier = GlanceModifier.width(4.dp))
            }
            Text(
                text = "↻",
                style = TextStyle(color = accent, fontSize = 12.sp, fontWeight = FontWeight.Bold),
                modifier = GlanceModifier
                    .background(WidgetModuleBg)
                    .cornerRadius(6.dp)
                    .clickable(actionRunCallback<RefreshAllWidgetsAction>())
                    .padding(horizontal = 5.dp, vertical = 1.dp)
            )
        }
        Spacer(modifier = GlanceModifier.height(6.dp))
        content()
    }
}

@Composable
fun WidgetModuleTile(
    label: String,
    value: String,
    valueColor: ColorProvider = WidgetDark,
    modifier: GlanceModifier = GlanceModifier
) {
    Column(
        modifier = modifier
            .background(WidgetModuleBg)
            .cornerRadius(10.dp)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label.uppercase(),
            style = TextStyle(color = WidgetMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold),
            maxLines = 1
        )
        Spacer(modifier = GlanceModifier.height(2.dp))
        Text(
            text = value,
            style = TextStyle(color = valueColor, fontSize = 11.sp, fontWeight = FontWeight.Bold),
            maxLines = 2
        )
    }
}

@Composable
fun WidgetModuleRow(
    leftLabel: String,
    leftValue: String,
    leftColor: ColorProvider = WidgetDark,
    rightLabel: String,
    rightValue: String,
    rightColor: ColorProvider = WidgetDark
) {
    Row(modifier = GlanceModifier.fillMaxWidth()) {
        WidgetModuleTile(
            label = leftLabel,
            value = leftValue,
            valueColor = leftColor,
            modifier = GlanceModifier.defaultWeight()
        )
        Spacer(modifier = GlanceModifier.width(6.dp))
        WidgetModuleTile(
            label = rightLabel,
            value = rightValue,
            valueColor = rightColor,
            modifier = GlanceModifier.defaultWeight()
        )
    }
}
