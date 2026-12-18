package com.montra.app.ui.screen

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.montra.app.domain.format.Money
import com.montra.app.domain.model.CurrencyOption
import com.montra.app.domain.model.NumberFormatOption
import com.montra.app.domain.model.WalletType
import com.montra.app.ui.theme.MontraColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WalletsScreen(
    viewModel: WalletsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()

    Scaffold(
        containerColor = MontraColors.bg,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { viewModel.showForm() },
                containerColor = MontraColors.emerald,
                contentColor = MontraColors.bg
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add Wallet")
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
        ) {
            Text(
                text = "Wallets",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MontraColors.grayText
            )
            Spacer(modifier = Modifier.height(16.dp))

            if (uiState.wallets.isEmpty() && !uiState.showForm) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MontraColors.surface)
                ) {
                    Column(modifier = Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Belum ada wallet", style = MaterialTheme.typography.titleMedium, color = MontraColors.grayText)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            "Buat wallet pertamamu untuk mulai mencatat.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MontraColors.graySubtext
                        )
                    }
                }
            }

            uiState.wallets.forEach { item ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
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
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .background(Color(item.wallet.colorArgb), CircleShape)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(item.wallet.name, style = MaterialTheme.typography.bodyLarge, color = MontraColors.grayText, fontWeight = FontWeight.SemiBold)
                                Text(item.wallet.type.name.lowercase(), style = MaterialTheme.typography.bodySmall, color = MontraColors.graySubtext)
                            }
                        }
                        Text(
                            Money.format(item.balance, CurrencyOption.IDR, NumberFormatOption.INDONESIAN),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Bold,
                            color = MontraColors.grayText
                        )
                    }
                }
            }

            if (uiState.showForm) {
                Spacer(modifier = Modifier.height(16.dp))
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MontraColors.surfaceElevated)
                ) {
                    Column(
                        modifier = Modifier
                            .padding(20.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Wallet Baru", style = MaterialTheme.typography.titleMedium, color = MontraColors.grayText)

                        OutlinedTextField(
                            value = uiState.name,
                            onValueChange = viewModel::setName,
                            label = { Text("Nama wallet") },
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MontraColors.emerald,
                                unfocusedBorderColor = MontraColors.graySubtext
                            )
                        )

                        Text("Tipe", style = MaterialTheme.typography.bodySmall, color = MontraColors.graySubtext)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            WalletType.entries.forEach { type ->
                                FilterChip(
                                    selected = uiState.walletType == type,
                                    onClick = { viewModel.setWalletType(type) },
                                    label = { Text(type.name.lowercase()) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MontraColors.emerald,
                                        selectedLabelColor = Color(0xFF0B0D0C),
                                        containerColor = MontraColors.surface
                                    )
                                )
                            }
                        }

                        OutlinedTextField(
                            value = uiState.initialBalanceText,
                            onValueChange = viewModel::setInitialBalance,
                            label = { Text("Saldo awal") },
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MontraColors.emerald,
                                unfocusedBorderColor = MontraColors.graySubtext
                            ),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                        )

                        if (uiState.error != null) {
                            Text("Error: ${uiState.error}", color = MontraColors.red, style = MaterialTheme.typography.bodySmall)
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { viewModel.submit() },
                                enabled = !uiState.isLoading,
                                colors = ButtonDefaults.buttonColors(containerColor = MontraColors.emerald, contentColor = MontraColors.bg)
                            ) {
                                if (uiState.isLoading) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MontraColors.bg)
                                } else {
                                    Text("Simpan")
                                }
                            }
                            Button(
                                onClick = { viewModel.hideForm() },
                                colors = ButtonDefaults.buttonColors(containerColor = MontraColors.surface, contentColor = MontraColors.grayText)
                            ) {
                                Text("Batal")
                            }
                        }
                    }
                }
            }
        }
    }
}
