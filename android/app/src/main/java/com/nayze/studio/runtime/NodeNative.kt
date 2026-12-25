package com.nayze.studio.runtime

/**
 * Jembatan ke libnode.so lewat nayze_node.cpp.
 * startNode hanya boleh dipanggil sekali per proses dan memblokir sampai Node berhenti.
 */
object NodeNative {
    init {
        System.loadLibrary("nayze_node")
    }

    @JvmStatic
    external fun startNode(args: Array<String>): Int

    @Volatile
    var logListener: ((String) -> Unit)? = null

    // Dipanggil dari thread native untuk setiap baris stdout atau stderr Node.
    @JvmStatic
    fun onLog(line: String) {
        logListener?.invoke(line)
    }
}
