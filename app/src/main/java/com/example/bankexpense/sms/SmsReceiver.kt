package com.example.bankexpense.sms

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import com.example.bankexpense.data.AppRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class SmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent) ?: return
        val appContext = context.applicationContext
        val repo = AppRepository.getInstance(appContext)
        val allowed = repo.getAllowedSendersSync()

        for (sms in messages) {
            val body = sms.messageBody ?: continue
            val sender = sms.originatingAddress ?: ""
            if (!SmsParser.isAllowedSender(sender, allowed)) continue

            val tx = SmsParser.parse(body, sender, sms.timestampMillis) ?: continue
            CoroutineScope(Dispatchers.IO).launch {
                repo.addTransactionFromSms(tx)
            }
        }
    }
}