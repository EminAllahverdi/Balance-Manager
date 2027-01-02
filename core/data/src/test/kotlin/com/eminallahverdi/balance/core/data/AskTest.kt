package com.eminallahverdi.balance.core.data

import com.google.common.truth.Truth.assertThat
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import org.junit.Test

class AskTest {
    @Test fun `what GitHub sent is passed on`() {
        assertThat(ask { "v1.14.0" }).isEqualTo(Asked.Answer("v1.14.0"))
    }

    @Test fun `no network, and one that never gets through, are no connection`() {
        assertThat(ask<String> { throw UnknownHostException("api.github.com") }).isEqualTo(Asked.Offline)
        assertThat(ask<String> { throw SocketTimeoutException() }).isEqualTo(Asked.Offline)
        assertThat(ask<String> { throw IOException("reset") }).isEqualTo(Asked.Offline)
    }

    @Test fun `too many questions in an hour isn't called no connection`() {
        assertThat(ask<String> { throw BadAnswer(403) }).isEqualTo(Asked.NoAnswer)
    }

    @Test fun `an answer that isn't the list, or has no release in it, is no answer`() {
        assertThat(ask { Json.parseToJsonElement("<html>").jsonArray.toString() }).isEqualTo(Asked.NoAnswer)
        assertThat(ask { Json.parseToJsonElement("{\"message\":\"Not Found\"}").jsonArray.toString() }).isEqualTo(Asked.NoAnswer)
        assertThat(ask<String> { null }).isEqualTo(Asked.NoAnswer)
    }
}
