package com.example.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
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
import com.example.GitGlassApplication
import com.example.MainActivity
import kotlinx.coroutines.flow.first

class GitGlassWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.applicationContext as? GitGlassApplication
        val account = app?.container?.tokenStore?.activeAccount?.value
        val unreadCount = app?.container?.database?.notificationDao()?.observeAll()?.first()?.count { it.unread } ?: 0
        val recentRepo = app?.container?.database?.repoDao()?.observeRecent()?.first()?.firstOrNull()?.fullName
            ?: "No recent repo"

        provideContent {
            WidgetContent(
                login = account?.login ?: "Sign in",
                unreadCount = unreadCount,
                recentRepo = recentRepo,
                context = context
            )
        }
    }

    @Composable
    private fun WidgetContent(
        login: String,
        unreadCount: Int,
        recentRepo: String,
        context: Context
    ) {
        val launchIntent = Intent(context, MainActivity::class.java)
        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(Color(0xFF0C1222))
                .cornerRadius(20.dp)
                .padding(14.dp)
                .clickable(actionStartActivity(launchIntent)),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                horizontalAlignment = Alignment.Start,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "GitGlass · @$login",
                    style = TextStyle(
                        color = ColorProvider(Color(0xFFF8FAFC)),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
            Spacer(GlanceModifier.height(6.dp))
            Text(
                text = "Unread Inbox: $unreadCount",
                style = TextStyle(
                    color = ColorProvider(Color(0xFF60A5FA)),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
            )
            Spacer(GlanceModifier.height(4.dp))
            Text(
                text = "Latest: $recentRepo",
                style = TextStyle(
                    color = ColorProvider(Color(0xFFCBD5E1)),
                    fontSize = 12.sp
                ),
                maxLines = 1
            )
        }
    }
}

class GitGlassWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = GitGlassWidget()
}
