package com.montra.app.ui.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.montra.app.domain.format.Money
import com.montra.app.domain.model.CurrencyOption
import com.montra.app.domain.model.NumberFormatOption
import com.montra.app.domain.model.TransactionType
import com.montra.app.domain.model.Wallet
import com.montra.app.ui.theme.MontraColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddTransactionScreen(
    onNavigateBack: () -> Unit,
    viewModel: AddTransactionViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()

    Scaffold(
        containerColor = MontraColors.bg,
        topBar = {
            TopAppBar(
                title = { Text("Add Transaction") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MontraColors.bg,
                    titleContentColor = MontraColors.grayText,
                    navigationIconContentColor = MontraColors.grayText
                )
            )
        },
        bottomBar = {
            Button(
                onClick = { viewModel.submit() },
                enabled = uiState.isValid && !uiState.isLoading,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MontraColors.emerald,
                    contentColor = MontraColors.bg
                )
            ) {
                Text("Simpan Transaksi")
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState())
        ) {
            if (uiState.error != null) {
                Text(
                    text = "Error: ${uiState.error}",
                    color = MontraColors.red,
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(modifier = Modifier.height(12.dp))
            }

            TransactionTypeSelector(
                selectedType = uiState.type,
                onTypeSelected = { viewModel.setType(it) }
            )

            Spacer(modifier = Modifier.height(12.dp))

            AmountInput(
                amountText = uiState.amountText,
                onAmountChanged = { viewModel.setAmountText(it) }
            )

            Spacer(modifier = Modifier.height(12.dp))

            DescriptionInput(
                description = uiState.description,
                onDescriptionChanged = { viewModel.setDescription(it) }
            )

            Spacer(modifier = Modifier.height(12.dp))

            CategorySelector(
                categories = uiState.categories,
                selectedCategoryId = uiState.categoryId,
                selectedType = uiState.type,
                onCategorySelected = { viewModel.setCategoryId(it) }
            )

            Spacer(modifier = Modifier.height(12.dp))

            WalletSelector(
                wallets = uiState.wallets,
                selectedWalletId = uiState.walletId,
                onWalletSelected = { viewModel.setWalletId(it) },
                title = "Wallet"
            )

            if (uiState.type == TransactionType.TRANSFER) {
                Spacer(modifier = Modifier.height(12.dp))
                WalletSelector(
                    wallets = uiState.wallets,
                    selectedWalletId = uiState.toWalletId,
                    onWalletSelected = { viewModel.setToWalletId(it) },
                    title = "To Wallet"
                )
            }

            if (uiState.saved) {
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Transaction saved!",
                    color = MontraColors.emerald,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}

@Composable
private fun TransactionTypeSelector(
    selectedType: TransactionType,
    onTypeSelected: (TransactionType) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        TransactionType.entries.forEach { type ->
            androidx.compose.material3.FilterChip(
                selected = selectedType == type,
                onClick = { onTypeSelected(type) },
                label = { Text(type.name.lowercase()) },
                colors = androidx.compose.material3.FilterChipDefaults.filterChipColors(
                    selectedContainerColor = when (type) {
                        TransactionType.INCOME -> MontraColors.emerald
                        TransactionType.EXPENSE -> MontraColors.red
                        else -> MontraColors.graySubtext
                    },
                    selectedLabelColor = Color(0xFF0B0D0C),
                    containerColor = MontraColors.surfaceElevated
                ),
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun AmountInput(
    amountText: String,
    onAmountChanged: (String) -> Unit
) {
    androidx.compose.material3.OutlinedTextField(
        value = amountText,
        onValueChange = onAmountChanged,
        label = { Text("Amount") },
        modifier = Modifier.fillMaxWidth(),
        colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
            focusedBorderColor = MontraColors.emerald,
            unfocusedBorderColor = MontraColors.graySubtext
        ),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
    )
}

@Composable
private fun DescriptionInput(
    description: String,
    onDescriptionChanged: (String) -> Unit
) {
    androidx.compose.material3.OutlinedTextField(
        value = description,
        onValueChange = onDescriptionChanged,
        label = { Text("Description") },
        modifier = Modifier.fillMaxWidth(),
        colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
            focusedBorderColor = MontraColors.emerald,
            unfocusedBorderColor = MontraColors.graySubtext
        )
    )
}

@Composable
private fun CategorySelector(
    categories: List<com.montra.app.domain.model.Category>,
    selectedCategoryId: String?,
    selectedType: TransactionType,
    onCategorySelected: (String?) -> Unit
) {
    val filtered = categories.filter { c ->
        (c.type == com.montra.app.domain.model.CategoryType.INCOME && selectedType == TransactionType.INCOME) ||
            (c.type == com.montra.app.domain.model.CategoryType.EXPENSE && selectedType != TransactionType.INCOME)
    }

    Column {
        Text(
            text = "Category",
            style = MaterialTheme.typography.bodySmall,
            color = MontraColors.graySubtext
        )
        Spacer(modifier = Modifier.height(4.dp))

        if (filtered.isEmpty()) {
            Text(
                text = "No categories available",
                style = MaterialTheme.typography.bodyMedium,
                color = MontraColors.graySubtext
            )
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                filtered.forEach { category ->
                    androidx.compose.material3.FilterChip(
                        selected = selectedCategoryId == category.id,
                        onClick = { onCategorySelected(category.id) },
                        label = { Text(category.name) },
                        colors = androidx.compose.material3.FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MontraColors.emerald,
                            selectedLabelColor = Color(0xFF0B0D0C),
                            containerColor = MontraColors.surfaceElevated
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun WalletSelector(
    wallets: List<Wallet>,
    selectedWalletId: String?,
    onWalletSelected: (String) -> Unit,
    title: String
) {
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.bodySmall,
            color = MontraColors.graySubtext
        )
        Spacer(modifier = Modifier.height(4.dp))

        if (wallets.isEmpty()) {
            Text(
                text = "No wallets available",
                style = MaterialTheme.typography.bodyMedium,
                color = MontraColors.graySubtext
            )
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                wallets.forEach { wallet ->
                    val isSelected = selectedWalletId == wallet.id
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clickable(onClick = { onWalletSelected(wallet.id) }),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .background(Color(wallet.colorArgb), androidx.compose.foundation.shape.RoundedCornerShape(8.dp))
                            )
                            Text(
                                wallet.name,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                color = MontraColors.grayText,
                                maxLines = 1
                            )
                            Text(
                                Money.format(wallet.initialBalance, CurrencyOption.IDR, NumberFormatOption.INDONESIAN),
                                style = MaterialTheme.typography.bodySmall,
                                color = MontraColors.graySubtext,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}
