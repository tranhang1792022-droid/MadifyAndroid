package com.madify.browser

object RustCore {
    init {
        System.loadLibrary("madify_core")
    }

    external fun shouldBlockUrl(url: String): Boolean
    external fun getBlockedCount(): Long
    external fun setAdblockEnabled(enabled: Boolean)
    external fun isAdblockEnabled(): Boolean
    external fun getEmberMinutes(): Int
    external fun setEmberMinutes(minutes: Int)
    external fun getMemoryLimitMb(): Int
    external fun setMemoryLimitMb(mb: Int)
    external fun getDnsProviderIndex(): Int
    external fun setDnsProviderIndex(idx: Int)
}
