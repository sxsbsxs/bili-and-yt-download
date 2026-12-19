package com.sxsbsxs.biliandyt.engine.bilibili.model

data class BiliQualitySpec(
    val qn: Int,
    val label: String,
    val minHeight: Int,
    val premium: Boolean = false
)

object BiliQualityCatalog {
    val all = listOf(
        BiliQualitySpec(127, "8K", 4320, true),
        BiliQualitySpec(126, "杜比视界", 2160, true),
        BiliQualitySpec(125, "HDR", 1080, true),
        BiliQualitySpec(120, "4K", 2160, true),
        BiliQualitySpec(116, "1080P 60帧", 1080, true),
        BiliQualitySpec(112, "1080P+", 1080, true),
        BiliQualitySpec(80, "1080P", 1080),
        BiliQualitySpec(74, "720P 60帧", 720),
        BiliQualitySpec(64, "720P", 720),
        BiliQualitySpec(32, "480P", 480),
        BiliQualitySpec(16, "360P", 360)
    )

    fun fromQn(qn: Int): BiliQualitySpec? = all.firstOrNull { it.qn == qn }

    /** Accepts either Bilibili's numeric qn or the label persisted in a task. */
    fun fromSelection(value: String?): BiliQualitySpec? {
        val normalized = value?.trim()?.uppercase().orEmpty()
        if (normalized.isBlank()) return null
        normalized.toIntOrNull()?.let { fromQn(it)?.let { spec -> return spec } }
        all.firstOrNull { it.label.uppercase() == normalized }?.let { return it }
        return when (normalized) {
            "2160P", "UHD" -> fromQn(120)
            "1080P60", "1080P 60" -> fromQn(116)
            "720P60", "720P 60" -> fromQn(74)
            "1080" -> fromQn(80)
            "720" -> fromQn(64)
            "480" -> fromQn(32)
            "360" -> fromQn(16)
            else -> null
        }
    }

    fun bestAvailable(qns: Collection<Int>, preferred: Int): BiliQualitySpec? {
        val available = qns.mapNotNull(::fromQn)
        return available.firstOrNull { it.qn == preferred }
            ?: available.maxByOrNull { it.minHeight * 1000 + it.qn }
    }
}
