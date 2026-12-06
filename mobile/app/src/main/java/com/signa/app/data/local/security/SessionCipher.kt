package com.signa.app.data.local.security

interface SessionCipher {
    fun encrypt(plaintext: String): String
    fun decrypt(payload: String): String
}
