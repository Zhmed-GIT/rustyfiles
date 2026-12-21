package com.zhmed.rustyfiles

object NativeBridge {
    init {
        System.loadLibrary("rf_android")
    }

    external fun version(): String
    external fun listDir(path: String): String
}
