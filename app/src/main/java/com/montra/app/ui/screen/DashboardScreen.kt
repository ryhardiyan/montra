package com.montra.app.ui.screen

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.TabRow
import androidx.compose.material3.Tab
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.AccountBox
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.montra.app.R
import com.montra.app.domain.format.Money
import com.montra.app.domain.model.CurrencyOption
import com.montra.app.domain.model.NumberFormatOption
import com.montra.app.domain.model.TransactionType
import com.montra.app.domain.logic.WalletBalance
import com.montra.app.ui.theme.MontraColors
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    onAddTransaction: () -> Unit,
    onOpenWallets: () -> Unit = {},
    viewModel: DashboardViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    var selectedTab by remember { mutableIntStateOf(0) }

    Scaffold(
        containerColor = MontraColors.bg,
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAddTransaction,
                containerColor = MontraColors.emerald,
                contentColor = MontraColors.bg
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add Transaction")
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                TabRow(selectedTabIndex = selectedTab, containerColor = MontraColors.surfaceElevated) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text("Dashboard") },
                        icon = { Icon(Icons.Default.Home, contentDescription = null) }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text("Wallets") },
                        icon = { Icon(Icons.Default.AccountBox, contentDescription = null) }
                    )
                }
            }

            if (selectedTab == 0) {
                item { TotalBalanceCard(uiState.totalBalance) }
                item { WalletListSection(uiState.wallets) }
                item {
                    Text(
                        "Recent Transactions",
                        style = MaterialTheme.typography.titleMedium,
                        color = MontraColors.grayText
                    )
                }
                if (uiState.recentTransactions.isEmpty()) {
                    item {
                        Text(
                            "No transactions yet. Tap + to add one.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MontraColors.graySubtext
                        )
                    }
                } else {
                    items(uiState.recentTransactions) { tx ->
                        TransactionItem(tx)
                    }
                }
            } else {
                item { WalletsScreen() }
            }

            item { DeveloperCard() }
        }
    }
}

@Composable
private fun DeveloperCard() {
    val context = LocalContext.current
    fun openLink(uri: String) {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(uri))) }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MontraColors.surface)
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text(
                text = stringResource(R.string.developer_label),
                style = MaterialTheme.typography.bodySmall,
                color = MontraColors.graySubtext
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.developer_name),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MontraColors.grayText
            )
            Spacer(modifier = Modifier.height(8.dp))
            DeveloperLink(
                label = stringResource(R.string.developer_website_label),
                value = stringResource(R.string.developer_website),
                onClick = { openLink("https://rahardiyan.sang.ceo/") }
            )
            DeveloperLink(
                label = stringResource(R.string.developer_email_label),
                value = stringResource(R.string.developer_email),
                onClick = { openLink("mailto:ryhardev@gmail.com") }
            )
            DeveloperLink(
                label = stringResource(R.string.developer_whatsapp_label),
                value = stringResource(R.string.developer_whatsapp),
                onClick = { openLink("https://wa.me/6282323780821") }
            )
        }
    }
}

@Composable
private fun DeveloperLink(label: String, value: String, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp)
    ) {
        Text(text = label, style = MaterialTheme.typography.bodySmall, color = MontraColors.graySubtext)
        Text(text = value, style = MaterialTheme.typography.bodyMedium, color = MontraColors.emerald)
    }
}

@Composable
private fun TotalBalanceCard(balance: Long) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MontraColors.surfaceElevated)
    ) {
        Column(modifier = Modifier.padding(24.dp)) {
            Text("TOTAL BALANCE", style = MaterialTheme.typography.bodySmall, color = MontraColors.graySubtext)
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = Money.format(balance, CurrencyOption.IDR, NumberFormatOption.INDONESIAN),
                style = MaterialTheme.typography.displayMedium,
                fontWeight = FontWeight.Bold,
                color = MontraColors.emerald
            )
        }
    }
}

@Composable
private fun WalletListSection(wallets: List<WalletBalance>) {
    if (wallets.isEmpty()) return
    Column {
        Text("Wallets", style = MaterialTheme.typography.titleMedium, color = MontraColors.grayText)
        Spacer(modifier = Modifier.height(8.dp))
        wallets.filter { !it.wallet.isArchived }.take(5).forEach { wallet ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .background(androidx.compose.ui.graphics.Color(wallet.wallet.colorArgb), CircleShape)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(wallet.wallet.name, style = MaterialTheme.typography.bodyLarge, color = MontraColors.grayText)
                }
                Text(
                    text = Money.format(wallet.balance, CurrencyOption.IDR, NumberFormatOption.INDONESIAN),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MontraColors.graySubtext
                )
            }
        }
    }
}

@Composable
private fun TransactionItem(tx: com.montra.app.domain.model.Transaction) {
    val (amountText, amountColor) = when (tx.type) {
        TransactionType.INCOME -> "+" + Money.format(tx.amount, CurrencyOption.IDR, NumberFormatOption.INDONESIAN) to MontraColors.emerald
        TransactionType.EXPENSE -> "-" + Money.format(tx.amount, CurrencyOption.IDR, NumberFormatOption.INDONESIAN) to MontraColors.red
        TransactionType.REFUND -> "+" + Money.format(tx.amount, CurrencyOption.IDR, NumberFormatOption.INDONESIAN) to MontraColors.emerald
        TransactionType.TRANSFER -> Money.format(tx.amount, CurrencyOption.IDR, NumberFormatOption.INDONESIAN) to MontraColors.blue
        TransactionType.ADJUSTMENT -> Money.format(tx.amount, CurrencyOption.IDR, NumberFormatOption.INDONESIAN, showPlus = true) to MontraColors.grayText
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MontraColors.surface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    tx.description,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MontraColors.grayText,
                    maxLines = 1
                )
                Text(
                    formatTxDate(tx.occurredAt),
                    style = MaterialTheme.typography.bodySmall,
                    color = MontraColors.graySubtext
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Text(amountText, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold, color = amountColor)
        }
    }
}

private fun formatTxDate(epochMillis: Long): String {
    val zoned = Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault())
    val now = java.time.LocalDate.now(ZoneId.systemDefault())
    val formatter = if (zoned.toLocalDate() == now) {
        DateTimeFormatter.ofPattern("'Today' HH:mm")
    } else {
        DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm")
    }
    return zoned.format(formatter)
}
