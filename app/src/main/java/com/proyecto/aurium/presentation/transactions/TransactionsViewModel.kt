package com.proyecto.aurium.presentation.transactions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import com.proyecto.aurium.R
import com.proyecto.aurium.data.session.UserSession
import com.proyecto.aurium.domain.model.Transaction
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.security.MessageDigest

class TransactionsViewModel : ViewModel() {

    private val usersRef = FirebaseDatabase.getInstance().getReference("users")
    private val transactionsRef = FirebaseDatabase.getInstance().getReference("transactions")

    var balanceBtc = UserSession.balanceBtc
        private set

    init {
        listenToBalance()
    }

    private fun listenToBalance() {
        val userId = UserSession.userId ?: return

        usersRef.child(userId).child("balanceBtc").addValueEventListener(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val balance = when (val value = snapshot.value) {
                    is Double -> value
                    is Long -> value.toDouble()
                    is String -> value.toDoubleOrNull() ?: 0.0
                    else -> 0.0
                }
                UserSession.balanceBtc = balance
                balanceBtc = balance
            }

            override fun onCancelled(error: DatabaseError) {}
        })
    }

    fun sendBitcoin(
        address: String,
        amount: Double,
        pin: String,
        onResult: (Boolean, Int) -> Unit
    ) {
        val senderId = UserSession.userId ?: run {
            onResult(false, R.string.transaction_error_user_not_found)
            return
        }

        if (address.isBlank() || amount <= 0.0 || pin.length != 4) {
            onResult(false, R.string.transaction_error_invalid)
            return
        }

        if (amount > balanceBtc) {
            onResult(false, R.string.transaction_error_insufficient)
            return
        }

        viewModelScope.launch {
            try {
                // Validar PIN del emisor
                val senderSnapshot = usersRef.child(senderId).get().await()
                if (!senderSnapshot.exists()) {
                    onResult(false, R.string.transaction_error_user_not_found)
                    return@launch
                }

                val dbPin = senderSnapshot.child("pin").value.toString()
                val dbSalt = senderSnapshot.child("salt").value.toString()
                val md = MessageDigest.getInstance("SHA-256")
                md.update(dbSalt.toByteArray())
                val hashedInputPin = md.digest(pin.toByteArray()).joinToString("") { "%02x".format(it) }

                if (dbPin != hashedInputPin) {
                    onResult(false, R.string.transaction_error_pin)
                    return@launch
                }

                // Buscar destinatario por número de celular
                val receiverQuery = usersRef.orderByChild("phoneNumber").equalTo(address).get().await()
                var receiverId: String? = null

                if (receiverQuery.exists() && receiverQuery.hasChildren()) {
                    receiverId = receiverQuery.children.first().key.toString()
                }

                // Descontar saldo al emisor y registrar transacción
                val newSenderBalance = balanceBtc - amount
                val txId = transactionsRef.child(senderId).push().key ?: java.util.UUID.randomUUID().toString()

                val senderTx = Transaction(
                    id = txId,
                    type = "SEND",
                    amountBtc = amount,
                    timestamp = System.currentTimeMillis(),
                    address = address,
                    status = "COMPLETED"
                )

                usersRef.child(senderId).child("balanceBtc").setValue(newSenderBalance).await()
                transactionsRef.child(senderId).child(txId).setValue(senderTx).await()

                // Si el destinatario está registrado, sumarle saldo
                if (receiverId != null) {
                    val receiverBalanceSnapshot = usersRef.child(receiverId).child("balanceBtc").get().await()
                    val currentReceiverBalance = when (val value = receiverBalanceSnapshot.value) {
                        is Double -> value
                        is Long -> value.toDouble()
                        is String -> value.toDoubleOrNull() ?: 0.0
                        else -> 0.0
                    }
                    val newReceiverBalance = currentReceiverBalance + amount
                    val receiverTxId = transactionsRef.child(receiverId).push().key ?: java.util.UUID.randomUUID().toString()

                    val receiverTx = Transaction(
                        id = receiverTxId,
                        type = "RECEIVE",
                        amountBtc = amount,
                        timestamp = System.currentTimeMillis(),
                        address = UserSession.phoneNumber ?: "Desconocido",
                        status = "COMPLETED"
                    )

                    usersRef.child(receiverId).child("balanceBtc").setValue(newReceiverBalance).await()
                    transactionsRef.child(receiverId).child(receiverTxId).setValue(receiverTx).await()
                }

                onResult(true, R.string.transaction_success_message)

            } catch (e: Exception) {
                onResult(false, R.string.transaction_error_failed)
            }
        }
    }
}
