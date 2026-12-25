package com.nayze.studio.runtime

sealed interface RuntimeStatus {
    data object NotIntegrated : RuntimeStatus
    data object Starting : RuntimeStatus
    data object Ready : RuntimeStatus
    data class Failed(val reason: String) : RuntimeStatus
}

interface NodeRuntime {
    val status: RuntimeStatus

    /** Versi Node setelah runtime siap, misalnya v18.20.4. */
    val nodeVersion: String? get() = null

    /** Menyalakan Node jika belum jalan, lalu mengembalikan versi Node. */
    suspend fun ensureStarted(): Result<String>

    /** Memasang paket npm ke project uji. onLog menerima pesan progres. */
    suspend fun installPackage(name: String, onLog: (String) -> Unit): Result<Unit>

    /** Mengembalikan URL preview, misalnya http://127.0.0.1:5173. */
    suspend fun startDevServer(projectId: String): Result<String>

    /** Build production statis project ke folder dist. Mengembalikan ringkasan hasil. */
    suspend fun buildProject(projectId: String): Result<String>
}

object NodeRuntimeStub : NodeRuntime {
    private const val REASON = "Runtime belum tersedia."

    override val status: RuntimeStatus = RuntimeStatus.NotIntegrated

    override suspend fun ensureStarted(): Result<String> = Result.failure(IllegalStateException(REASON))

    override suspend fun installPackage(name: String, onLog: (String) -> Unit): Result<Unit> =
        Result.failure(IllegalStateException(REASON))

    override suspend fun startDevServer(projectId: String): Result<String> =
        Result.failure(IllegalStateException(REASON))

    override suspend fun buildProject(projectId: String): Result<String> =
        Result.failure(IllegalStateException(REASON))
}
