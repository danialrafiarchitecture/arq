package com.ledgerai.personal

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Completed chat/drafts only. No photos, audio, thought text or automatic replay. */
object AiChatJournal {
    private const val ALIAS="arq_ai_chat_v1"
    @Synchronized private fun key():SecretKey {val store=KeyStore.getInstance("AndroidKeyStore").apply {load(null)};return (store.getKey(ALIAS,null) as? SecretKey)?:KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore").apply {init(KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())}.generateKey()}
    private fun file(context:Context)=File(context.noBackupFilesDir,"ai-chat.bin")
    internal fun writeEncrypted(target:File,plain:ByteArray) {
        val cipher=Cipher.getInstance("AES/GCM/NoPadding").apply {init(Cipher.ENCRYPT_MODE,key())}
        val bytes=cipher.doFinal(plain)
        val atomic=android.util.AtomicFile(target);val stream=atomic.startWrite()
        try {stream.write(cipher.iv.size);stream.write(cipher.iv);stream.write(bytes);atomic.finishWrite(stream)}catch(t:Throwable){atomic.failWrite(stream);throw t}
    }
    internal fun readEncrypted(target:File,maxBytes:Int):ByteArray {
        require(target.length() in 30..maxBytes.toLong())
        val bytes=android.util.AtomicFile(target).readFully();val length=bytes[0].toInt();require(length==12)
        val cipher=Cipher.getInstance("AES/GCM/NoPadding").apply {init(Cipher.DECRYPT_MODE,key(),GCMParameterSpec(128,bytes.copyOfRange(1,1+length)))}
        return cipher.doFinal(bytes.copyOfRange(1+length,bytes.size))
    }
    @Synchronized fun save(context:Context,messages:List<AiChatMessage>) {
        val target=file(context)
        if(messages.isEmpty()){target.delete();return}
        writeEncrypted(target,Gson().toJson(messages.takeLast(24)).toByteArray(Charsets.UTF_8))
    }
    @Synchronized fun read(context:Context):List<AiChatMessage> = runCatching {
        Gson().fromJson<List<AiChatMessage>>(String(readEncrypted(file(context),1_000_000),Charsets.UTF_8),object:TypeToken<List<AiChatMessage>>(){}.type).takeLast(24).map {it.copy(role=it.role.orEmpty(),text=it.text.orEmpty(),viewPage=it.viewPage.orEmpty(),entryId=it.entryId.orEmpty(),id=it.id.takeUnless {id->id.isNullOrBlank()}?:uid(),createdAt=it.createdAt.takeIf {time->time>0}?:System.currentTimeMillis())}
    }.getOrDefault(emptyList())
}
