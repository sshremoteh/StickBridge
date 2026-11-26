package com.stickbridge.domain.model

data class PackSplitResultInfo(
    val validPacks: List<WhatsAppPack>,
    val excludedStaticCount: Int,
    val excludedAnimatedCount: Int
)
