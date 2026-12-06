package com.ledgerai.personal

data class AiModelPack(
    val id: String,
    val tier: String,
    val name: String,
    val filename: String,
    val size: Long,
    val hash: String,
    val url: String,
    val context: Int,
    val multimodal: Boolean,
    val minRamGb: Int = 6,
    val recommendedRamGb: Int = 8
) {
    val label get() = "$tier · $name"
}

object AiModels {
    val quality = AiModelPack(
        id = "quality",
        tier = "2B · Balanced",
        name = "Gemma 4 E2B",
        filename = "gemma-4-E2B-it.litertlm",
        size = LocalAi.SIZE,
        hash = LocalAi.HASH,
        url = LocalAi.URL,
        context = 16384,
        multimodal = true,
        minRamGb = 6,
        recommendedRamGb = 8
    )

    val pro = AiModelPack(
        id = "pro",
        tier = "4B · High-RAM",
        name = "Gemma 4 E4B",
        filename = "gemma-4-E4B-it.litertlm",
        size = 3659530240L,
        hash = "0b2a8980ce155fd97673d8e820b4d29d9c7d99b8fa6806f425d969b145bd52e0",
        url = "https://huggingface.co/litert-community/gemma-4-E4B-it-litert-lm/resolve/f254b5ba6e36f7d89cc7892e268e9877bc20f0a0/gemma-4-E4B-it.litertlm",
        context = 32768,
        multimodal = true,
        minRamGb = 10,
        recommendedRamGb = 12
    )

    val all = listOf(quality, pro)

    fun get(id: String?) = all.firstOrNull { it.id == id } ?: quality
}
