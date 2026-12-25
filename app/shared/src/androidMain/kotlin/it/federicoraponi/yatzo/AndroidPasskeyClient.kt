package it.federicoraponi.yatzo

import android.app.Activity
import androidx.credentials.CreatePublicKeyCredentialRequest
import androidx.credentials.CreatePublicKeyCredentialResponse
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.GetPublicKeyCredentialOption
import androidx.credentials.PublicKeyCredential
import androidx.credentials.exceptions.CreateCredentialException
import androidx.credentials.exceptions.GetCredentialException

class AndroidPasskeyClient(private val activity: Activity) : PasskeyClient {
    private val manager = CredentialManager.create(activity)

    override suspend fun create(optionsJson: String): String = try {
        val response = manager.createCredential(activity, CreatePublicKeyCredentialRequest(optionsJson))
        (response as CreatePublicKeyCredentialResponse).registrationResponseJson
    } catch (e: CreateCredentialException) {
        throw PasskeyException("${e.type}: ${e.message}")
    }

    override suspend fun get(optionsJson: String): String = try {
        val request = GetCredentialRequest(listOf(GetPublicKeyCredentialOption(optionsJson)))
        (manager.getCredential(activity, request).credential as PublicKeyCredential).authenticationResponseJson
    } catch (e: GetCredentialException) {
        throw PasskeyException("${e.type}: ${e.message}")
    }
}
