package io.github.gc3.myourai.ui.keys

import android.content.Context
import io.github.gc3.myourai.R
import io.github.gc3.myourai.providers.Endpoint
import io.github.gc3.myourai.providers.ProviderFailure

fun failureMessage(context: Context, endpoint: Endpoint, label: String, failure: ProviderFailure): String =
    when (failure) {
        ProviderFailure.KeyRejected -> context.getString(R.string.test_rejected, label)
        ProviderFailure.QuotaExhausted -> context.getString(R.string.test_spent, label)
        ProviderFailure.NoCredit -> context.getString(R.string.test_no_credit, label)
        is ProviderFailure.RateLimited -> context.getString(R.string.test_busy, label)
        ProviderFailure.Outage -> context.getString(R.string.test_outage, endpoint.name)
        ProviderFailure.Offline -> context.getString(R.string.test_offline)
        ProviderFailure.Interrupted -> context.getString(R.string.test_cut)
        is ProviderFailure.Other -> context.getString(R.string.test_other, failure.status)
    }
