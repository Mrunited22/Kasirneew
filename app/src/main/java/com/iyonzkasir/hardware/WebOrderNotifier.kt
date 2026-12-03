package com.iyonzkasir.hardware

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.iyonzkasir.MainActivity
import com.iyonzkasir.R
import com.iyonzkasir.core.toRupiah
import com.iyonzkasir.data.local.WebOrderInboxEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class WebOrderAlert(
    val orderId: String,
    val customerName: String,
    val total: Long,
    val outletId: String,
    val tableNumber: String,
    val timestamp: Long
)

object WebOrderNotifier {
    private const val CHANNEL_ID = "iyonz_web_orders"

    private val _bannerAlert = MutableStateFlow<WebOrderAlert?>(null)
    val bannerAlert: StateFlow<WebOrderAlert?> = _bannerAlert.asStateFlow()

    fun dismissBanner() {
        _bannerAlert.value = null
    }

    fun notifyNewOrder(context: Context, order: WebOrderInboxEntity) {
        _bannerAlert.value = WebOrderAlert(
            orderId = order.id,
            customerName = order.customerName.ifBlank { "Pelanggan Web" },
            total = order.total,
            outletId = order.outletId,
            tableNumber = order.tableNumber,
            timestamp = order.timestamp
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(
                CHANNEL_ID,
                "Pesanan Online Masuk",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Notifikasi saat pembeli checkout dari Web Menu"
                enableVibration(true)
            }
            nm.createNotificationChannel(ch)
        }

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            context,
            order.id.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val detail = buildString {
            append(order.customerName.ifBlank { "Pelanggan" })
            append(" • ")
            append(order.total.toRupiah())
            if (order.tableNumber.isNotBlank()) append(" • Meja ${order.tableNumber}")
        }

        val notif = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_fg)
            .setContentTitle("Pesanan Online Baru!")
            .setContentText(detail)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()

        runCatching { nm.notify(order.id.hashCode(), notif) }
    }
}
