package io.github.ronjunevaldoz.llmclient.network

import io.ktor.utils.io.ByteReadChannel
import io.ktor.utils.io.readLine
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/** Emits the `data:` payload of each Server-Sent Event line in an SSE response body. */
public fun sseDataPayloads(channel: ByteReadChannel): Flow<String> =
    flow {
        while (true) {
            val line = channel.readLine() ?: break
            if (line.startsWith("data:")) {
                emit(line.removePrefix("data:").trim())
            }
        }
    }
