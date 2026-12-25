package com.nayze.studio.runtime

sealed interface RuntimeStatus {
    data object NotIntegrated : RuntimeStatus
    data object Starting : RuntimeStatus
    data object Ready : RuntimeStatus
    data class Failed(val reason: String) : RuntimeStatus
}

interface NodeRuntime {
    val status: RuntimeStatus

    /** Menyalakan Node jika belum jalan, lalu mengembalikan versi Node. */
    suspend fun ensureStarted(): Result<String>

    /** Mengembalikan pesan log lewat onLog. */
    suspend fun installPackage(name: String, onLog: (String) -> Unit): Result<Unit>

    /** Mengembalikan URL preview, misalnya http://127.0.0.1:5173. */
    suspend fun startDevServer(projectId: String): Result<String>
}

object NodeRuntimeStub : NodeRuntime {
    private const val REASON = "Runtime belum tersedia."

    override val status: RuntimeStatus = RuntimeStatus.NotIntegrated

    override suspend fun ensureStarted(): Result<String> = Result.failure(IllegalStateException(REASON))

    override suspend fun installPackage(name: String, onLog: (String) -> Unit): Result<Unit> =
        Result.failure(IllegalStateException(REASON))

    override suspend fun startDevServer(projectId: String): Result<String> =
        Result.failure(IllegalStateException(REASON))
}
