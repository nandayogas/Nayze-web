package com.nayze.studio.runtime

/**
 * Status runtime Node.js embedded (nodejs-mobile).
 * Belum ada implementasi nyata. Spike npm install dan Vite in-process harus lulus dulu.
 */
sealed interface RuntimeStatus {
    data object NotIntegrated : RuntimeStatus
    data object Ready : RuntimeStatus
    data class Failed(val reason: String) : RuntimeStatus
}

interface NodeRuntime {
    val status: RuntimeStatus

    /** Mengembalikan pesan log lewat onLog. Gagal jika runtime belum tersedia. */
    suspend fun installPackage(name: String, onLog: (String) -> Unit): Result<Unit>

    /** Mengembalikan URL preview, misalnya http://127.0.0.1:5173. */
    suspend fun startDevServer(projectId: String): Result<String>
}

object NodeRuntimeStub : NodeRuntime {
    private const val REASON = "nodejs-mobile belum diintegrasikan. Spike npm install harus lulus dulu."

    override val status: RuntimeStatus = RuntimeStatus.NotIntegrated

    override suspend fun installPackage(name: String, onLog: (String) -> Unit): Result<Unit> =
        Result.failure(IllegalStateException(REASON))

    override suspend fun startDevServer(projectId: String): Result<String> =
        Result.failure(IllegalStateException(REASON))
}
