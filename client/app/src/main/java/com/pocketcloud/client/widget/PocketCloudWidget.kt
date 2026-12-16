package com.pocketcloud.client.widget

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.background
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.pocketcloud.client.MainActivity
import com.pocketcloud.client.data.local.AuthManager
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.isSuccess
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.util.concurrent.TimeUnit

// ─── Preference keys ─────────────────────────────────────────────────────────
private val KEY_ONLINE = booleanPreferencesKey("widget_online")
private val KEY_IP     = stringPreferencesKey("widget_ip")
private val KEY_UPTIME = stringPreferencesKey("widget_uptime")
private val KEY_CONN   = intPreferencesKey("widget_connections")

// ─── Colors (Compose Color — no android.graphics needed) ─────────────────────
private val COLOR_ONLINE_BG  = Color(0xFF1A73E8)
private val COLOR_OFFLINE_BG = Color(0xFF444444)
private val COLOR_DOT_ON     = Color(0xFF4CAF50)
private val COLOR_DOT_OFF    = Color(0xFFFF5252)
private val COLOR_WHITE      = Color.White

// ─── Widget ───────────────────────────────────────────────────────────────────
class PocketCloudWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        WidgetRefreshWorker.schedule(context)

        provideContent {
            val prefs  = currentState<Preferences>()
            val online = prefs[KEY_ONLINE] ?: false
            val ip     = prefs[KEY_IP]     ?: ""
            val uptime = prefs[KEY_UPTIME] ?: "—"
            val conns  = prefs[KEY_CONN]   ?: 0

            val bgColor  = if (online) COLOR_ONLINE_BG  else COLOR_OFFLINE_BG
            val dotColor = if (online) COLOR_DOT_ON     else COLOR_DOT_OFF

            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(ColorProvider(bgColor))
                    .clickable(actionStartActivity<MainActivity>())
                    .padding(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalAlignment   = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "PocketCloud",
                        style = TextStyle(
                            color      = ColorProvider(COLOR_WHITE),
                            fontSize   = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }

                Spacer(GlanceModifier.height(6.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = GlanceModifier
                            .width(8.dp)
                            .height(8.dp)
                            .cornerRadius(4.dp)
                            .background(ColorProvider(dotColor))
                    ) {}
                    Spacer(GlanceModifier.width(5.dp))
                    Text(
                        if (online) "Online" else "Offline",
                        style = TextStyle(
                            color    = ColorProvider(COLOR_WHITE.copy(alpha = 0.9f)),
                            fontSize = 12.sp
                        )
                    )
                }

                if (online) {
                    Spacer(GlanceModifier.height(4.dp))
                    Text(
                        ip.removePrefix("http://").removePrefix("https://"),
                        style = TextStyle(
                            color    = ColorProvider(COLOR_WHITE.copy(alpha = 0.75f)),
                            fontSize = 10.sp
                        ),
                        maxLines = 1
                    )
                    Text(
                        "Up $uptime · $conns conn",
                        style = TextStyle(
                            color    = ColorProvider(COLOR_WHITE.copy(alpha = 0.65f)),
                            fontSize = 10.sp
                        )
                    )
                }

                Spacer(GlanceModifier.height(6.dp))
                Text(
                    "Tap to open",
                    style = TextStyle(
                        color    = ColorProvider(COLOR_WHITE.copy(alpha = 0.5f)),
                        fontSize = 9.sp
                    )
                )
            }
        }
    }
}

// ─── Receiver ────────────────────────────────────────────────────────────────
class PocketCloudWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = PocketCloudWidget()
}

// ─── Worker ──────────────────────────────────────────────────────────────────
class WidgetRefreshWorker(
    private val appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    companion object {
        private const val WORK_NAME = "widget_refresh_periodic"

        fun schedule(context: Context) {
            val req = PeriodicWorkRequestBuilder<WidgetRefreshWorker>(15, TimeUnit.MINUTES)
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .build()
                )
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                req
            )
        }
    }

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val authManager = AuthManager(appContext)
        val url   = authManager.serverUrl ?: return@withContext Result.success()
        val token = authManager.token      ?: return@withContext Result.success()

        var online = false
        var uptime = "—"
        var conns  = 0

        try {
            val client   = HttpClient(OkHttp)
            val response = client.get("$url/status") {
                header(HttpHeaders.Authorization, "Bearer $token")
            }
            client.close()

            if (response.status.isSuccess()) {
                val json = Json.parseToJsonElement(response.bodyAsText()).jsonObject
                uptime = json["uptime"]?.jsonPrimitive?.content ?: "—"
                conns  = json["activeConnections"]?.jsonPrimitive?.content?.toIntOrNull() ?: 0
                online = true
            }
        } catch (_: Exception) { }

        val glanceIds = GlanceAppWidgetManager(appContext)
            .getGlanceIds(PocketCloudWidget::class.java)

        glanceIds.forEach { glanceId ->
            updateAppWidgetState(appContext, glanceId) { prefs ->
                prefs[KEY_ONLINE] = online
                prefs[KEY_IP]     = url
                prefs[KEY_UPTIME] = uptime
                prefs[KEY_CONN]   = conns
            }
            PocketCloudWidget().update(appContext, glanceId)
        }

        Result.success()
    }
}
