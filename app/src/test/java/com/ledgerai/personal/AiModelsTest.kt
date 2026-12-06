package com.ledgerai.personal

import org.junit.Assert.*
import org.junit.Test

class AiModelsTest {
    @Test
    fun onlyTwoGemma4MultimodalModelsExistWithoutQwen3() {
        assertEquals(2, AiModels.all.size)
        assertEquals(listOf("quality", "pro"), AiModels.all.map { it.id })
        assertEquals(AiModels.quality, AiModels.all[0])
        assertEquals(AiModels.pro, AiModels.all[1])
        assertTrue(AiModels.all.none { it.name.contains("Qwen", ignoreCase = true) || it.filename.contains("Qwen", ignoreCase = true) })
        assertTrue(AiModels.all.all { it.multimodal })
    }

    @Test
    fun gemma4ModelsHaveValidSha256HashesPinnedUrlsAndSizesOverTwoGb() {
        val sha256Pattern = Regex("^[0-9a-f]{64}$")
        val twoGbBytes = 2_000_000_000L
        AiModels.all.forEach { pack ->
            assertTrue("${pack.id} size should exceed 2 GB", pack.size > twoGbBytes)
            assertTrue("${pack.id} hash should be 64-char lowercase hex", sha256Pattern.matches(pack.hash))
            assertTrue("${pack.id} url should use pinned HuggingFace resolve", pack.url.startsWith("https://huggingface.co/litert-community/") && !pack.url.contains("/resolve/main/"))
            assertTrue("${pack.id} filename should end with .litertlm", pack.filename.endsWith(".litertlm"))
            assertTrue("${pack.id} recommendedRamGb >= minRamGb", pack.recommendedRamGb >= pack.minRamGb)
        }
        assertEquals("Gemma 4 E2B", AiModels.quality.name)
        assertEquals(16384, AiModels.quality.context)
        assertEquals(6, AiModels.quality.minRamGb)
        assertEquals(8, AiModels.quality.recommendedRamGb)

        assertEquals("Gemma 4 E4B", AiModels.pro.name)
        assertEquals("gemma-4-E4B-it.litertlm", AiModels.pro.filename)
        assertEquals(3659530240L, AiModels.pro.size)
        assertEquals("0b2a8980ce155fd97673d8e820b4d29d9c7d99b8fa6806f425d969b145bd52e0", AiModels.pro.hash)
        assertEquals(32768, AiModels.pro.context)
        assertEquals(10, AiModels.pro.minRamGb)
        assertEquals(12, AiModels.pro.recommendedRamGb)
    }

    @Test
    fun legacyAndUnknownModelIdsSafelyFallbackToQualityE2B() {
        assertEquals(AiModels.quality, AiModels.get("light"))
        assertEquals(AiModels.quality, AiModels.get("medium"))
        assertEquals(AiModels.quality, AiModels.get(null))
        assertEquals(AiModels.quality, AiModels.get(""))
        assertEquals(AiModels.quality, AiModels.get("unknown-model"))
        assertEquals(AiModels.quality, AiModels.get("quality"))
        assertEquals(AiModels.pro, AiModels.get("pro"))
    }
}
