package com.example.juntavecinal_grupox.repository

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.nio.ByteBuffer
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class CifradoLocal(private val alias: String = "junta_vecinal_local_v1") {
    private fun clave(crear: Boolean): SecretKey {
        val almacen=KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (almacen.getKey(alias,null) as? SecretKey)?.let { return it }
        check(crear) { "No existe la clave local." }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore").run {
            init(KeyGenParameterSpec.Builder(alias,KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setKeySize(256).setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setRandomizedEncryptionRequired(true).build())
            generateKey()
        }
    }
    @Synchronized fun cifrar(texto: String, contexto: String): ByteArray {
        val cifrador=Cipher.getInstance("AES/GCM/NoPadding")
        cifrador.init(Cipher.ENCRYPT_MODE,clave(true))
        cifrador.updateAAD(contexto.toByteArray(Charsets.UTF_8))
        val contenido=cifrador.doFinal(texto.toByteArray(Charsets.UTF_8))
        return ByteBuffer.allocate(2+cifrador.iv.size+contenido.size).put(1.toByte()).put(cifrador.iv.size.toByte()).put(cifrador.iv).put(contenido).array()
    }
    @Synchronized fun descifrar(contenido: ByteArray, contexto: String): String {
        require(contenido.size>=30 && contenido[0]==1.toByte() && contenido[1]==12.toByte())
        val cifrador=Cipher.getInstance("AES/GCM/NoPadding")
        cifrador.init(Cipher.DECRYPT_MODE,clave(false),GCMParameterSpec(128,contenido.copyOfRange(2,14)))
        cifrador.updateAAD(contexto.toByteArray(Charsets.UTF_8))
        return String(cifrador.doFinal(contenido.copyOfRange(14,contenido.size)),Charsets.UTF_8)
    }
    @Synchronized fun borrarClave() { KeyStore.getInstance("AndroidKeyStore").apply { load(null) }.deleteEntry(alias) }
}
