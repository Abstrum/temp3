package com.nethelper.dnsguard

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (DnsEnforcer.host(context).isNotBlank()) {
            DnsEnforcer.enforce(context)
            A11y.enable(context)
            KeepAliveJob.schedule(context)
        }
    }
}
