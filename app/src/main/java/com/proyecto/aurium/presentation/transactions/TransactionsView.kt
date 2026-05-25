package com.proyecto.aurium.presentation.transactions

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.proyecto.aurium.R
import com.proyecto.aurium.presentation.components.ShowLoadingAlertDialog
import com.proyecto.aurium.presentation.components.ShowMessageAlertDialog

@Composable
fun TransactionsView(
    viewModel: TransactionsViewModel = viewModel(),
    navController: NavController
) {
    var recipientPhone by remember { mutableStateOf("") }
    var amountBtc by remember { mutableStateOf("") }
    var pin by remember { mutableStateOf("") }

    var showLoadingAlert by remember { mutableStateOf(false) }
    var showMessageAlert by remember { mutableStateOf(false) }

    var titleDialog by remember { mutableIntStateOf(0) }
    var messageDialog by remember { mutableIntStateOf(0) }

    if (showLoadingAlert) {
        ShowLoadingAlertDialog(onDismiss = { showLoadingAlert = false })
    }

    if (showMessageAlert) {
        ShowMessageAlertDialog(
            onConfirmation = {
                showMessageAlert = false
                if (titleDialog == R.string.dialog_success_title) {
                    recipientPhone = ""
                    amountBtc = ""
                    pin = ""
                }
            },
            dialogTitle = titleDialog,
            dialogText = messageDialog
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = stringResource(id = R.string.transaction_title),
            fontSize = 36.sp,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.primary
        )

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = String.format("Saldo: %.4f BTC", viewModel.balanceBtc),
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.secondary
        )

        Spacer(modifier = Modifier.height(32.dp))

        OutlinedTextField(
            value = recipientPhone,
            onValueChange = {
                if (it.all { char -> char.isDigit() } && it.length <= 10) recipientPhone = it
            },
            label = { Text("Celular del Destinatario") },
            modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                focusedLabelColor = MaterialTheme.colorScheme.primary,
                cursorColor = MaterialTheme.colorScheme.primary
            )
        )

        Spacer(modifier = Modifier.height(16.dp))

        OutlinedTextField(
            value = amountBtc,
            onValueChange = {
                if (it.isEmpty() || it.toDoubleOrNull() != null || (it.endsWith(".") && it.count { char -> char == '.' } == 1)) {
                    amountBtc = it
                }
            },
            label = { Text("Monto a Enviar (BTC)") },
            modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                focusedLabelColor = MaterialTheme.colorScheme.primary,
                cursorColor = MaterialTheme.colorScheme.primary
            )
        )

        Spacer(modifier = Modifier.height(16.dp))

        OutlinedTextField(
            value = pin,
            onValueChange = {
                if (it.all { char -> char.isDigit() } && it.length <= 4) pin = it
            },
            label = { Text(stringResource(id = R.string.label_pin)) },
            modifier = Modifier.fillMaxWidth(),
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                focusedLabelColor = MaterialTheme.colorScheme.primary,
                cursorColor = MaterialTheme.colorScheme.primary
            )
        )

        Spacer(modifier = Modifier.height(32.dp))

        Button(
            onClick = {
                val amount = amountBtc.toDoubleOrNull()
                if (recipientPhone.isBlank() || amount == null || amount <= 0.0 || pin.length != 4) {
                    titleDialog = R.string.dialog_error_title
                    messageDialog = R.string.transaction_error_invalid
                    showMessageAlert = true
                    return@Button
                }

                showLoadingAlert = true
                viewModel.sendBitcoin(recipientPhone, amount, pin) { success, messageRes ->
                    showLoadingAlert = false
                    titleDialog = if (success) R.string.dialog_success_title else R.string.dialog_error_title
                    messageDialog = messageRes
                    showMessageAlert = true
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(55.dp),
            shape = MaterialTheme.shapes.medium,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            )
        ) {
            Text(text = "Enviar Bitcoin", fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }

        Spacer(modifier = Modifier.height(16.dp))

        TextButton(onClick = { navController.popBackStack() }) {
            Text(
                text = "Volver al Inicio",
                color = MaterialTheme.colorScheme.secondary
            )
        }
    }
}
