package com.aibuilt.meera.services

import com.aibuilt.meera.MainActivity.ChatViewModel

/** Gives the compose screen the page handle the 3D view registers with. */
fun ChatViewModel.webBridge(): WebBridge = appContainer().bridge
