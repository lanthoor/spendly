package dev.lanthoor.spendly.feature.editor.api

import androidx.compose.runtime.Composable
import dev.lanthoor.spendly.core.model.finance.TransactionType
import dev.lanthoor.spendly.ui.screens.editor.AddTransactionScreen
import dev.lanthoor.spendly.ui.screens.editor.EditTransactionScreen

@Composable
fun AddTransactionFeatureEntry(onClose: () -> Unit) = AddTransactionScreen(onClose)

@Composable
fun EditTransactionFeatureEntry(type: TransactionType, onClose: () -> Unit) = EditTransactionScreen(type, onClose)
