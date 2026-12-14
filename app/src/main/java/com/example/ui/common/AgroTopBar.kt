package com.example.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AgroDarkGreen

@Composable
fun AgroTopBar(title: String, onBack: () -> Unit, backTestTag: String = "agro_top_bar_back") {
Box(
Modifier.fillMaxWidth().clip(RoundedCornerShape(bottomStart = 26.dp, bottomEnd = 26.dp)).background(AgroDarkGreen)
) {
Row(
Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 18.dp, vertical = 14.dp),
verticalAlignment = Alignment.CenterVertically
) {
Icon(
Icons.AutoMirrored.Filled.ArrowBack,
contentDescription = "رجوع",
tint = Color.White,
modifier = Modifier.size(24.dp).clickable { onBack() }.testTag(backTestTag)
)
Spacer(Modifier.width(10.dp))
Text(title, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
Spacer(Modifier.weight(1f))
Box(Modifier.width(1.dp).height(26.dp).background(Color(0x66FFFFFF)))
Spacer(Modifier.width(12.dp))
AgroLogoBadge(size = 36.dp)
}
}
}
