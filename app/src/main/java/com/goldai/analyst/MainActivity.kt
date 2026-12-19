package com.goldai.analyst

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                MaterialTheme {
                    GoldDashboard()
                }
            }
        }
    }
}

@Composable
private fun GoldDashboard() {
    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("تحلیل‌گر هوشمند طلا", fontWeight = FontWeight.Bold) }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text("Gold AI Analyst", fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
                Text("داشبورد بازار", fontSize = 24.sp, fontWeight = FontWeight.Bold)
            }
            item { MarketCard("طلای ۱۸ عیار", "داده هنوز متصل نشده") }
            item { MarketCard("مظنه آب‌شده", "داده هنوز متصل نشده") }
            item { MarketCard("اونس جهانی XAU/USD", "داده هنوز متصل نشده") }
            item {
                Card {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("وضعیت تحلیل", fontWeight = FontWeight.Bold)
                        Text("پس از اتصال منبع داده، نمودار و اندیکاتورها در این بخش نمایش داده می‌شوند.")
                        Text("حالت فعلی: پیش‌نمایش رابط کاربری", color = MaterialTheme.colorScheme.secondary)
                    }
                }
            }
        }
    }
}

@Composable
private fun MarketCard(title: String, status: String) {
    Card {
        Row(
            Modifier.fillMaxWidth().padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, fontWeight = FontWeight.SemiBold)
                Text(status, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
            }
            Text("—", fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }
    }
}
