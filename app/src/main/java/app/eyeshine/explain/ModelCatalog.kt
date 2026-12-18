package app.eyeshine.explain

import app.eyeshine.capability.DeviceCapabilities

data class ModelOption(
    val name: String,
    val url: String,
    val fileName: String,
    val bytes: Long,
    val sha256: String,
)

object ModelCatalog {
    private const val BASE = "https://huggingface.co/litert-community"

    val small = ModelOption(
        name = "Qwen3 0.6B",
        url = "$BASE/Qwen3-0.6B/resolve/main/Qwen3-0.6B_dynamic_wi4b32_afp32.litertlm",
        fileName = "Qwen3-0.6B_dynamic_wi4b32_afp32.litertlm",
        bytes = 343_490_560L,
        sha256 = "bf1aba9ce8d963124407353c6aa4cbf72eba78db21ae133de983eac672ce83e0",
    )

    val large = ModelOption(
        name = "Qwen3 1.7B",
        url = "$BASE/Qwen3-1.7B/resolve/main/Qwen3-1.7B_dynamic_wi4b32_afp32.litertlm",
        fileName = "Qwen3-1.7B_dynamic_wi4b32_afp32.litertlm",
        bytes = 977_184_032L,
        sha256 = "2a72330b504a6596d53a2c00923c57173b10f1b83e6a541213ffec08d1fc5de8",
    )

    private const val LARGE_RAM_BYTES = 7_000_000_000L

    fun pick(caps: DeviceCapabilities): ModelOption = if (caps.totalRamBytes >= LARGE_RAM_BYTES) large else small
}
