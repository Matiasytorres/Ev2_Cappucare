package com.duoc.cappucare.data.remote

import android.util.Log
import retrofit2.HttpException


suspend fun syncWithServer(
    api: CappucareApi?,
    okMessage: String,
    call: suspend (CappucareApi) -> Unit
): String {
    val remote = api ?: return okMessage
    return try {
        call(remote)
        "$okMessage y sincronizado"
    } catch (e: HttpException) {
        Log.e("Cappucare", "Fallo al sincronizar (HTTP ${e.code()})", e)
        "$okMessage (solo local: el servidor respondió ${e.code()})"
    } catch (e: Exception) {
        Log.e("Cappucare", "Fallo al sincronizar", e)
        "$okMessage (solo local: ${e.javaClass.simpleName} - ${e.message})"
    }
}