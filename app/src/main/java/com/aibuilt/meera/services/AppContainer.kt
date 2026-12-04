package com.aibuilt.meera.services

import android.content.Context
import com.aibuilt.meera.data.ChatStore
import com.aibuilt.meera.data.SettingsStore
import com.aibuilt.meera.ears.Ears
import com.aibuilt.meera.llm.Llm
import com.aibuilt.meera.voice.Voice

class AppContainer(context: Context) {

    val appContext: Context = context.applicationContext
    val settings = SettingsStore(appContext)
    val chat = ChatStore(appContext)
    val llm = Llm()
    val voice = Voice(appContext)
    val ears = Ears(appContext)
    val phone = PhoneActions(appContext)
    val bridge = WebBridge()
}
