package com.example.ui.common

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AgroDarkGreen

@Composable
fun rememberIsOnlineState(): Boolean {
    val context = LocalContext.current
    val connectivityManager = remember {
        try {
            context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        } catch (e: Throwable) {
            null
        }
    }

    var isOnline by remember {
        val active = try { connectivityManager?.activeNetwork } catch (e: Throwable) { null }
        val caps = try { active?.let { connectivityManager?.getNetworkCapabilities(it) } } catch (e: Throwable) { null }
        mutableStateOf(caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) ?: true)
    }

    DisposableEffect(connectivityManager) {
        val cm = connectivityManager ?: return@DisposableEffect onDispose {}
        var isRegistered = false
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                isOnline = true
            }

            override fun onLost(network: Network) {
                val active = try { cm.activeNetwork } catch (e: Throwable) { null }
                val caps = try { active?.let { cm.getNetworkCapabilities(it) } } catch (e: Throwable) { null }
                isOnline = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) ?: false
            }
        }

        try {
            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            cm.registerNetworkCallback(request, callback)
            isRegistered = true
        } catch (e: Throwable) {
            // Ignore security or registration error on restricted runtimes
        }

        onDispose {
            if (isRegistered) {
                try {
                    cm.unregisterNetworkCallback(callback)
                } catch (e: Throwable) {
                    // Ignore unregister errors
                }
            }
        }
    }

    return isOnline
}

@Composable
fun OfflineBanner(isOnline: Boolean) {
    AnimatedVisibility(
        visible = !isOnline,
        enter = expandVertically(),
        exit = shrinkVertically()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFFB45309))
                .padding(horizontal = 14.dp, vertical = 6.dp)
                .testTag("offline_status_indicator"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                Icons.Default.WifiOff,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "وضع عدم الاتصال: يمكنك الاستمرار في العمل، وسيتم حفظ التعديلات محلياً ومزامنتها تلقائياً فور عودة الشبكة.",
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}
