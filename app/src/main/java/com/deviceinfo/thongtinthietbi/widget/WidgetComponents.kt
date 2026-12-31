package com.deviceinfo.thongtinthietbi.widget

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceModifier
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.cornerRadius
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
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.deviceinfo.thongtinthietbi.MainActivity

val WidgetBg = ColorProvider(Color(0xFFFFFFFF))
val WidgetGreen = ColorProvider(Color(0xFF2E7D32))
val WidgetDark = ColorProvider(Color(0xFF1A1C1A))
val WidgetMuted = ColorProvider(Color(0xFF5F6368))

@Composable
fun WidgetCard(
    title: String,
    subtitle: String = "",
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(WidgetBg)
            .cornerRadius(18.dp)
            .clickable(actionStartActivity<MainActivity>())
            .padding(14.dp),
        verticalAlignment = Alignment.Top
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            horizontalAlignment = Alignment.Start,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = TextStyle(color = WidgetGreen, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            )
            if (subtitle.isNotEmpty()) {
                Spacer(modifier = GlanceModifier.defaultWeight())
                Text(
                    text = subtitle,
                    style = TextStyle(color = WidgetMuted, fontSize = 11.sp)
                )
            }
        }
        Spacer(modifier = GlanceModifier.height(6.dp))
        content()
    }
}

@Composable
fun WidgetMetricRow(label: String, value: String) {
    Row(
        modifier = GlanceModifier.fillMaxWidth().padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = TextStyle(color = WidgetMuted, fontSize = 12.sp)
        )
        Spacer(modifier = GlanceModifier.defaultWeight())
        Text(
            text = value,
            style = TextStyle(color = WidgetDark, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        )
    }
}
