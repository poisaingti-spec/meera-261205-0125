package com.aibuilt.meera.services

import com.aibuilt.meera.ChatViewModel

/** Gives the compose screen the page handle the 3D view registers with. */
fun ChatViewModel.webBridge(): WebBridge = container.bridge
